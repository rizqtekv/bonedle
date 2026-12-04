# Bonedle: Domino Logic Puzzle

Android puzzle game built with Kotlin Multiplatform and Jetpack Compose. Place every domino so each coloured region's rule holds; every board has exactly one solution and can be solved by logic alone.

## Modules

| Module | Contents |
|---|---|
| `:engine` | Pure Kotlin (Multiplatform `commonMain` + JVM target today, ready for JS/iOS). Model, deterministic PRNG, exact solver, human-style solver and grader, generator, daily schedule, binary/base64url codec, fallback bank. |
| `:app` | Android app: Compose UI, Hilt DI, Room (migrations v1–v4) / DataStore persistence, entry-point validation, Timber + optional Crashlytics diagnostics, sharing, App Links, reminders, Play Billing, AdMob/UMP. |
| `web/` | Website on GitHub Pages: challenge page, privacy policy, App Link verification (see [web/README.md](web/README.md)). |

## Engine at a glance

- `PuzzleGenerator.generate(seed, difficulty)` — deterministic: the same seed gives a byte-identical board on every platform.
- `DailySchedule.puzzle(number, difficulty)` — global daily boards (`DailySchedule.LAUNCH_DATE` is #1).
- `ExactSolver.solve(...)` — counts solutions (capped), used for uniqueness verification.
- `HumanSolver.grade(...)` / `nextDeduction(...)` — 8-level sound deduction grading and step hints.
- `RuleCheck` — region status and solved detection for the player's board.
- `PuzzleCodec` / `PuzzleBank` — canonical binary/base64url encoding and the bundled 200-per-difficulty fallback bank.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for full architecture notes.

## Quickstart from a Fresh Clone

**Prerequisites:** JDK 17 & JDK 21, Android SDK (`compileSdk = 37`, `targetSdk = 36`), or open in the included `.devcontainer/devcontainer.json` / `Dockerfile`.

No API keys or signing keystores are required to build, run all tests, lint, or assemble unsigned release builds.

```bash
# 1. Pure-Kotlin engine tests (unit, golden, differential, 300-board property sample, 730-day dailies)
./gradlew :engine:jvmTest

# 2. Android unit tests, ViewModel/Compose UI tests, and Roborazzi screenshot checks
./gradlew :app:testDebugUnitTest :app:verifyRoborazziDebug

# 3. Code style, static analysis, and Android Lint
./gradlew ktlintCheck detekt :app:lintDebug

# 4. Code coverage reports and threshold verification (build/reports/kover/html/index.html)
./gradlew koverHtmlReport koverXmlReport koverVerify

# 5. Unsigned release APK and static website (build/site)
./gradlew :app:assembleRelease assembleSite
```

Additional commands:

```bash
./gradlew :engine:propertyTest      # spec suite: 10,000 boards per difficulty (writes build/reports/engine/)
./gradlew :engine:performanceTest   # generation-time budgets, measured alone
./gradlew :engine:generateBank      # regenerate the 200-per-difficulty fallback bank
./gradlew :app:recordRoborazziDebug # re-record screenshots after an intentional UI change
```

`-Pbonedle.propertyCount=N` changes the property sample size; `-Pbonedle.jfr=<file>` records a Flight Recorder profile of `jvmTest`.

## Configuration & Secrets

`bonedle.siteUrl` is required and already set in `gradle.properties`. All telemetry, monetization, and release-signing values are **optional** and read from `-Pbonedle.<name>`, `~/.gradle/gradle.properties`, or matching `BONEDLE_*` environment variables (never commit real secrets).

See [`gradle.properties.example`](gradle.properties.example) and [`.env.example`](.env.example) for ready-to-copy templates.

| Property | Env Var Fallback | Default | Use |
|---|---|---|---|
| `bonedle.siteUrl` | `BONEDLE_SITE_URL` | `https://rizqtekv.github.io/bonedle` | Challenge links, App Links, privacy policy. |
| `bonedle.firebase.*` (`appId`, `apiKey`, `projectId`, `senderId`) | `BONEDLE_FIREBASE_*` | empty | Optional Firebase Analytics & Crashlytics; off when omitted. |
| `bonedle.certSha256` | `BONEDLE_CERT_SHA256` | empty | Signing fingerprints for `./gradlew :app:writeAssetLinks`. |
| `bonedle.admob.*` (`appId`, `rewardedHint`, `rewardedFreeze`, `interstitial`) | `BONEDLE_ADMOB_*` | empty | Debug builds use Google test ads; release disables ads unless all units are set. |
| `bonedle.admob.publisherId` | `BONEDLE_ADMOB_PUBLISHER_ID` | empty | `pub-…`, for `./gradlew :app:writeAppAdsTxt`. |
| `bonedle.billing.publicKey` | `BONEDLE_BILLING_PUBLIC_KEY` | empty | Play licensing RSA key verifying `bonedle_plus` purchase signatures. |
| `bonedle.signing.*` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) | `BONEDLE_SIGNING_*` | empty | Release signing (keep in `~/.gradle/gradle.properties`). |
| `bonedle.ads.debugNow`, `bonedle.ump.debugEea`, `bonedle.ump.testDevice` | `BONEDLE_ADS_DEBUG_NOW`, `BONEDLE_UMP_*` | `false` / empty | Debug-only toggles for ads/UMP consent testing. |

## Project Documentation

- [Contributing Guide](CONTRIBUTING.md)
- [Architecture Overview](docs/ARCHITECTURE.md)
- [Play Store Release Guide](docs/PLAY_RELEASE_GUIDE.md)
- [Security Policy](SECURITY.md)
- [Changelog](CHANGELOG.md)
