# Repository Guidelines

## Project Structure

Org Mobile is an Android client for the Emacs Org Mobile protocol. The repository has one Gradle module, `:app`.

- Start in `app/src/main/java/com/nagayasuu/orgmobile/MainActivity.kt` for the Compose UI. The adjacent `ui/theme/` package defines the Material 3 theme, colors, and typography.
- Keep strings, drawables, and launcher icons in `app/src/main/res/`. Declare Android components in `app/src/main/AndroidManifest.xml`.
- Manage dependency versions in `gradle/libs.versions.toml` and reference their aliases in `app/build.gradle.kts`.

## Build, Run, and Check

Install Android SDK Platform 37.1. Gradle requests JDK 25 for its daemon. Keep the local SDK path in the ignored `local.properties` file. Run the Gradle wrapper from the repository root.

| Command | Purpose |
| --- | --- |
| `./gradlew :app:assembleDebug` | Build `app/build/outputs/apk/debug/app-debug.apk`. |
| `./gradlew :app:installDebug` | Install the debug app on a connected device or emulator running API 35 or higher. |
| `./gradlew :app:testDebugUnitTest` | Run local JVM tests. |
| `./gradlew :app:connectedDebugAndroidTest` | Run instrumented tests on a connected device or emulator. |
| `./gradlew :app:detekt` | Check Kotlin source and tests against `config/detekt/detekt.yml`. |
| `./gradlew :app:lintDebug` | Run Android Lint and review findings in `app/build/reports/lint-results-debug.html`. |

Add the Android SDK's `platform-tools` directory to your `PATH` before using `adb`. After installation, launch the app with `adb shell am start -n com.nagayasuu.orgmobile/.MainActivity`.

## Coding Style and Naming

Follow official Kotlin style (`gradle.properties`). Use four-space indentation, PascalCase for classes and UI composables, and camelCase for other functions and variables. Accept `modifier: Modifier = Modifier` in reusable UI composables. Wrap previews in `OrgMobileTheme`. Use lowercase resource filenames with underscores, such as `ic_launcher_foreground.xml`.

## Test-Driven Development (TDD)

Use TDD for features and bug fixes.

1. **Red** — Write a test first. Verify it fails for the expected reason.
2. **Green** — Write just enough code to pass.
3. **Refactor** — Improve the code while keeping tests green. Run `./gradlew :app:detekt` and resolve violations before finishing each refactoring.

Run all relevant tests and Android Lint before completing implementation.

Use JUnit 4 for pure Kotlin tests in `app/src/test/java/`. Use AndroidJUnit4 in `app/src/androidTest/java/`, with Compose UI testing or Espresso as needed. Mirror production packages, suffix test classes with `Test`, and describe behavior in method names like `addition_isCorrect`. No coverage threshold is configured.

## Commits and Pull Requests

Use short, imperative commit subjects. Recent merged commits include a PR number, as in `Initialize Android project (#1)`.

The repository has no PR template. A useful PR description explains what changed and why, links related issues, and lists the checks you ran. Include screenshots for visible UI changes.

After a pull request is merged, delete its working branch from the remote and
the local repository.
