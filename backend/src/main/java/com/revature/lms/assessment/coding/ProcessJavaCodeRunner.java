package com.revature.lms.assessment.coding;

import com.revature.lms.assessment.domain.enums.CodeLanguage;
import com.revature.lms.assessment.exception.CodeRunnerBusyException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Runs learner Java code WITHOUT a container sandbox (a known limitation - see DOCS/M5-ASSESSMENT-PLAN.md).
 * What it does instead, for every request:
 * <ul>
 *   <li>a fresh temp folder; the code is compiled ONCE with javac, then run once per test case;</li>
 *   <li>every compile/run is a SEPARATE java process started directly (ProcessBuilder - no shell, so
 *       nothing in the code can be interpreted as a command line);</li>
 *   <li>the child's environment is emptied, so secrets like POSTGRES_PASSWORD or JWT_SECRET_BASE64
 *       are not visible to the learner's program;</li>
 *   <li>a time limit per run (killed after it), a heap limit (-Xmx), and an output limit;</li>
 *   <li>at most {@code maxConcurrentRuns} jobs at once (others wait briefly, then get 503);</li>
 *   <li>the temp folder is deleted afterwards, whatever happened.</li>
 * </ul>
 * It is only used when assessment.coding.enabled=true (dev profile only).
 */
public class ProcessJavaCodeRunner implements CodeRunner {

    private static final Logger log = LoggerFactory.getLogger(ProcessJavaCodeRunner.class);

    private static final boolean WINDOWS = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");

    /** The ONLY variables a child process gets. Windows needs SystemRoot to start a JVM; it holds no secret. */
    private static final Set<String> ALLOWED_ENVIRONMENT = Set.of("SystemRoot");

    private static final int MAX_COMPILER_OUTPUT_BYTES = 64 * 1024;
    private static final int MAX_COMPILE_MESSAGE_CHARS = 4_000;
    private static final String SOURCE_FILE = "Main.java";

    private final CodeRunnerLimits limits;
    private final Path workRoot;
    private final Path javaBin;
    private final Semaphore slots;
    private final ExecutorService io = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "assessment-code-io");
        thread.setDaemon(true);
        return thread;
    });

    public ProcessJavaCodeRunner(CodeRunnerLimits limits, Path workRoot) {
        this.limits = limits;
        this.workRoot = workRoot;
        this.javaBin = Path.of(System.getProperty("java.home"), "bin");
        this.slots = new Semaphore(limits.maxConcurrentRuns(), true);
    }

    @Override
    public CodeRunResult run(CodeLanguage language, String sourceCode, List<String> inputs) {
        if (language != CodeLanguage.JAVA) {
            throw new IllegalArgumentException("Unsupported language: " + language);
        }
        acquireSlot();
        Path dir = null;
        try {
            Files.createDirectories(workRoot);
            dir = Files.createTempDirectory(workRoot, "run-");
            Files.writeString(dir.resolve(SOURCE_FILE), sourceCode, StandardCharsets.UTF_8);

            ProcessResult compile = execute(compileCommand(dir), dir, "", limits.compileTimeout(),
                    MAX_COMPILER_OUTPUT_BYTES, true);
            if (compile.timedOut()) {
                return CodeRunResult.compileFailure("Compiling took too long.");
            }
            if (compile.exitCode() != 0) {
                return CodeRunResult.compileFailure(compilerMessage(compile.output(), dir));
            }

            List<CaseOutput> outputs = new ArrayList<>();
            for (String input : inputs) {
                ProcessResult run = execute(runCommand(dir), dir, input, limits.runTimeout(), limits.maxOutputBytes(), false);
                outputs.add(new CaseOutput(outcomeOf(run), run.output()));
            }
            return new CodeRunResult(true, null, outputs);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not run the submitted code.", e);
        } finally {
            deleteRecursively(dir);
            slots.release();
        }
    }

    /** javac with its own heap limit; the file name is relative, so messages don't show server paths. */
    List<String> compileCommand(Path dir) {
        return List.of(executable("javac").toString(), "-J-Xmx256m", "-encoding", "UTF-8", "-nowarn",
                "-d", dir.toString(), SOURCE_FILE);
    }

    /** The command that runs the learner's class: separate JVM, small heap, one CPU, temp/home = its own folder. */
    public List<String> runCommand(Path dir) {
        return List.of(executable("java").toString(),
                "-Xmx" + limits.maxHeapMb() + "m",
                "-Xss1m",
                "-XX:+UseSerialGC",
                "-XX:TieredStopAtLevel=1",
                "-XX:ActiveProcessorCount=1",
                "-Dfile.encoding=UTF-8",
                "-Dstdout.encoding=UTF-8",
                "-Djava.io.tmpdir=" + dir,
                "-Duser.home=" + dir,
                "-cp", dir.toString(),
                "Main");
    }

    /** Keeps only the harmless variables from the server's environment (case-insensitive, like Windows). */
    public static Map<String, String> childEnvironment(Map<String, String> parent) {
        Map<String, String> child = new HashMap<>();
        parent.forEach((name, value) -> {
            if (ALLOWED_ENVIRONMENT.stream().anyMatch(allowed -> allowed.equalsIgnoreCase(name))) {
                child.put(name, value);
            }
        });
        return child;
    }

    // ------------------------------------------------------------------ process handling

    private record ProcessResult(int exitCode, String output, boolean timedOut, boolean outputLimitHit) {
    }

    private ProcessResult execute(List<String> command, Path dir, String stdin, Duration timeout, int maxBytes,
                                  boolean includeStderr) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(dir.toFile());
        Map<String, String> environment = builder.environment();
        Map<String, String> allowed = childEnvironment(environment);
        environment.clear();
        environment.putAll(allowed);
        if (includeStderr) {
            builder.redirectErrorStream(true);
        } else {
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        }

        Process process = builder.start();
        io.submit(() -> writeStdin(process, stdin));
        Future<byte[]> reader = io.submit(() -> readUpTo(process, maxBytes + 1));

        boolean finished;
        try {
            finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            kill(process);
            throw new IllegalStateException("Interrupted while running code.", e);
        }
        if (!finished) {
            kill(process);
        }
        byte[] bytes = collect(reader);
        boolean outputLimitHit = bytes.length > maxBytes;
        String output = new String(bytes, 0, Math.min(bytes.length, maxBytes), StandardCharsets.UTF_8);
        int exitCode = finished ? process.exitValue() : -1;
        return new ProcessResult(exitCode, output, !finished && !outputLimitHit, outputLimitHit);
    }

    private static void writeStdin(Process process, String stdin) {
        try (OutputStream out = process.getOutputStream()) {
            out.write(stdin.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The program may end without reading its input; that's fine.
        }
    }

    /** Reads stdout up to {@code limit} bytes; past that the process is killed (output limit). */
    private static byte[] readUpTo(Process process, int limit) throws IOException {
        ByteArrayOutputStream collected = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        try (InputStream in = process.getInputStream()) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                collected.write(buffer, 0, Math.min(read, limit - collected.size()));
                if (collected.size() >= limit) {
                    kill(process);
                    break;
                }
            }
        }
        return collected.toByteArray();
    }

    private static byte[] collect(Future<byte[]> reader) {
        try {
            return reader.get(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new byte[0];
        } catch (Exception e) {
            reader.cancel(true);
            return new byte[0];
        }
    }

    private static void kill(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
        try {
            process.waitFor(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static RunOutcome outcomeOf(ProcessResult run) {
        if (run.outputLimitHit()) {
            return RunOutcome.OUTPUT_LIMIT;
        }
        if (run.timedOut()) {
            return RunOutcome.TIMEOUT;
        }
        return run.exitCode() == 0 ? RunOutcome.OK : RunOutcome.RUNTIME_ERROR;
    }

    // ------------------------------------------------------------------ helpers

    private void acquireSlot() {
        try {
            if (!slots.tryAcquire(limits.compileTimeout().toMillis(), TimeUnit.MILLISECONDS)) {
                throw new CodeRunnerBusyException();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CodeRunnerBusyException();
        }
    }

    private Path executable(String name) {
        return javaBin.resolve(WINDOWS ? name + ".exe" : name);
    }

    /** The compiler's message without server folder names, and not too long. */
    private static String compilerMessage(String output, Path dir) {
        String message = output.replace(dir.toAbsolutePath() + java.io.File.separator, "")
                .replace(dir.toAbsolutePath().toString(), "")
                .strip();
        return message.length() > MAX_COMPILE_MESSAGE_CHARS ? message.substring(0, MAX_COMPILE_MESSAGE_CHARS) + "..." : message;
    }

    /** Deletes the run folder. Windows may hold a file for a moment after a kill, so it retries briefly. */
    private static void deleteRecursively(Path dir) {
        if (dir == null) {
            return;
        }
        for (int attempt = 1; attempt <= 10 && Files.exists(dir); attempt++) {
            try (Stream<Path> paths = Files.walk(dir)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            } catch (IOException e) {
                sleepQuietly(100);
            }
        }
        if (Files.exists(dir)) {
            log.warn("Could not delete code-run folder {}", dir);
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
