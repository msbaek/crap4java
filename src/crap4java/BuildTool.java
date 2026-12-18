package crap4java;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Build tool of the analyzed module: decides how coverage is produced and where the JaCoCo XML lands.
 */
enum BuildTool {

    MAVEN {
        @Override
        Path jacocoXml(Path moduleRoot) {
            return moduleRoot.resolve("target/site/jacoco/jacoco.xml");
        }

        @Override
        List<Path> staleCoverage(Path moduleRoot) {
            return List.of(moduleRoot.resolve("target/site/jacoco"), moduleRoot.resolve("target/jacoco.exec"));
        }

        @Override
        List<String> coverageCommand(Path moduleRoot, Path initScript) {
            return List.of(
                    "mvn", "-q",
                    "org.jacoco:jacoco-maven-plugin:0.8.12:prepare-agent",
                    "test",
                    "org.jacoco:jacoco-maven-plugin:0.8.12:report"
            );
        }
    },

    GRADLE {
        @Override
        Path jacocoXml(Path moduleRoot) {
            return moduleRoot.resolve("build/reports/jacoco/test/jacocoTestReport.xml");
        }

        @Override
        List<Path> staleCoverage(Path moduleRoot) {
            return List.of(moduleRoot.resolve("build/reports/jacoco"), moduleRoot.resolve("build/jacoco"));
        }

        @Override
        List<String> coverageCommand(Path moduleRoot, Path initScript) {
            return List.of(
                    gradleExecutable(moduleRoot), "-q",
                    "--init-script", initScript.toString(),
                    "test", "jacocoTestReport"
            );
        }
    };

    /**
     * Applies JaCoCo to every Java project without touching the analyzed build files.
     */
    static final String GRADLE_JACOCO_INIT_SCRIPT = """
            allprojects {
                plugins.withId('java') {
                    apply plugin: 'jacoco'
                    tasks.named('jacocoTestReport') {
                        reports {
                            xml.required = true
                        }
                    }
                }
            }
            """;

    private static final List<String> GRADLE_MARKERS =
            List.of("build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts");

    abstract Path jacocoXml(Path moduleRoot);

    abstract List<Path> staleCoverage(Path moduleRoot);

    abstract List<String> coverageCommand(Path moduleRoot, Path initScript);

    static boolean isModuleRoot(Path dir) {
        return Files.exists(dir.resolve("pom.xml")) || hasGradleMarker(dir);
    }

    static BuildTool detect(Path moduleRoot) {
        if (!Files.exists(moduleRoot.resolve("pom.xml")) && hasGradleMarker(moduleRoot)) {
            return GRADLE;
        }
        return MAVEN;
    }

    private static boolean hasGradleMarker(Path dir) {
        return GRADLE_MARKERS.stream().anyMatch(marker -> Files.exists(dir.resolve(marker)));
    }

    /**
     * Searches the wrapper only inside the build (module root up to its build root),
     * so a gradlew planted in an unrelated ancestor directory is never executed.
     */
    private static String gradleExecutable(Path moduleRoot) {
        Path buildRoot = buildRoot(moduleRoot.toAbsolutePath());
        for (Path current = moduleRoot.toAbsolutePath(); current != null && current.startsWith(buildRoot);
             current = current.getParent()) {
            Path wrapper = current.resolve("gradlew");
            if (Files.isRegularFile(wrapper)) {
                return wrapper.toString();
            }
        }
        return "gradle";
    }

    /**
     * Nearest directory with a Gradle settings file, or the module root of a standalone build.
     */
    private static Path buildRoot(Path moduleRoot) {
        for (Path current = moduleRoot; current != null; current = current.getParent()) {
            if (Files.exists(current.resolve("settings.gradle")) || Files.exists(current.resolve("settings.gradle.kts"))) {
                return current;
            }
        }
        return moduleRoot;
    }
}
