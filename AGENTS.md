# Repository Guidelines

## Project Structure

Org Mobile is an Android client for the Emacs Org Mobile protocol. The repository has one Gradle module, `:app`.

- Start in `app/src/main/java/com/nagayasuu/orgmobile/MainActivity.kt` for the Compose UI. The adjacent `ui/theme/` package defines the Material 3 theme, colors, and typography.
- Keep strings, drawables, and launcher icons in `app/src/main/res/`. Declare Android components in `app/src/main/AndroidManifest.xml`.
- Manage dependency versions in `gradle/libs.versions.toml` and reference their aliases in `app/build.gradle.kts`.
- Check the [package dependency table](docs/guidelines/architecture.md#package-dependencies) before placing code or adding dependencies. Keep UI access to application data behind repository APIs.

## Build, Run, and Check

Install Android SDK Platform 37.1. Gradle requests JDK 25 for its daemon. Keep the local SDK path in the ignored `local.properties` file. Run the Gradle wrapper from the repository root.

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

Add the Android SDK's `platform-tools` directory to your `PATH` before using `adb`. After installation, launch the app with `adb shell am start -n com.nagayasuu.orgmobile/.MainActivity`.

## Static Analysis

- Fix the cause of each finding. Preserve behavior and keep related logic together when reducing complexity. Do not split functions solely to meet a line limit.
- Do not disable rules, raise thresholds, or add baseline entries solely to pass checks. When a suppression is justified, use the narrowest scope and explain why in a nearby comment. Never suppress `GlobalCoroutineUsage` or `SuspendFunSwallowedCancellation`.
- Before completing implementation, run both detekt commands above, Android Lint, and all relevant tests. Report any checks that could not run and why.

## Coding Style and Naming

Follow official Kotlin style (`gradle.properties`). Use four-space indentation, PascalCase for classes and UI composables, and camelCase for other functions and variables. Accept `modifier: Modifier = Modifier` in reusable UI composables. Wrap previews in `OrgMobileTheme`. Use lowercase resource filenames with underscores, such as `ic_launcher_foreground.xml`.

## Development Workflow

Follow the [development workflow](docs/guidelines/development-workflow.md) from task review through verification and PR cleanup.

- Derive expected behavior from the [Android acceptance criteria](docs/product-specs/android-client.md#acceptance-criteria-by-feature). Check the [Org Mobile protocol](docs/references/org/org-mobile.md) and [Emacs verification procedures](docs/references/org/org-mobile-verification.md) for interoperability questions.
- Follow the [architecture guidelines](docs/guidelines/architecture.md). Separate commands from queries, keep decisions pure and isolate I/O in repositories. Define coroutine ownership and propagate cancellation.
- Use [TDD](docs/guidelines/testing.md#test-driven-development) for features and fixes. Verify the expected failure before implementing. Run `./gradlew :app:detekt` and resolve findings before finishing each refactoring.
- Follow the [testing strategy](docs/guidelines/testing.md) for test placement, AAA, virtual time and coverage. For persistence and sync, verify interruption, recovery after restart and duplicate-write prevention.

## Architecture Fitness Functions

- Keep production packages free of direct and indirect dependency cycles, including cycles through the application root package.
- Run `./gradlew :app:testDebugUnitTest` to check the rule locally. Pull request CI runs the same task.
- Keep test fixtures outside the analysis and verify that the test imports production classes. When package boundaries change, resolve cycles by moving shared responsibilities or extracting a contract.
- When introducing a package, review the [planned checks](docs/guidelines/architecture.md#planned-checks). Add applicable checks with the first production classes they cover. Update the dependency table and tests together when a boundary changes.

## App Versioning

- Set `versionName` in `app/build.gradle.kts` to `MAJOR.MINOR.PATCH`. Assess changes against the [release compatibility contract](docs/product-specs/android-client.md#release-compatibility-contract) since the previous release.
- During initial development (`0.y.z`), increment MINOR for new features or breaking changes and PATCH for compatible fixes. From `1.0.0` onward, increment MAJOR for breaking changes, MINOR for compatible features, and PATCH for compatible fixes. Use the highest applicable change and reset lower components to zero.
- Increment `versionCode` independently for each new distributed build. Use the next integer above the highest code already distributed.
- Record user-visible changes under [Unreleased](CHANGELOG.md#unreleased). Explain breaking changes and any migration steps. At release, move those entries under the version and date and retain an empty Unreleased section. Changes limited to tests, developer documentation, or internal refactoring need no version bump.

## Commits and Pull Requests

Follow the [commit and PR guidelines](docs/guidelines/development-workflow.md#commits-and-pull-requests). After merge, delete the working branch locally and remotely.
