---
last_mapped_commit: 8f166358330a670586fcb32a073bb031d43a42db
last_mapped_at: 2026-11-25
---
# Technology Stack

**Analysis Date:** 2026-11-25

## Languages

**Primary:**
- Kotlin 2.3.21 - Application, presentation, persistence, and test code in `app/src/main/java/` and `app/src/test/java/`.

**Secondary:**
- Kotlin Gradle DSL - Android project and module build configuration in `build.gradle.kts` and `app/build.gradle.kts`.
- XML - Android manifest, resources, and backup rules in `app/src/main/AndroidManifest.xml` and `app/src/main/res/`.
- PowerShell 5.1+ - Local containerized release process in `build-release.ps1`.
- YAML - GitHub Actions CI and release automation in `.github/workflows/android.yml`.

## Runtime

**Environment:**
- Android 8.0/API 26 minimum, Android API 36 compile and target SDK, configured in `app/build.gradle.kts`.
- Java 17 source and target compatibility in `app/build.gradle.kts`; JDK 17 is also required by `.github/workflows/android.yml` and `Containerfile.android`.

**Package Manager:**
- Gradle 9.5.0 through the wrapper at `gradle/wrapper/gradle-wrapper.properties`.
- Lockfile: Missing; dependency versions are declared directly in `build.gradle.kts` and `app/build.gradle.kts`.

## Frameworks

**Core:**
- Android Gradle Plugin 9.3.1 - Android application build plugin in `build.gradle.kts`.
- Kotlin Compose plugin 2.3.21 - Compose compiler integration in `build.gradle.kts`.
- Jetpack Compose BOM 2026.06.01 - Declarative UI dependencies in `app/build.gradle.kts`.
- AndroidX Activity, Lifecycle, Navigation, and ViewModel - activity integration, lifecycle-aware state, and navigation in `app/build.gradle.kts` and `app/src/main/java/dev/opentrack/app/`.
- Room 2.8.4 with KSP 2.3.10 - SQLite persistence and generated DAO/database code; configured in `app/build.gradle.kts` and implemented in `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`.
- DataStore Preferences 1.2.1 - app preference persistence in `app/src/main/java/dev/opentrack/app/preferences/AppPreferences.kt`.

**Testing:**
- JUnit 4.13.2, Kotlin Coroutines Test 1.10.2, and Truth 1.4.4 - JVM tests configured in `app/build.gradle.kts` and located in `app/src/test/java/`.
- AndroidX Test, Espresso 3.7.0, Compose UI Test, and Room Testing 2.8.4 - instrumented tests configured in `app/build.gradle.kts` and located in `app/src/androidTest/java/`.

**Build/Dev:**
- KSP - Room annotation processing; schema output is configured at `app/schemas/` by `app/build.gradle.kts`.
- Android Lint and Gradle - verification tasks run by `.github/workflows/android.yml`.
- Podman with a pinned Gradle 9.5.0/JDK 17 image - optional local signed release build in `build-release.ps1` and `Containerfile.android`.

## Key Dependencies

**Critical:**
- `androidx.compose:compose-bom:2026.06.01` - version alignment for the Compose UI stack in `app/build.gradle.kts`.
- `androidx.room:room-runtime:2.8.4`, `room-ktx:2.8.4`, and `room-compiler:2.8.4` - application data persistence in `app/src/main/java/dev/opentrack/app/data/local/`.
- `androidx.datastore:datastore-preferences:1.2.1` - user setting storage in `app/src/main/java/dev/opentrack/app/preferences/AppPreferences.kt`.
- `androidx.navigation:navigation-compose:2.9.8` - Compose navigation in `app/build.gradle.kts` and `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`.

**Infrastructure:**
- `androidx.core:core-ktx:1.17.0` and `androidx.activity:activity-compose:1.13.0` - Android platform and Compose activity APIs used by `app/src/main/java/dev/opentrack/app/MainActivity.kt`.
- `androidx.lifecycle:lifecycle-*-ktx/compose/viewmodel-compose:2.10.0` - lifecycle and ViewModel support for `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`.
- Kotlin serialization 1.8.1 - transitive serialization runtime forcibly aligned in `app/build.gradle.kts` for Room compatibility.

## Configuration

**Environment:**
- Application identity, Android SDK levels, version, Java compatibility, release signing hooks, and dependencies are configured in `app/build.gradle.kts`.
- Gradle performance and AndroidX options are configured in `gradle.properties`.
- Release signing is optional for ordinary builds and uses four `OPENTRACK_*` environment-variable names defined in `app/build.gradle.kts`; values are not stored in the repository.
- `local.properties` is present as local Android SDK configuration; it is not a source-controlled application configuration file.

**Build:**
- Root plugins and repositories: `build.gradle.kts`, `settings.gradle.kts`.
- Gradle distribution pin: `gradle/wrapper/gradle-wrapper.properties`.
- Android module configuration and dependencies: `app/build.gradle.kts`.
- Containerized local release builder: `Containerfile.android`, `build-release.ps1`.
- CI and published-release pipeline: `.github/workflows/android.yml`.

## Platform Requirements

**Development:**
- JDK 17, Android SDK Platform 36, Android Build Tools 36.0.0, and accepted Android SDK licenses, as documented in `README.md`.
- A connected Android device or running emulator is required for instrumented tests declared in `README.md` and `.github/workflows/android.yml`.
- Podman is optional and is only required for the local signed release workflow in `build-release.ps1`.

**Production:**
- A signed Android APK for application ID `dev.opentrack.app`, built from `app/build.gradle.kts` and published through `.github/workflows/android.yml`.

---

*Stack analysis: 2026-11-25*
