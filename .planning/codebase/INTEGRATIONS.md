---
last_mapped_commit: 8f166358330a670586fcb32a073bb031d43a42db
last_mapped_at: 2026-11-25
---
# External Integrations

**Analysis Date:** 2026-11-25

## APIs & External Services

**Android platform services:**
- Storage Access Framework - creates ZIP/CSV files and opens backup files via system document providers in `app/src/main/java/dev/opentrack/app/MainActivity.kt`.
  - SDK/Client: AndroidX Activity Result APIs (`androidx.activity:activity-compose:1.13.0` in `app/build.gradle.kts`)
  - Auth: Not applicable; access is granted by the user-selected document URI.
- Android Auto Backup and device transfer - includes application database, shared preferences, and DataStore files according to `app/src/main/res/xml/backup_rules.xml` and `app/src/main/res/xml/data_extraction_rules.xml`.
  - SDK/Client: Android platform backup service configured by `app/src/main/AndroidManifest.xml`.
  - Auth: Not applicable.
- Android system backup settings - opens `android.settings.BACKUP_SETTINGS` from `app/src/main/java/dev/opentrack/app/MainActivity.kt`.
  - SDK/Client: Android `Intent` API.
  - Auth: Not applicable.
- GitHub and Apache license pages - opened only when a user taps About-screen links in `app/src/main/java/dev/opentrack/app/ui/screen/AboutScreen.kt`.
  - SDK/Client: Compose `LocalUriHandler`.
  - Auth: Not applicable.

**Runtime network services:**
- Not detected. `app/src/main/AndroidManifest.xml` declares no network permission, and runtime dependencies in `app/build.gradle.kts` include no HTTP client, backend SDK, analytics, crash-reporting, or identity SDK.

## Data Storage

**Databases:**
- App-private SQLite through Room.
  - Connection: local database named `opentrack.db`, created in `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`.
  - Client: `androidx.room:room-runtime:2.8.4` and `room-ktx:2.8.4`, configured in `app/build.gradle.kts`.

**File Storage:**
- App-private Android storage for the Room database and DataStore preferences; system-selected document providers handle manual ZIP backup, ZIP restore, and CSV export in `app/src/main/java/dev/opentrack/app/MainActivity.kt`.

**Caching:**
- No dedicated cache service detected. Gradle build caching is enabled for builds by `gradle.properties`, not by the running app.

## Authentication & Identity

**Auth Provider:**
- Not applicable. The application has no accounts, login flow, or external identity SDK in `app/src/main/` or `app/build.gradle.kts`.
  - Implementation: Local-first application with no runtime authentication.

## Monitoring & Observability

**Error Tracking:**
- None detected in `app/build.gradle.kts` and `app/src/main/`.

**Logs:**
- No structured production logging integration detected in `app/src/main/`.

## CI/CD & Deployment

**Hosting:**
- GitHub Releases publishes versioned, signed APK and SHA-256 checksum assets from `.github/workflows/android.yml`.

**CI Pipeline:**
- GitHub Actions workflow `.github/workflows/android.yml` runs JVM tests, lint, debug builds, instrumented emulator tests, signed release builds for `v*` tags, and release publication.
- GitHub Actions artifact storage retains verification reports, debug APKs, instrumented-test reports, and release artifacts as configured in `.github/workflows/android.yml`.
- Optional local release automation uses Podman and the pinned Android toolchain in `build-release.ps1` and `Containerfile.android`.

## Environment Configuration

**Required env vars:**
- Runtime app: None detected in `app/src/main/`.
- Local or CI release signing: `OPENTRACK_KEYSTORE_FILE`, `OPENTRACK_KEYSTORE_PASSWORD`, `OPENTRACK_KEY_ALIAS`, and `OPENTRACK_KEY_PASSWORD`, referenced by `app/build.gradle.kts` and `build-release.ps1`.
- CI signing input additionally uses the GitHub Actions secret name `OPENTRACK_KEYSTORE_BASE64`, and certificate verification uses `OPENTRACK_SIGNING_CERT_SHA256`, in `.github/workflows/android.yml`.

**Secrets location:**
- GitHub Actions release-environment secrets and variables supply CI signing material in `.github/workflows/android.yml`.
- The optional local Podman release flow receives external signing material through environment variables or creates managed signing material outside the repository, as specified in `build-release.ps1`.

## Webhooks & Callbacks

**Incoming:**
- None detected. `.github/workflows/android.yml` is triggered by GitHub push, pull-request, and manual workflow events, not by an application HTTP endpoint.

**Outgoing:**
- GitHub Releases API publication through the GitHub CLI in `.github/workflows/android.yml`.
- User-initiated external browser links only, from `app/src/main/java/dev/opentrack/app/ui/screen/AboutScreen.kt`.

---

*Integration audit: 2026-11-25*
