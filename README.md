# crap4java

`crap4java` is a standalone CRAP metric tool for Java projects, modeled after `crap4clj`.

It combines method cyclomatic complexity with JaCoCo method coverage and reports CRAP scores.
On each run it deletes stale coverage artifacts, runs coverage, then analyzes the selected files.

## Formula

`CRAP = CC^2 * (1 - coverage)^3 + CC`

- `CC` is cyclomatic complexity.
- `coverage` is method coverage fraction from JaCoCo `INSTRUCTION` counters.

## Coverage Pipeline

For each module (nearest ancestor with `pom.xml` or a Gradle build file):

1. Delete stale coverage artifacts
2. Run tests with JaCoCo
3. Read the JaCoCo XML report
4. Analyze selected Java files

| | Maven (`pom.xml`) | Gradle (`build.gradle[.kts]` / `settings.gradle[.kts]`, no `pom.xml`) |
|---|---|---|
| Stale artifacts | `target/site/jacoco/`, `target/jacoco.exec` | `build/reports/jacoco/`, `build/jacoco/` |
| Command | `mvn -q org.jacoco:jacoco-maven-plugin:0.8.12:prepare-agent test org.jacoco:jacoco-maven-plugin:0.8.12:report` | `<gradlew or gradle> -q --init-script <temp> test jacocoTestReport` |
| JaCoCo XML | `target/site/jacoco/jacoco.xml` | `build/reports/jacoco/test/jacocoTestReport.xml` |

For Gradle, `gradlew` is searched upward from the module root (falls back to `gradle` on `PATH`).
The temporary init script applies the `jacoco` plugin to every Java project and enables the XML report,
so the analyzed project's build files need no JaCoCo configuration.

## Build and Test

```bash
mvn test
```

## Run

Build the jar:

```bash
mvn -DskipTests package
```

From the project root you want to analyze:

```bash
java -jar target/crap4java-0.1.0-SNAPSHOT.jar
```

## CLI

```text
--help                Print usage to stdout
(no args)             Analyze all Java files under src/
--changed             Analyze changed Java files under src/
<file ...>            Analyze only these files
<directory ...>       Analyze all Java files under each directory's src/ subtree
```

Examples:

```bash
java -jar target/crap4java-0.1.0-SNAPSHOT.jar --help
java -jar target/crap4java-0.1.0-SNAPSHOT.jar
java -jar target/crap4java-0.1.0-SNAPSHOT.jar --changed
java -jar target/crap4java-0.1.0-SNAPSHOT.jar src/main/java/demo/Sample.java
java -jar target/crap4java-0.1.0-SNAPSHOT.jar module-a module-b
```

## Exit codes

- `0` success, threshold respected
- `1` invalid CLI usage
- `2` CRAP threshold exceeded (`> 8.0`)

## Notes

- If JaCoCo XML is missing, coverage is reported as `N/A`.
- Report output is sorted by CRAP descending, with `N/A` at the bottom.
