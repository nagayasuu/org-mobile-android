# Proposed Android architecture for Org Mobile

**Emacs manages the original Org files. Android renders each screen from data stored on the device.** Keep notes created on Android (captures) and edit requests separate from downloaded files. If the connection drops, users can still browse the last file list and keep their drafts.

This proposal applies [Android's architecture recommendations](https://developer.android.com/topic/architecture/recommendations) to the [Org Mobile client requirements](org-mobile.md#7-android-client-compatibility-requirements). The priorities reflect this project's needs. Class and package names are provisional.

| Priority | Approach | Purpose in Org Mobile |
| --- | --- | --- |
| Highest | Offline-first | Show the last successful download and protect local changes. |
| Highest | Repository pattern | Keep file access and sync logic out of the UI. |
| High | Unidirectional data flow (UDF) | Give user actions a consistent path to update the UI. |
| High | ViewModel and StateFlow | Manage the file list, refresh status, and pending upload count for each screen. |
| High | Dependency injection (DI) | Switch sync destinations and reproduce connection failures and lost responses in tests. |

## 1. Offline-first

Following [Android's offline-first guidance](https://developer.android.com/topic/architecture/data-layer/offline-first), use local storage as the sole source of data for the UI. The data layer handles access to the sync destination.

| Data stored on the device | Suggested storage | When to update |
| --- | --- | --- |
| Files from the last successful download (the snapshot) | App-specific storage for files, Room for the file list and verification metadata | Once all required files are available and verification is complete. |
| Drafts, pending changes, and upload history | Room | When the user saves input or an upload changes state. |
| Selected sync destination and index path | DataStore | When settings change. |

### Single source of truth

Emacs owns the original files. For each destination, the last committed snapshot supplies both the listing and the bytes Android displays. A response from staging becomes visible only after local publication succeeds. Keep a draft or pending edit in its own record and overlay it for display so a refresh cannot erase it. Derive upload counts from persisted records. The ViewModel owns transient screen state such as refresh progress.

### Refreshing the file list

1. Show the previous snapshot immediately. On first use, tell the user if no snapshot is available yet.
2. Follow the [incremental download procedure](org-mobile.md#recommended-incremental-download-procedure-for-android). Read the index first, then download changed files to a separate location.
3. Switch to the new snapshot once the file list and all required files are ready. If the refresh fails, keep the previous list visible and show the error.

Identify each sync destination by its staging root, account, and index path. When the user switches destinations, keep pending changes associated with their original destination.

### Saving a capture

Save the capture locally first and update the pending upload count. Before uploading, reread `mobileorg.org` in the staging area and append the capture while preserving the existing contents. Persist the upload state of each record.

| State | When to set it and what to do next |
| --- | --- |
| Unsent | If the operation fails before the write begins, keep the record in this state. |
| Uploading | Set this state immediately before starting the write. |
| Written to staging | Set this state once the write is confirmed. The outcome of the Emacs import remains unknown. |
| Outcome unknown | If the response is lost or the app restarts with the record still marked **Uploading**, stop automatic retries and check the outcome. |

[Retry tests in Emacs](org-mobile.md#conflicts-and-retries) showed that resending a capture can create duplicates and sending the same completion twice can advance a repeating task's schedule twice. When the outcome is unknown, follow the [storage and retry guidance](org-mobile.md#recommended-storage-and-retry-behavior). Compare the contents before the write, the intended result, and a fresh download. If the outcome is still unclear, keep the history and ask the user to review it.

### Retry decisions

Apply the [storage and retry rules](org-mobile.md#recommended-storage-and-retry-behavior) before scheduling work. Check for an unresolved earlier write first, even if the latest read returns an empty file.

| Observation | Next action |
| --- | --- |
| A read fails temporarily or connectivity drops before any write | Keep the snapshot and unsent changes. Retry transient failures with bounded backoff and recheck the destination before writing. |
| Authentication fails, folder access expires, or the format is unsupported | Stop and preserve local data. Resume only after credentials, permissions or format issues are resolved. |
| A conditional WebDAV write returns HTTP 412 | Keep the changes unsent. Discard the stale payload, read the latest file and revalidate before rebuilding it. |
| A write may have succeeded, including interruption during a write | Record **Outcome unknown** and reconcile as described above. Never replay the append automatically. |
| The user cancels | Propagate cancellation and stop scheduling retries. Preserve the record according to whether the write started and whether its outcome is known. |

## 2. Repository pattern

Following [Android's data layer guidance](https://developer.android.com/topic/architecture/data-layer), use repositories as the UI's entry points to application data. Start with `OrgRepository` for browsing files. Split responsibilities as you add capture and upload support.

| Proposed component | Responsibilities |
| --- | --- |
| `OrgRepository` | Manage snapshots and provide the saved file list and file contents. |
| `CaptureRepository` | Store drafts and pending records. Expose the pending upload count and each record's upload state. |
| `SyncRepository` | Serialize downloads and uploads for each destination. Coordinate checks before uploads and record the results. |
| `StagingDataSource` | Read and write files in the staging area. Handle differences between shared folders accessed through the Storage Access Framework (SAF) and WebDAV. |

Expose changing data such as the file list through `Flow`. Use `suspend` functions for one-time operations such as refreshing or saving. ViewModels call repositories, leaving file and database access to the data layer.

Account for the [write requirements of each storage option](org-mobile.md#recommended-storage-options). For example, distinguish a read-only folder from a folder the app failed to read. Treating a failed read as an empty file could overwrite existing captures.

### Coroutine ownership and main safety

Follow [Android’s coroutine guidance](https://developer.android.com/kotlin/coroutines/coroutines-best-practices). Make repository operations safe to call from the main thread. The component performing blocking I/O switches to an injected I/O dispatcher. The shell moves expensive parsing off the main thread and passes ordinary values to the core. A suspend function alone does not move work to another thread.

| Operation | Owner and lifetime |
| --- | --- |
| Observe screen state | Collect while the screen is active. Reopening it only resumes observation. |
| Search or cancellable manual refresh | The ViewModel starts work in `viewModelScope`. Clearing it cancels the work. Keep unpublished files separate from the committed snapshot. |
| Save a capture that must survive navigation | The repository completes the local write in an injected scope that outlives the screen. Report success only after commit. An in-memory scope cannot survive process death. |
| Sync that must resume after process death | Persist pending work first. If background scheduling is needed, a WorkManager worker can resume from storage. Manual and scheduled requests share one coordinator per destination and the same retry decisions. |

### Command-query separation (CQS)

A query returns data without changing observable state. A command changes state and returns `Unit`. For example, opening the file list should work offline even when the snapshot is stale. Collecting `observeSnapshot()` reads local data only. An explicit `refresh()` command starts the download.

```kotlin
interface OrgRepository {
    fun observeSnapshot(): Flow<Snapshot?>
    suspend fun getFile(path: String): OrgFile?

    suspend fun refresh()
}

interface CaptureRepository {
    fun observeUploadState(id: CaptureId): Flow<UploadState>

    suspend fun saveCapture(capture: Capture)
}
```

Both queries and commands can suspend. For example, `getFile()` may wait for a local read. If the file is missing, it returns `null` without initiating a download.

The public members of `FilesViewModel` follow the same convention. Compose reads the screen state and calls the command from the refresh callback.

```kotlin
val uiState: StateFlow<FilesUiState>
fun refresh()
```

When the user requests a refresh, `FilesViewModel` sets `isRefreshing` and calls the repository command. On success, the snapshot flow supplies the updated list. If the repository throws an I/O exception, the ViewModel sets `refreshError` and keeps the previous list visible. It clears `isRefreshing` in either case.

### Functional core, imperative shell

CQS tells callers whether an operation changes state. The functional core also requires the same inputs to produce the same result. For example, `getFile(path)` is a query, but its result can change after a refresh. It belongs in the shell. Parsing the returned text belongs in the core.

Keep both parts in `:app`. Dependencies point from the shell to the core. Core functions accept immutable values and return decisions without calling repositories or Android APIs.

| Package | Responsibility |
| --- | --- |
| `org/` (core) | Parse indexes and checksum rows, validate captures, and format outgoing records. |
| `sync/` (core) | Plan downloads, detect conflicts, and decide whether an upload needs review. |
| `data/` (shell) | Read local and staged files, call the core, execute transfers, and persist results. |

#### Reusing a cached file

During an [incremental download](org-mobile.md#recommended-incremental-download-procedure-for-android), the repository reads the index, checksums, and metadata from the last successful snapshot. Once the planner has checked for duplicate paths and name collisions, it can apply this rule to each linked file.

```kotlin
fun canReuse(
    cached: CachedFile?,
    destination: DestinationId,
    path: String,
    checksum: String?,
): Boolean =
    cached != null &&
        cached.isComplete &&
        cached.destination == destination &&
        cached.path == path &&
        checksum != null &&
        cached.checksum == checksum
```

The planner returns a list of files to reuse and files to download. The repository downloads the required files separately, rereads the index and checksums, and verifies the result before publishing the files and listing together. If the index changed during the transfer, it keeps the previous snapshot.

#### Recovering an interrupted upload

On restart, the shell reads the saved upload state. The core decides how to interpret it.

```kotlin
fun recoverUploadState(state: UploadState): UploadState =
    when (state) {
        UploadState.Uploading -> UploadState.OutcomeUnknown
        UploadState.Unsent,
        UploadState.WrittenToStaging,
        UploadState.OutcomeUnknown -> state
    }
```

The shell persists the recovered state before scheduling uploads. It excludes records with unknown outcomes from automatic retries because the previous write may have succeeded. A JUnit test can check the transition directly. A repository test with a fake staging destination can verify that the next sync performs no second write for that record.

### High cohesion and loose coupling

Keep code that changes for the same reason together. For example, the rules for a valid capture title, body, and final newline all belong to the [outgoing record format](org-mobile.md#recommended-rules-for-building-outgoing-records). Keep them in `org/CaptureRecord.kt` behind a single `createCaptureRecord()` function. Private helpers can validate and format the input without requiring each caller to know the order of those steps. Upload retry decisions belong in `sync/` because they depend on transfer history.

### Package dependencies

Rows identify the caller and columns identify the dependency. These rules cover application classes in the root package and its subpackages. A dash means the same group, where the package cycle rule still applies. Create subpackages as responsibilities emerge.

| Caller | org | sync | data | ui | di | Root |
| --- | --- | --- | --- | --- | --- | --- |
| org | — | No | No | No | No | No |
| sync | Models | — | No | No | No | No |
| data | Yes | Yes | — | No | No | No |
| ui | Models | Models | Repository API | — | No | No |
| di | Yes | Yes | Yes | Wiring | — | No |
| Root | No | No | No | Yes | Yes | — |

- Keep format rules in `org/` and decisions about transfers in `sync/`. Neither calls Android APIs, reads files, uses the network, reads a clock or generates IDs. The shell supplies timestamps and IDs.
- In `data/`, repositories own operations and hide storage and network implementations. A ViewModel may display immutable Org or sync values and invoke a repository command. It leaves planning and conflict decisions to the repository and core.
- The UI can launch a folder picker and pass the selection to the data layer. Keep persisted permission management, ContentResolver file operations, DAOs and WebDAV clients behind repositories.
- Root entry points such as MainActivity connect screens to dependencies assembled in `di/`. Wiring may construct ViewModel factories. Keep screen logic in `ui/` and inject dependencies so screens never need to look up the container.

For example, changing how WebDAV handles conditional writes should affect the WebDAV implementation and its tests. The staging interface must still tell the caller when a write cannot proceed safely. This lets the repository defer an upload without interpreting HTTP headers, and the same repository can use a fake in tests.

When reviewing a proposed split, trace incoming dependencies (who calls the component) and outgoing dependencies (what it calls). If two repositories need the same saved snapshot, give both access to a narrow snapshot store. This avoids a cycle between repositories while keeping the operation that publishes the file list and contents together in one place.

### Connascence

Two components exhibit connascence when changing one requires changing the other to preserve correctness. During review, ask how hard the dependency is to change, how far it reaches across package boundaries, and how many callers must change together.

#### Static connascence

Make agreements visible in the code. For example, a TODO edit has two string values that the compiler cannot distinguish by position. Named arguments show the direction of the change, and a dedicated ID type can prevent passing a file path as the target.

```kotlin
val edit = TodoEdit(
    target = OrgId("task-01"),
    oldValue = "TODO",
    newValue = "DONE",
)
```

Keep the meaning of protocol markers such as `F()` in `org/`. Screens can request a flag without constructing Org text. For [checksums](org-mobile.md#5-checksums), let the download planner compare opaque values. Keep content verification in one place so callers never have to infer an algorithm from the digest length.

#### Dynamic connascence

Keep runtime agreements inside the component that can enforce them. Follow the [storage and retry rules](org-mobile.md#recommended-storage-and-retry-behavior) even when different screens or background jobs initiate a sync.

| Dependency | How to contain it |
| --- | --- |
| Execution order | Expose one command such as `uploadPending()`. It checks the destination, rereads and validates the staged file, prepares the append, and persists `Uploading` immediately before writing. A lost response leaves the outcome unknown and blocks automatic retries. |
| Timing | Serialize downloads and uploads per destination. Local serialization cannot protect against writes by Emacs or another device. Use conditional writes where supported and defer unsafe writes. |
| Identity | Route manual and background sync through the same coordinator for a destination. Separate locks created by each caller would allow concurrent writes. |
| Values | Stage and verify a complete snapshot before switching the active snapshot reference. Keep the previous version readable until the switch succeeds so a crash cannot expose a new listing with old file contents. |

## 3. Unidirectional data flow (UDF)

In [Compose's unidirectional data flow](https://developer.android.com/develop/ui/compose/architecture), a screen renders the state it receives and passes user actions up through callbacks. The following diagram shows what happens when the user taps **Refresh**.

```mermaid
sequenceDiagram
    participant UI as File list screen
    participant VM as FilesViewModel
    participant R as OrgRepository
    UI->>VM: Request a refresh
    VM-->>UI: Show the previous list and a refresh indicator
    VM->>R: Refresh the snapshot
    alt Download succeeds
        R-->>VM: Emit the newly saved file list
        VM-->>UI: Show the new list
    else Download fails
        R-->>VM: Report the refresh failure
        VM-->>UI: Show the previous list and the error
    end
```

Pass the UI state and callbacks such as `onRefresh` and `onFileClick` to `FilesScreen`, the composable that renders the list. Recomposition should never trigger a sync. This design also lets you use Compose Preview to see how a refresh error appears alongside a saved file list.

## 4. ViewModel and StateFlow

Use a [ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel) for each screen. On the file list screen, `FilesViewModel` combines repository data with the refresh status and exposes the result as a read-only `StateFlow<FilesUiState>`.

| Example UI state field | Purpose |
| --- | --- |
| `snapshot` | Distinguish the absence of a snapshot from a successful download containing zero files. Include the time of the last successful download. |
| `isRefreshing` | Indicate that a refresh is in progress while keeping the list visible. |
| `refreshError` | Show the reason for the failure and a retry action alongside the previous list. |
| `pendingCount`, `unknownCount` | Show separate counts for pending uploads and changes whose outcomes need review. |

At the screen's entry point, use [collectAsStateWithLifecycle()](https://developer.android.com/develop/ui/compose/state) to collect state according to the screen's lifecycle. The ViewModel retains state across screen rotations. If the app process ends, restore drafts and upload history from local storage on the next launch.

### State restoration

Follow [Compose state saving guidance](https://developer.android.com/develop/ui/compose/state-saving). Keep small UI details such as scroll position in `rememberSaveable`. Use `SavedStateHandle` for a selected file identifier or search query needed to reconstruct a screen after system recreation. Resolve the identifier against the current destination and snapshot. If it disappeared, return to the list. Load file bodies, saved drafts and upload history from persistent storage even on a fresh launch.

## 5. Dependency injection (DI)

Start with [manual dependency injection](https://developer.android.com/training/dependency-injection/manual). Within the single `:app` module, put the data layer in `data/`, screens in `ui/`, and dependency wiring in `di/`. Keep Org parsing and record generation in `org/` and write them in pure Kotlin without Android API dependencies.

- Use an `AppContainer` to hold shared storage components and repositories. For example, pass the local store and a `StagingDataSource` to the `OrgRepository` constructor, then pass that repository to `FilesViewModel` when creating it.
- Supply `SafStagingDataSource` for a shared folder or `WebDavStagingDataSource` for WebDAV. Users can interact with the screen in the same way across sync destinations.
- In tests, inject [fakes](https://developer.android.com/training/testing/fundamentals/test-doubles). For example, a fake can simulate a successful append followed by a lost response without requiring a live server.

## Architecture fitness functions

[PackageDependencyTest](../../app/src/test/java/com/nagayasuu/orgmobile/architecture/PackageDependencyTest.kt) uses ArchUnit to enforce one rule. No production package may depend on itself through one or more other packages.

The test imports the debug app classes from the same build artifact as `MainActivity`, keeping JVM test classes and fixtures out of the graph. It checks that the import contains `MainActivity` so an empty import fails. Each full package name forms one node, including the root `com.nagayasuu.orgmobile`. A bytecode dependency between packages creates a directed edge.

For example, the root package uses `ui.theme`. If the theme also references `MainActivity`, the test reports a cycle. Pass the theme the values it needs to remove the dependency on the activity. Longer paths such as `data → sync → org → data` also fail.

Run `./gradlew :app:testDebugUnitTest` locally or inspect the same task in pull request CI. The failure lists the cycle and the class dependencies behind it. References within one package and one-way violations of the [package boundaries](#package-dependencies) remain review concerns today.

### Planned checks

Add each check alongside the first production code it covers. Verify the import includes a representative class from the target package, demonstrate failure with a temporary violation, then remove the violation and rerun the test. Keep test fixtures out of the production graph.

| When introduced | Candidate ArchUnit check |
| --- | --- |
| Parser and planner | Enforce core package directions and reject direct Android, storage, networking, clock and UUID generation calls. |
| Repository and data sources | Reject dependencies from data to UI and from core to data. |
| ViewModel and screens | Reject direct dependencies on DAO and transport implementations. Check public getters for exposed mutable state flows. |

Bytecode checks cannot establish purity or detect all indirect writes. Review the meaning of commands and queries, and [test observable effects](android-testing.md#coroutines-and-flows).

## Arrange-Act-Assert (AAA)

Arrange the conditions that matter, exercise the behavior, then assert the observable result. Use a blank line between phases when it helps readers spot the action.

For a pure function, check the returned value. In this example, the destination, path, and checksum all match. Only the incomplete download prevents reuse.

```kotlin
@Test
fun incompleteFile_requiresDownload() {
    val cached = CachedFile(
        destination = DestinationId("work"),
        path = "tasks.org",
        checksum = "abc",
        isComplete = false,
    )

    val reusable = canReuse(cached, cached.destination, cached.path, cached.checksum)

    assertFalse(reusable)
}
```

For a repository command, check what happened to the stored data. This example uses a proposed test fixture that starts with a saved snapshot and stages two changed files. The first download succeeds, so the test can catch a partial update when the second fails.

```kotlin
@Test
fun secondDownloadFails_preservesSavedFiles() = runTest {
    val fixture = refreshFixture(changedFiles = listOf("tasks.org", "notes.org"))
    fixture.staging.failOnDownload(number = 2)
    val before = fixture.local.readFilesByPath()

    val failure = try {
        fixture.repository.refresh()
        null
    } catch (error: IOException) {
        error
    }

    assertNotNull(failure)
    assertEquals(before, fixture.local.readFilesByPath())
}
```

Here, `readFilesByPath()` returns an independent copy of the saved paths and their text contents. Comparing both catches changes to either the listing or an individual file.

For Compose tests, arrange the screen state and callbacks, perform a user action, then check the visible result or callback. For example, tap **Refresh** and verify that the screen requests exactly one refresh.

## JVM coverage

Run `./gradlew :app:createDebugUnitTestCoverageReport` and open `app/build/reports/coverage/test/debug/index.html`. Pull request CI reads the totals from `report.xml` in the same directory and displays line and branch coverage in the GitHub Actions job summary. Download the `android-reports` artifact within seven days for the HTML and XML reports.

These figures cover debug JVM tests only. Instrumented tests run separately. A missing counter or a metric with no measurable items appears as `N/A`. A result of 0% means the report includes measurable items and the tests exercised none of them. CI checks that the reports are generated and applies no minimum percentage.

Use the HTML report to find untested decisions in changed code. For example, if the successful download path runs but the failure branch remains uncovered, simulate a failure on the second file and assert that both the previous listing and file contents survive. Even a covered branch needs an assertion that detects an incorrect result.

## What to test first

Start with [offline browsing and refresh failures](android-testing.md#reading), then cover captures and edits in the [protocol test sequence](org-mobile.md#recommended-test-sequence).
