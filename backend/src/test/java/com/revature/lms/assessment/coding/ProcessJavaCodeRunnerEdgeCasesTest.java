package com.revature.lms.assessment.coding;

import com.revature.lms.assessment.config.AssessmentCodingDevConfig;
import com.revature.lms.assessment.domain.enums.CodeLanguage;
import com.revature.lms.assessment.exception.CodeRunnerBusyException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The runner's limits and failure paths (the normal runs are in ProcessJavaCodeRunnerTest). */
class ProcessJavaCodeRunnerEdgeCasesTest {

    private static final String HELLO = "public class Main { public static void main(String[] a) { System.out.print(1); } }";

    @TempDir
    Path workRoot;

    private static CodeRunnerLimits limits(Duration compileTimeout, int maxConcurrentRuns) {
        return new CodeRunnerLimits(compileTimeout, Duration.ofSeconds(3), 1_000, 64, maxConcurrentRuns);
    }

    @Test
    void compilingThatTakesTooLongIsACompileFailure() {
        ProcessJavaCodeRunner runner = new ProcessJavaCodeRunner(limits(Duration.ofMillis(1), 1), workRoot);

        CodeRunResult result = runner.run(CodeLanguage.JAVA, HELLO, List.of(""));

        assertThat(result.compiled()).isFalse();
        assertThat(result.compileError()).isEqualTo("Compiling took too long.");
    }

    @Test
    void whenEveryRunSlotIsTakenTheCallerGetsBusy() {
        ProcessJavaCodeRunner runner = new ProcessJavaCodeRunner(limits(Duration.ofMillis(50), 0), workRoot);

        assertThatThrownBy(() -> runner.run(CodeLanguage.JAVA, HELLO, List.of("")))
                .isInstanceOf(CodeRunnerBusyException.class)
                .hasMessageContaining("busy");
    }

    @Test
    void anInterruptedWaitForASlotIsAlsoBusy() {
        ProcessJavaCodeRunner runner = new ProcessJavaCodeRunner(limits(Duration.ofSeconds(5), 1), workRoot);
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> runner.run(CodeLanguage.JAVA, HELLO, List.of("")))
                    .isInstanceOf(CodeRunnerBusyException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();   // clear the flag for the next tests
        }
    }

    @Test
    void anUnusableWorkFolderIsAnError() throws IOException {
        Path notAFolder = Files.writeString(workRoot.resolve("file"), "x");
        ProcessJavaCodeRunner runner = new ProcessJavaCodeRunner(limits(Duration.ofSeconds(30), 1), notAFolder);

        assertThatThrownBy(() -> runner.run(CodeLanguage.JAVA, HELLO, List.of("")))
                .isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void onlyJavaIsSupported() {
        ProcessJavaCodeRunner runner = new ProcessJavaCodeRunner(limits(Duration.ofSeconds(30), 1), workRoot);

        assertThatThrownBy(() -> runner.run(null, HELLO, List.of("")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aVeryLongCompilerMessageIsCut() {
        ProcessJavaCodeRunner runner = new ProcessJavaCodeRunner(limits(Duration.ofSeconds(30), 1), workRoot);
        String manyErrors = "public class Main {\n" + "    int x = ;\n".repeat(200) + "}\n";

        CodeRunResult result = runner.run(CodeLanguage.JAVA, manyErrors, List.of(""));

        assertThat(result.compiled()).isFalse();
        assertThat(result.compileError()).hasSize(4_003).endsWith("...");
    }

    @Test
    void theDevConfigIsAPlainConfigurationClass() {
        assertThat(new AssessmentCodingDevConfig()).isNotNull();
    }
}
