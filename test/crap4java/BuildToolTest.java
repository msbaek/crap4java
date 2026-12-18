package crap4java;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuildToolTest {

    @TempDir
    Path tempDir;

    @Test
    void defaultsToMavenWhenNoBuildFileExists() {
        assertEquals(BuildTool.MAVEN, BuildTool.detect(tempDir));
    }

    @Test
    void detectsGradleFromGroovyOrKotlinBuildFiles() throws Exception {
        for (String marker : List.of("build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts")) {
            Path module = Files.createDirectories(tempDir.resolve(marker.replace('.', '_')));
            Files.writeString(module.resolve(marker), "");

            assertEquals(BuildTool.GRADLE, BuildTool.detect(module), marker);
            assertTrue(BuildTool.isModuleRoot(module), marker);
        }
    }

    @Test
    void prefersMavenWhenBothPomAndGradleBuildExist() throws Exception {
        Files.writeString(tempDir.resolve("pom.xml"), "<project/>");
        Files.writeString(tempDir.resolve("build.gradle"), "");

        assertEquals(BuildTool.MAVEN, BuildTool.detect(tempDir));
    }

    @Test
    void directoryWithoutBuildFileIsNotModuleRoot() {
        assertFalse(BuildTool.isModuleRoot(tempDir));
    }

    @Test
    void jacocoXmlLocationDependsOnBuildTool() {
        assertEquals(tempDir.resolve("target/site/jacoco/jacoco.xml"), BuildTool.MAVEN.jacocoXml(tempDir));
        assertEquals(tempDir.resolve("build/reports/jacoco/test/jacocoTestReport.xml"), BuildTool.GRADLE.jacocoXml(tempDir));
    }

    @Test
    void gradleCommandUsesWrapperOfBuildRoot() throws Exception {
        Path module = Files.createDirectories(tempDir.resolve("app"));
        Files.writeString(tempDir.resolve("settings.gradle"), "include 'app'");
        Files.writeString(module.resolve("build.gradle"), "");
        Files.writeString(tempDir.resolve("gradlew"), "#!/bin/sh");
        Path initScript = tempDir.resolve("init.gradle");

        List<String> command = BuildTool.GRADLE.coverageCommand(module, initScript);

        assertEquals(List.of(
                tempDir.resolve("gradlew").toString(), "-q",
                "--init-script", initScript.toString(),
                "test", "jacocoTestReport"
        ), command);
    }

    @Test
    void gradleCommandIgnoresWrapperAboveBuildRoot() throws Exception {
        Path module = Files.createDirectories(tempDir.resolve("standalone"));
        Files.writeString(module.resolve("build.gradle"), "");
        Files.writeString(tempDir.resolve("gradlew"), "#!/bin/sh");

        assertEquals("gradle", BuildTool.GRADLE.coverageCommand(module, tempDir.resolve("init.gradle")).get(0));
    }

    @Test
    void gradleCommandFallsBackToGradleOnPathWithoutWrapper() throws Exception {
        Path initScript = tempDir.resolve("init.gradle");

        List<String> command = BuildTool.GRADLE.coverageCommand(tempDir, initScript);

        assertEquals("gradle", command.get(0));
    }
}
