# Repository Guidelines

## Project Structure

Org Mobile is an Android client for the Emacs Org Mobile protocol. The repository has one Gradle module, `:app`.

- The Compose UI starts in `app/src/main/java/com/nagayasuu/orgmobile/MainActivity.kt`. The adjacent `ui/theme/` package defines the Material 3 theme, colors, and typography.
- Keep strings, drawables, and launcher icons in `app/src/main/res/`. Declare Android components in `app/src/main/AndroidManifest.xml`.
- Define dependency versions in `gradle/libs.versions.toml`. Use the aliases in `app/build.gradle.kts`.

## Build, Run, and Check

Install Android SDK Platform 37.1. The Gradle daemon requests JDK 25. Set the SDK path in the ignored `local.properties` file. Run the wrapper from the repository root.

| Command | Purpose |
| --- | --- |
| `./gradlew :app:assembleDebug` | Build `app/build/outputs/apk/debug/app-debug.apk`. |
| `./gradlew :app:installDebug` | Install the debug app on a connected device or emulator running API 35 or higher. |
| `./gradlew :app:testDebugUnitTest` | Run local JVM tests. |
| `./gradlew :app:createDebugUnitTestCoverageReport` | Run JVM tests and generate JaCoCo HTML and XML reports. |
| `./gradlew :app:connectedDebugAndroidTest` | Run instrumented tests on a connected device or emulator. |
| `./gradlew :app:detekt` | Check all Kotlin source and tests using detekt defaults and `config/detekt/detekt.yml`. |
| `./gradlew :app:detektDebug :app:detektDebugUnitTest :app:detektDebugAndroidTest` | Run rules that require type resolution on the debug app, JVM tests, and instrumented tests. |
| `./gradlew :app:lintDebug` | Run Android Lint and review findings in `app/build/reports/lint-results-debug.html`. |

Add the SDK's `platform-tools` directory to `PATH` before using `adb`. Launch the installed app with `adb shell am start -n com.nagayasuu.orgmobile/.MainActivity`.

### Emulator graphics in Codex

When Codex starts an AVD, use the SDK emulator with `-gpu host`, including for headless runs with `-no-window`. If the sandbox hides the host GPU devices, request approval to run the launch command outside the sandbox with `sandbox_permissions: "require_escalated"`. Check the startup log for the actual hardware renderer in `Graphics Adapter` or `Selecting Vulkan device`. If hardware rendering fails, report the failure before retrying with software rendering.

### Required checks

Before completing implementation, run both detekt commands above, Android Lint, and all relevant tests. Resolve findings. List any checks you could not run and explain why.

## Static Analysis

- Fix the cause of each finding. Preserve behavior and keep related logic together. Do not split functions solely to meet a line limit.
- Do not disable rules, raise thresholds, or add baseline entries solely to pass checks.
- Limit justified suppressions to the narrowest scope. Explain each in a nearby comment. Never suppress `GlobalCoroutineUsage` or `SuspendFunSwallowedCancellation`.

## Coding Style and Naming

Follow official Kotlin style (`gradle.properties`) and indent with four spaces.

| Element | Convention | Example |
| --- | --- | --- |
| Classes and UI composables | PascalCase | `MainActivity`, `Greeting` |
| Other functions and variables | camelCase | `onCreate`, `innerPadding` |
| Resource filenames | Lowercase with underscores | `ic_launcher_foreground.xml` |

Reusable UI composables must accept `modifier: Modifier = Modifier`. Wrap previews in `OrgMobileTheme`.

## Development Workflow

Follow the [development workflow](docs/guidelines/development-workflow.md).

- Use the [Android acceptance criteria](docs/product-specs/android-client.md#acceptance-criteria-by-feature) to define expected behavior. For interoperability, check the [protocol](docs/references/org/org-mobile.md) and [Emacs verification procedures](docs/references/org/org-mobile-verification.md).
- Use [TDD](docs/guidelines/testing.md#test-driven-development) for features and fixes. Follow the [verification workflow](docs/guidelines/development-workflow.md#implement-and-verify) for each applicable change.
- Follow the [testing strategy](docs/guidelines/testing.md) for test placement, Arrange-Act-Assert, virtual time, and coverage. For persistence and sync, use the [compatibility and recovery scenarios](docs/guidelines/testing.md#compatibility-and-recovery-scenarios).
- Finish with the [required checks](#required-checks).

## Architecture

Follow the [architecture guidelines](docs/guidelines/architecture.md). Check the [package dependency table](docs/guidelines/architecture.md#package-dependencies) before placing code or adding dependencies.

- Access application data from the UI only through repository APIs.
- Separate commands from queries. Keep decisions pure. Isolate storage and network I/O behind repositories.
- Define coroutine ownership and propagate cancellation.

### Architecture Fitness Functions

- Keep production packages free of direct and indirect cycles, including cycles through the root package. Follow the [architecture checks](docs/guidelines/architecture.md#architecture-fitness-functions) for automated and manual verification.
- Review the [planned checks](docs/guidelines/architecture.md#planned-checks) for each new package.
- Update the dependency table and tests together when a boundary changes.

## App Versioning

Set `versionName` in `app/build.gradle.kts` to `MAJOR.MINOR.PATCH`. Classify changes under the [release compatibility contract](docs/product-specs/android-client.md#release-compatibility-contract). Apply the first matching row once per release.

| Changes since the previous release | Initial development (`0.y.z`) | From `1.0.0` onward |
| --- | --- | --- |
| Any breaking change | MINOR | MAJOR |
| Any compatible new feature | MINOR | MINOR |
| Any compatible fix | PATCH | PATCH |
| Only tests, developer documentation, or internal refactoring | No change required | No change required |

Increment the selected component by one and reset lower components to zero. For each distributed build, set `versionCode = max(previously distributed version codes) + 1` independently of `versionName`.

Record user-visible changes under [Unreleased](CHANGELOG.md#unreleased). Explain breaking changes and migration steps. At release, move the entries under the version and date. Keep an empty Unreleased section.

## Commits and Pull Requests

Follow the [commit and PR guidelines](docs/guidelines/development-workflow.md#commits-and-pull-requests), including post-merge cleanup.
