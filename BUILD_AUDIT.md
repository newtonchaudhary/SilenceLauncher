# Silence Launcher — Initial Build Audit

## Confirmed source-package issues fixed

1. **Missing launcher icon:** the original manifest referenced `@mipmap/ic_launcher`, but the supplied bundle contained no mipmap icon. Added a vector icon and updated the manifest reference.
2. **Missing Lifecycle dependency:** `MainActivity` imports `androidx.lifecycle.lifecycleScope`, but the original dependency list did not declare Lifecycle Runtime KTX. Added it explicitly.
3. **DataStore backup path mismatch:** the original backup XML described the DataStore file as `sharedpref`, while the backup agent references `datastore/silence_launcher_prefs.preferences_pb` under the app's files directory. Updated both backup XML rules to use the `file` domain and matching relative path.
4. **Gradle version alignment:** AGP 9.2 requires Gradle 9.4.1 or newer. Added Gradle 9.4.1 wrapper properties and selected that version in the CI workflow. Kotlin 2.5.0's published compatibility range includes Gradle 9.4.1 and AGP 9.2.x.
5. **Kotlin plugin migration:** AGP 9 has built-in Kotlin support. Removed the separate `org.jetbrains.kotlin.android` plugin application, while retaining the Kotlin Compose plugin.
6. **Initial calculator tests:** added unit tests for precedence, parentheses/unary minus, division by zero, and invalid trailing input.

## Not yet verified

- A real Gradle dependency sync.
- Kotlin/Compose/Health Connect compilation.
- Unit test execution.
- Debug/release APK creation.
- APK installation and launcher selection on a physical Android device.
- Runtime permissions and optional integrations (calendar, usage access, notifications, Health Connect, media sessions, exact alarms, wallpaper, weather).
- Actual APK/AAB size and R8/resource-shrinker behavior.

## Environment blocker

The working environment has Java 21 but does not have Gradle, Android SDK/platform 36, build-tools 36.0.0, or network access to install them. Consequently this audit does not claim a successful build or a tested APK. A GitHub Actions workflow is included to perform the first real build in a hosted Android build environment after the project is pushed to a repository.

## Feature preservation

No original feature module or source file was intentionally deleted. The changes above address packaging/build setup and add tests only.
