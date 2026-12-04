# Contributing to Bonedle

Thank you for contributing to Bonedle! This guide covers local setup, code standards, testing, and pull request expectations.

## Prerequisites

- **JDK 17** and **JDK 21** (compilation targets JVM 17; Robolectric API 35+ unit tests require Java 21, provisioned automatically by Gradle toolchains or preinstalled locally).
- **Android SDK** with `compileSdk = 37` and `targetSdk = 36` (see `gradle/libs.versions.toml`).
- Or use the included `.devcontainer/devcontainer.json` / `Dockerfile` for a ready-to-run headless environment.

## Local Setup

1. Clone the repository and verify the Gradle wrapper:
   ```bash
   ./gradlew --version
   ```
2. Optional secrets & properties (never commit populated values):
   - Copy `gradle.properties.example` values into `~/.gradle/gradle.properties`, or
   - Copy `.env.example` to `.env` (untracked) and export `BONEDLE_*` variables.
   - Fresh clones build, pass all unit/screenshot tests, and assemble debug and unsigned release artifacts with no secrets configured.

## Verification Commands

Run these checks before opening a pull request:

```bash
# Pure-Kotlin engine suite (unit, golden boards, differential, 300-board property sample, 730-day dailies)
./gradlew :engine:jvmTest

# App unit tests + Roborazzi screenshot verification
./gradlew :app:testDebugUnitTest :app:verifyRoborazziDebug

# Formatting, static analysis, and Android Lint
./gradlew ktlintCheck detekt :app:lintDebug

# Code coverage report (build/reports/kover/html/index.html)
./gradlew koverHtmlReport koverXmlReport
```

Additional engineering checks:

```bash
./gradlew :engine:propertyTest      # 10,000 boards per difficulty
./gradlew :engine:performanceTest   # Generation-time device budgets (run alone)
./gradlew :app:recordRoborazziDebug # Re-record screenshots after intentional UI changes
./gradlew assembleSite              # Assemble static site into build/site
```

## Coding & Architecture Guidelines

- Keep all game rules, solvers, generators, and codecs pure Kotlin inside `:engine/src/commonMain` with zero platform dependencies.
- Keep external entry points (App Links, Install Referrer, navigation routes, stored payloads) validated through `InputValidator`.
- Route diagnostics and non-fatal errors through `Timber` and `ErrorReporter`; never log PII, credentials, or raw tokens.
- Pair every new feature or bug fix with focused unit or UI tests.

## Commit & Pull Request Conventions

- Follow [Conventional Commits](https://www.conventionalcommits.org/): `feat:`, `fix:`, `test:`, `refactor:`, `docs:`, `ci:`, `chore:`.
- Keep pull requests focused, small, and paired with the tests that prove the change.
- Ensure CI passes (`ci.yml`: engine tests, app tests, Roborazzi verification, ktlint, detekt, Android Lint, release compile, and OSV dependency scan).
