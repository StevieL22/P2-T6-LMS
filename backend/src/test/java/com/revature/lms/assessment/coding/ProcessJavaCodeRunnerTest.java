package com.revature.lms.assessment.coding;

import com.revature.lms.assessment.domain.enums.CodeLanguage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The runner really compiles and runs Java in SEPARATE processes (javac/java from the JDK running the tests).
 * No sandbox container: the protection is a process per run, a timeout, a heap limit, an output limit,
 * an empty environment (no secrets), no shell, and a temp folder that is deleted afterwards.
 */
class ProcessJavaCodeRunnerTest {

    /** Short timeout so the "infinite loop" test is quick. */
    private static final CodeRunnerLimits LIMITS =
            new CodeRunnerLimits(Duration.ofSeconds(30), Duration.ofSeconds(3), 1_000, 64, 2);

    @TempDir
    Path workRoot;

    private ProcessJavaCodeRunner runner;

    @BeforeEach
    void setUp() {
        runner = new ProcessJavaCodeRunner(LIMITS, workRoot);
    }

    private static String program(String body) {
        return """
                import java.util.Scanner;
                public class Main {
                    public static void main(String[] args) {
                        Scanner in = new Scanner(System.in);
                        %s
                    }
                }
                """.formatted(body);
    }

    @Test
    void compilesOnceAndRunsEveryInputSeparately() {
        String code = program("int n = in.nextInt(); System.out.println(n * 2);");

        CodeRunResult result = runner.run(CodeLanguage.JAVA, code, List.of("2", "21"));

        assertThat(result.compiled()).isTrue();
        assertThat(result.outputs()).extracting(CaseOutput::outcome).containsExactly(RunOutcome.OK, RunOutcome.OK);
        assertThat(result.outputs()).extracting(output -> output.stdout().strip()).containsExactly("4", "42");
    }

    @Test
    void aCompileErrorIsReportedWithoutLeakingTheServerFolder() {
        CodeRunResult result = runner.run(CodeLanguage.JAVA, program("int x = \"not a number\";"), List.of(""));

        assertThat(result.compiled()).isFalse();
        assertThat(result.compileError()).contains("error").doesNotContain(workRoot.toString());
        assertThat(result.outputs()).isEmpty();
    }

    @Test
    void anEndlessLoopIsStoppedAtTheTimeout() {
        long started = System.nanoTime();

        CodeRunResult result = runner.run(CodeLanguage.JAVA, program("while (true) { }"), List.of(""));

        assertThat(result.outputs()).extracting(CaseOutput::outcome).containsExactly(RunOutcome.TIMEOUT);
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(25));
    }

    @Test
    void tooMuchOutputIsCutOff() {
        CodeRunResult result = runner.run(CodeLanguage.JAVA, program("while (true) { System.out.println(\"spam\"); }"),
                List.of(""));

        CaseOutput output = result.outputs().getFirst();
        assertThat(output.outcome()).isEqualTo(RunOutcome.OUTPUT_LIMIT);
        assertThat(output.stdout().length()).isLessThanOrEqualTo(LIMITS.maxOutputBytes());
    }

    @Test
    void anExceptionIsARuntimeError() {
        CodeRunResult result = runner.run(CodeLanguage.JAVA, program("throw new IllegalStateException(\"boom\");"),
                List.of(""));

        assertThat(result.outputs()).extracting(CaseOutput::outcome).containsExactly(RunOutcome.RUNTIME_ERROR);
    }

    @Test
    void theProgramSeesNoEnvironmentVariables() {
        String code = program("System.out.println(System.getenv(\"POSTGRES_PASSWORD\") + \"|\" + System.getenv(\"PATH\"));");

        CodeRunResult result = runner.run(CodeLanguage.JAVA, code, List.of(""));

        assertThat(result.outputs().getFirst().stdout().strip()).isEqualTo("null|null");
    }

    @Test
    void onlyHarmlessVariablesArePassedToChildProcesses() {
        Map<String, String> parent = Map.of(
                "POSTGRES_PASSWORD", "secret", "JWT_SECRET_BASE64", "c2VjcmV0", "PATH", "C:\\Windows",
                "SystemRoot", "C:\\Windows");

        Map<String, String> child = ProcessJavaCodeRunner.childEnvironment(parent);

        assertThat(child).doesNotContainKeys("POSTGRES_PASSWORD", "JWT_SECRET_BASE64", "PATH");
        assertThat(child.keySet()).isSubsetOf("SystemRoot");
    }

    @Test
    void theJavaCommandHasAHeapLimitAndNoShell() {
        List<String> command = runner.runCommand(workRoot);

        assertThat(command.getFirst()).endsWith("java" + (isWindows() ? ".exe" : ""));
        assertThat(command).contains("-Xmx64m", "Main");
        assertThat(command).noneMatch(part -> part.equals("cmd") || part.equals("/c") || part.endsWith("sh"));
    }

    @Test
    void theTemporaryFolderIsDeletedAfterEachRun() throws IOException {
        runner.run(CodeLanguage.JAVA, program("System.out.println(1);"), List.of(""));
        runner.run(CodeLanguage.JAVA, program("int x = ;"), List.of(""));

        try (Stream<Path> left = Files.list(workRoot)) {
            assertThat(left).isEmpty();
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }
}
