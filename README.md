# Silence Launcher

Android launcher project extracted from the supplied Phase 1–7 source bundle. All existing feature modules are retained.

## Project status

- Source files extracted: 33 original configuration/source/resource files.
- Added a launcher vector icon because the original manifest referenced a missing mipmap resource.
- Added the lifecycle runtime dependency required by `lifecycleScope`.
- Removed the legacy Kotlin Android Gradle plugin application because AGP 9 provides built-in Kotlin; retained the Kotlin Compose compiler plugin.
- Corrected DataStore backup rules to target the actual `files/datastore` location.
- Added initial calculator unit tests.
- No feature has intentionally been removed.

## Build

Open this folder in Android Studio, allow Gradle sync, then select **Build > Generate App Bundles or APKs > Generate APKs**. The project requires Android SDK 36 and Java 17 or newer.

Command-line build after Gradle is available (AGP 9.2 requires Gradle 9.4.1):

```bash
gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

A GitHub Actions workflow is included at `.github/workflows/android-build.yml`. After pushing this folder to a GitHub repository, it runs unit tests, builds debug and release APKs, reports their sizes, and uploads the APK files as a workflow artifact.

## Verification status

This environment does not contain Gradle, the Android SDK, or network access to install them. Therefore no APK has been built, installed, or runtime-tested here. Dependency resolution and compilation remain to be verified in Android Studio. Do not treat this source archive as an APK.
