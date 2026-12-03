# Development workflow

Assignment 1 (CUI) is on `main`. New work happens on a `feature/*` branch and
lands through a pull request; `main` stays releasable.

## Prerequisites

- JDK 17 or newer (verified with Temurin 25 and OpenJDK 21).
- Maven 3.9 or newer for `mvn` builds; `dist/loong-restaurant-1.0.2.jar` runs
  without Maven.

## Build, test, run

The repository ships a Maven Wrapper, so a local Maven install is optional. On
first use the wrapper downloads Maven 3.9.9 into `~/.m2/wrapper`.

```text
.\mvnw.cmd clean package   # Windows
./mvnw clean package       # macOS/Linux
```

If Maven is installed, `mvn` works the same way:

```text
mvn clean package        # compile, run the JUnit 4 suite, build the jar
mvn test                 # tests only
java -jar target/loong-restaurant-1.0.2.jar
java -jar dist/loong-restaurant-1.0.2.jar --data demo/restaurant.properties
```

`mvn clean package` must be green before a commit is pushed. The baseline for
this branch is the 38 tests described in `README.md`.

## Branch and commit flow

```text
git switch -c feature/<topic>     # branch from an up-to-date main
git add -A
git commit -m "feat: <what changed>"
git push                          # upstream is created automatically
```

Open a pull request with the GitHub extension in VS Code (`GitHub` view in the
activity bar) once the branch is pushed. Keep commits scoped: one logical change
per commit, message in the imperative mood.

## Data files

`data/restaurant.properties` is ignored by git. Use a throwaway path such as
`demo/restaurant.properties` for manual checks so real data is never committed.
