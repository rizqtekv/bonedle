# Security Policy

## Reporting a Vulnerability

If you discover a security vulnerability in Bonedle, please report it responsibly by emailing **vajid.ali@rizqtek.com** rather than opening a public issue. Include steps to reproduce, affected files or versions, and any relevant proof of concept.

## Security Architecture & Controls

- **Secrets Management**: Signing keystores, Play licensing keys, Firebase credentials, and AdMob IDs are never committed to version control. Configure them in `~/.gradle/gradle.properties` or via `BONEDLE_*` environment variables (see `gradle.properties.example` and `.env.example`).
- **Entry-Point Input Validation**: Untrusted external inputs—App Links (`Intent.ACTION_VIEW`), Google Play Install Referrer strings, navigation route parameters, and persisted save payloads—are validated against strict length, character, scheme, authority, and format schemas in `app.bonedle.domain.InputValidator`.
- **In-App Purchase Integrity**: When `bonedle.billing.publicKey` is configured, `PurchaseSignature` verifies Google Play purchase signatures using RSA (`X509EncodedKeySpec`) before granting `bonedle_plus` entitlements.
- **Data Minimization & Backup Scope**: Analytics events and diagnostic breadcrumbs exclude personal data and ad identifiers (`google_analytics_adid_collection_enabled=false`). Android Auto Backup (`backup_rules.xml` / `data_extraction_rules.xml`) explicitly allowlists only player progress databases and preferences.
- **Supply-Chain Verification**: Gradle dependency versions are pinned via `gradle/libs.versions.toml` and `gradle.lockfile`, Gradle wrapper distribution integrity is verified via `distributionSha256Sum`, and pull requests undergo automated OSV vulnerability scanning and Dependabot monitoring.
