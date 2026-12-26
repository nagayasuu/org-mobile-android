# Repository Guidelines

## Project Structure

Org Mobile is an Android client for the Emacs Org Mobile protocol. The repository has one Gradle module, `:app`.

- Start in `app/src/main/java/com/nagayasuu/orgmobile/MainActivity.kt` for the Compose UI. The adjacent `ui/theme/` package defines the Material 3 theme, colors, and typography.
- Keep strings, drawables, and launcher icons in `app/src/main/res/`. Declare Android components in `app/src/main/AndroidManifest.xml`.
- Manage dependency versions in `gradle/libs.versions.toml` and reference their aliases in `app/build.gradle.kts`.
- Check the [package dependency table](docs/references/android-architecture.md#package-dependencies) before placing code or adding dependencies. Keep UI access to application data behind repository APIs.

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

## Command-Query Separation (CQS)

- Separate commands and queries in application APIs. Commands change observable state and return `Unit`. Queries return data without changing observable state.
- Keep getters and `Flow` collection free of writes and sync requests. Expose screen state through read-only `StateFlow` and handle user actions with `Unit`-returning functions.
- Keep checks and updates that must be atomic together inside one command.

See the [CQS examples](docs/references/android-architecture.md#command-query-separation-cqs) for repository and ViewModel APIs.

## Functional Core, Imperative Shell

- Use pure Kotlin functions for Org parsing, validation, formatting, sync planning, conflict detection, and retry decisions. Given the same inputs, they must return the same results without side effects.
- Keep dependencies pointing from the shell to the core. Repositories gather inputs, call the core with immutable values, and carry out its decisions.
- Keep Android APIs, storage, networking, clock reads, and UUID generation in the shell. Pass timestamps and IDs to the core as values when needed.
- Define [who owns each coroutine](docs/references/android-architecture.md#coroutine-ownership-and-main-safety) and how long it should run. Keep repository calls main-safe and propagate cancellation.
- Test core decisions with JUnit 4 using inputs and expected outputs. Use fakes to verify how the shell handles I/O and failures.

See the [sync examples](docs/references/android-architecture.md#functional-core-imperative-shell) for the boundary between decisions and execution.

## High Cohesion and Loose Coupling

- Group code by responsibility and by the rules that cause it to change. Keep related behavior together and avoid catch-all utility files.
- Keep public APIs small and implementation details private. Introduce narrow interfaces where implementations vary or tests need a fake.
- When splitting a component, review both its callers and its dependencies. Keep the split only if it clarifies responsibilities without forcing callers to coordinate internal steps.
- Avoid circular dependencies between packages and between repositories.

See the [package boundaries and examples](docs/references/android-architecture.md#high-cohesion-and-loose-coupling).

## Connascence

- Ask what other code must change to keep a change correct. Keep strong dependencies local and limit how many callers must understand them.
- Prefer explicit names and types across boundaries. Use named arguments for easily confused parameters and domain types or enums for distinct meanings.
- Keep protocol formats and shared algorithms in one place so callers do not duplicate their rules.
- Encapsulate required execution order in a single operation. Coordinate concurrent work on the same resource through a shared owner.
- Publish related state atomically or define how to recover after an interrupted update.

See the [connascence examples](docs/references/android-architecture.md#connascence) for API design and sync behavior.

## Architecture Fitness Functions

- Keep production packages free of direct and indirect dependency cycles, including cycles through the application root package.
- Run `./gradlew :app:testDebugUnitTest` to check the rule locally. Pull request CI runs the same task.
- Keep test fixtures outside the analysis and verify that the test imports production classes. When package boundaries change, resolve cycles by moving shared responsibilities or extracting a contract.
- When introducing a package, review the [planned checks](docs/references/android-architecture.md#planned-checks). Add applicable checks with the first production classes they cover. Update the dependency table and tests together when a boundary changes.

See the [architecture fitness function](docs/references/android-architecture.md#architecture-fitness-functions) for coverage and an example.

## Test-Driven Development (TDD)

Use TDD for features and bug fixes.

Derive expected outcomes from the [Org Mobile acceptance criteria](docs/references/org-mobile.md#acceptance-criteria-by-feature). Follow the [Android testing strategy](docs/references/android-testing.md) for test placement and recovery scenarios. For persistence and sync changes, test interruption and recovery, including what survives a restart and whether a retry could duplicate a write. Use [virtual time and controlled flows](docs/references/android-testing.md#coroutines-and-flows) for asynchronous unit tests.

1. **Red** — Write a test first. Verify it fails for the expected reason.
2. **Green** — Write just enough code to pass.
3. **Refactor** — Improve the code while keeping tests green. Run `./gradlew :app:detekt` and resolve violations before finishing each refactoring.

Do not skip tests or weaken assertions to make a build pass. When a requirement changes, update the expected behavior in the test and explain the change.

Use JUnit 4 for pure Kotlin tests in `app/src/test/java/`. Use AndroidJUnit4 in `app/src/androidTest/java/`, with Compose UI testing or Espresso as needed. Mirror production packages, suffix test classes with `Test`, and describe behavior in method names like `addition_isCorrect`. No coverage threshold is configured.

## Arrange-Act-Assert (AAA)

- **Arrange** the inputs, initial state, and test doubles. Extract repetitive setup into helpers while keeping the conditions that determine the outcome visible in the test.
- **Act** by exercising the behavior under test. Keep this step short and focused.
- **Assert** the expected return value or observable effects.
- Separate phases with one blank line. Avoid extra blank lines within a phase and redundant phase labels. Omit separators when a short test is already clear.

See the [AAA examples](docs/references/android-architecture.md#arrange-act-assert-aaa) for testing pure functions and repository commands.

## Code Coverage

- Use line and branch coverage to find untested behavior. Keep CI free of minimum coverage thresholds.
- Prioritize assertions about data integrity, conflicts, and recovery from sync failures. Avoid tests written solely to raise percentages.
- Before refactoring code with gaps in its tests, capture the current behavior in tests and verify they pass before and after the change.

See [JVM coverage](docs/references/android-architecture.md#jvm-coverage) for report locations and review guidance.

## App Versioning

- Set `versionName` in `app/build.gradle.kts` to `MAJOR.MINOR.PATCH`. Assess changes against the [release compatibility contract](docs/references/org-mobile.md#release-compatibility-contract) since the previous release.
- During initial development (`0.y.z`), increment MINOR for new features or breaking changes and PATCH for compatible fixes. From `1.0.0` onward, increment MAJOR for breaking changes, MINOR for compatible features, and PATCH for compatible fixes. Use the highest applicable change and reset lower components to zero.
- Increment `versionCode` independently for each new distributed build. Use the next integer above the highest code already distributed.
- Record user-visible changes under [Unreleased](CHANGELOG.md#unreleased). Explain breaking changes and any migration steps. At release, move those entries under the version and date and retain an empty Unreleased section. Changes limited to tests, developer documentation, or internal refactoring need no version bump.

## Commits and Pull Requests

Use short, imperative commit subjects. Recent merged commits include a PR number, as in `Initialize Android project (#1)`.

The repository has no PR template. A useful PR description explains what changed and why, links related issues, and lists the checks you ran. Include screenshots for visible UI changes.

After a pull request is merged, delete its working branch from the remote and
the local repository.
