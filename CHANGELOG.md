# Changelog

All notable changes to Bonedle are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Structured logging via `Timber` and crash/error reporting abstraction (`AppErrorReporter`, `CrashReportingTree`, optional Firebase Crashlytics when Firebase keys are configured).
- Startup health verification (`HealthMonitor`) checking Room database and bundled fallback puzzle bank availability.
- Strict entry-point input validation (`InputValidator`) for external App Links, Play Install Referrer payloads, navigation route arguments, and persisted game payloads.
- Explicit Android backup allowlists (`backup_rules.xml`, `data_extraction_rules.xml`) preserving player progress while excluding transient cache.
- Automated formatting and static analysis gates (`ktlint`, `detekt`, Android `lint` with warnings as errors) and code coverage (`Kover`).
- Gradle dependency locking (`gradle.lockfile`), Gradle wrapper checksum verification (`distributionSha256Sum`), and `.github/dependabot.yml`.
- GitHub Actions CI workflow (`.github/workflows/ci.yml`) enforcing tests, Roborazzi visual verification, lint, type checks, build verification, and OSV/dependency audits on every push and pull request.
- Expanded `:app` unit and Compose UI test coverage across all ViewModels, repositories, validation schemas, observability, board geometry/drag mechanics, and interactive screens.
- Developer onboarding templates and environment tooling (`.env.example`, `gradle.properties.example`, `CONTRIBUTING.md`, `SECURITY.md`, `Dockerfile`, `.devcontainer/devcontainer.json`).

### Fixed
- Resolved Android Lint issues in debug design gallery strings and modifier offsets (`StringFormatInvalid`, `UseOfNonLambdaOffsetOverload`) and replaced raw `android.util.Log` calls in analytics fallback with `Timber`.

## [1.0.0] - 2026-10-14

### Added
- Pure Kotlin Multiplatform `:engine` module with deterministic puzzle generation (`PuzzleGenerator`), exact backtracking solver (`ExactSolver`), human-style deduction solver/grader (`HumanSolver`), daily schedule (`DailySchedule`), binary/base64url codec (`PuzzleCodec`), and 200-per-difficulty fallback bank.
- Android `:app` module using Jetpack Compose, Material 3, Hilt DI, Room (with auto-migrations v1→v4 and schema tests), DataStore Preferences, Play Billing (`bonedle_plus`), AdMob + UMP consent, Firebase Analytics, App Links, Play Install Referrer, daily reminder notifications, and Roborazzi screenshot regression tests.
- Static challenge and privacy website (`web/`) built via `./gradlew assembleSite` and published to GitHub Pages.
