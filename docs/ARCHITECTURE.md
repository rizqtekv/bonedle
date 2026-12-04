# Bonedle Architecture

## Module Separation

```
:engine (Kotlin Multiplatform - commonMain)
  ├── model/       Immutable board, domino, rule, placement, difficulty, technique types
  ├── random/      Deterministic SplitMix64 & Xoshiro256StarStar PRNGs
  ├── rules/       Region rule evaluation & puzzle invariant validation
  ├── solver/      Bitmask/constraint-propagation ExactSolver (uniqueness proof)
  ├── grader/      Sound 8-level HumanSolver deduction grader & Knowledge state
  ├── generator/   Deterministic PuzzleGenerator (shape, tiling, values, regions, repair, grade)
  ├── game/        Immutable Game session state machine, MoveResult, HintEngine, GameCodec
  ├── daily/       CalendarDate, DailySchedule, Streaks
  ├── tutorial/    Curated onboarding tutorial boards
  └── codec/       Deterministic binary/base64url PuzzleCodec & fallback PuzzleBank

:app (Android Jetpack Compose + Hilt + Room + DataStore)
  ├── di/          Hilt dependency graph & dispatchers
  ├── diagnostics/ Timber logging trees, ErrorReporter (optional Crashlytics), HealthMonitor
  ├── domain/      InputValidator, Links, Referrer, StatsCalculator, Growth policies
  ├── data/        Room DB (auto-migrations v1->v4), DataStore preferences, repositories
  ├── feature/     MVVM/MVI ViewModels & stateless Compose screens (home, play, solved, stats, archive, settings, plus)
  ├── navigation/  Type-safe kotlinx.serialization Navigation routes
  ├── ads/         AdPolicy, ConsentManager (UMP), AdsController (AdMob), SessionTracker
  ├── billing/     PlayBilling & BillingRepository with RSA signature verification
  ├── analytics/   Typed Analytics events & FirebaseSetup (off when unconfigured)
  └── notifications/ Daily reminder AlarmManager scheduler & BroadcastReceiver
```

## Key Design Invariants

1. **Cross-platform determinism**: `:engine` uses zero platform/JVM time or reflection in generation; identical `(seed, difficulty)` inputs produce byte-identical `PuzzleCodec` bytes everywhere.
2. **Entry-point validation**: All untrusted external strings (App Links, Play Install Referrer, route arguments, persisted payloads) pass through `InputValidator` before decoding or persistence.
3. **Observability without PII**: `BonedleLogging` (`Timber`) and `ErrorReporter` keep analytics and crash breadcrumbs strictly free of PII, ad IDs, or credentials, while gracefully no-oping when Firebase credentials are absent.
4. **Offline-first persistence**: Room holds active board saves (`saved_games`), completions (`results`), freezes (`streak_freezes`), and head-to-head challenges (`challenges`), while DataStore stores preferences and cached Plus entitlements.
