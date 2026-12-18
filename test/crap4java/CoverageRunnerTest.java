package crap4java;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoverageRunnerTest {

    @TempDir
    Path tempDir;

    @Test
    void deletesStaleCoverageAndRunsMavenCoverageCommand() throws Exception {
        Path jacocoDir = tempDir.resolve("target/site/jacoco");
        Files.createDirectories(jacocoDir);
        Files.writeString(jacocoDir.resolve("old.xml"), "stale");
        Path exec = tempDir.resolve("target/jacoco.exec");
        Files.createDirectories(exec.getParent());
        Files.writeString(exec, "stale");

        RecordingExecutor executor = new RecordingExecutor(0);
        CoverageRunner runner = new CoverageRunner(executor);

        runner.generateCoverage(tempDir);

        assertFalse(Files.exists(jacocoDir));
        assertFalse(Files.exists(exec));
        assertEquals(List.of(
                "mvn", "-q",
                "org.jacoco:jacoco-maven-plugin:0.8.12:prepare-agent",
                "test",
                "org.jacoco:jacoco-maven-plugin:0.8.12:report"
        ), executor.commands.get(0));
        assertEquals(tempDir, executor.directories.get(0));
    }

    @Test
    void deletesStaleGradleCoverageAndRunsTestsWithJacocoInitScript() throws Exception {
        Files.writeString(tempDir.resolve("build.gradle"), "plugins { id 'java' }");
        Path reportsDir = tempDir.resolve("build/reports/jacoco");
        Files.createDirectories(reportsDir);
        Files.writeString(reportsDir.resolve("old.xml"), "stale");
        Path execDir = tempDir.resolve("build/jacoco");
        Files.createDirectories(execDir);
        Files.writeString(execDir.resolve("test.exec"), "stale");
        List<String> initScriptContents = new ArrayList<>();
        RecordingExecutor executor = new RecordingExecutor(0) {
            @Override
            public int run(List<String> command, Path directory) {
                try {
                    initScriptContents.add(Files.readString(Path.of(command.get(command.indexOf("--init-script") + 1))));
                } catch (java.io.IOException ex) {
                    throw new java.io.UncheckedIOException(ex);
                }
                return super.run(command, directory);
            }
        };

        new CoverageRunner(executor).generateCoverage(tempDir);

        assertFalse(Files.exists(reportsDir));
        assertFalse(Files.exists(execDir));
        List<String> command = executor.commands.get(0);
        assertEquals("gradle", command.get(0));
        assertEquals(List.of("test", "jacocoTestReport"), command.subList(command.size() - 2, command.size()));
        assertTrue(initScriptContents.get(0).contains("apply plugin: 'jacoco'"));
        assertTrue(initScriptContents.get(0).contains("xml.required = true"));
        assertEquals(tempDir, executor.directories.get(0));
    }

    @Test
    void failsWhenCoverageCommandFails() {
        RecordingExecutor executor = new RecordingExecutor(2);
        CoverageRunner runner = new CoverageRunner(executor);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> runner.generateCoverage(tempDir));

        assertEquals("Coverage command failed with exit 2", ex.getMessage());
    }

    private static class RecordingExecutor implements CommandExecutor {
        private final int exitCode;
        private final List<List<String>> commands = new ArrayList<>();
        private final List<Path> directories = new ArrayList<>();

        private RecordingExecutor(int exitCode) {
            this.exitCode = exitCode;
        }

        @Override
        public int run(List<String> command, Path directory) {
            commands.add(command);
            directories.add(directory);
            return exitCode;
        }
    }
}
