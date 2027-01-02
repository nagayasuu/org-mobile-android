# Proposed Android architecture for Org Mobile

**Emacs owns the original Org files. Android renders screens from local data.** Users can browse the last successful download and save new notes (captures) offline.

This design applies [Android's architecture recommendations](https://developer.android.com/topic/architecture/recommendations) to the [client requirements](../product-specs/android-client.md). Class and package names are provisional. Follow the [package dependencies](#package-dependencies) and check which [rules are automated](#architecture-fitness-functions).

| Priority | Approach | Purpose in Org Mobile |
| --- | --- | --- |
| Highest | Offline-first | Show the last successful download and protect local changes. |
| Highest | Repository pattern | Keep file access and sync logic out of the UI. |
| High | Unidirectional data flow (UDF) | Give user actions a consistent path to update the UI. |
| High | ViewModel and StateFlow | Manage the file list, refresh status, and pending upload count for each screen. |
| High | Dependency injection (DI) | Switch sync destinations and reproduce connection failures and lost responses in tests. |

## 1. Offline-first

Use [local storage](https://developer.android.com/topic/architecture/data-layer/offline-first) as the UI's sole data source. The data layer accesses the sync destination.

| Data stored on the device | Suggested storage | When to update |
| --- | --- | --- |
| Files from the last successful download (the snapshot) | App-specific storage for files, Room for the file list and verification metadata | Once all required files are available and all applicable checks pass. Record which files could not be verified. |
| Drafts, pending changes, and upload history | Room | When the user saves input or an upload changes state. |
| Selected sync destination and index path | DataStore | When settings change. |

### Single source of truth

Display each destination's file list and contents from one committed snapshot. Store drafts and pending changes separately. Overlay them for display so a refresh cannot erase local work.

Derive upload counts from persisted records. The ViewModel owns transient screen state such as refresh progress.

### Destination key

Identify a destination by `(staging root, account, index path)`. All three components must match. Keep drafts and pending changes bound to their original destination when the user switches.

### Refreshing the file list

1. Show the previous snapshot immediately. On first use, indicate that no snapshot is available.
2. Follow the [incremental download procedure](#incremental-download).
3. On failure, keep the previous list visible and show the error.

### Saving a capture

Save the capture locally as **Unsent** and update the pending count. Follow the [upload states](#upload-states) for captures, flags, and edits.

## 2. Repository pattern

Use [repositories](https://developer.android.com/topic/architecture/data-layer) as the UI's entry points to application data. Start with `OrgRepository` for browsing. Split responsibilities as you add captures and uploads.

| Proposed component | Responsibilities |
| --- | --- |
| `OrgRepository` | Manage snapshots and provide the saved file list and file contents. |
| `CaptureRepository` | Store drafts and pending records. Expose the pending upload count and each record's upload state. |
| `SyncRepository` | Serialize downloads and uploads for each destination. Coordinate checks before uploads and record the results. |
| `StagingDataSource` | Read and write files in the staging area. Handle differences between shared folders accessed through the Storage Access Framework (SAF) and WebDAV. |

Expose changing data such as the file list through `Flow`. Use `suspend` functions for one-time operations such as refreshing or saving. ViewModels call repositories. The data layer handles file and database access.

### Coroutine ownership and main safety

Follow [Android's coroutine guidance](https://developer.android.com/kotlin/coroutines/coroutines-best-practices). Make repository calls safe on the main thread and propagate cancellation. A `suspend` function alone does not switch threads. Run blocking I/O on an injected I/O dispatcher. The [shell](#functional-core-imperative-shell) moves expensive parsing off the main thread.

| Operation | Owner and lifetime |
| --- | --- |
| Observe screen state | Collect while the screen is active. Reopening it only resumes observation. |
| Search or cancellable manual refresh | The ViewModel starts work in `viewModelScope`. Clearing it cancels the work. Keep unpublished files separate from the committed snapshot. |
| Save a capture that must survive navigation | The repository completes the local write in an injected scope that outlives the screen. Report success only after commit. An in-memory scope cannot survive process death. |
| Sync that must resume after process death | Persist pending work first. If needed, use [WorkManager unique work](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work) to resume it. Share the same coordinator and retry rules with manual sync. |

### Command-query separation (CQS)

| Operation | Return value | Effect on observable state | UI contract |
| --- | --- | --- | --- |
| Query | Data or a read-only stream | No change. Getters and `Flow` collection must never write or request sync. | Expose screen state through read-only `StateFlow`. |
| Command | `Unit` | Changes state. Keep any check and update that must be atomic in the same command. | Handle user actions with `Unit`-returning functions. |

The file list opens offline even when stale. `observeSnapshot()` reads local data. An explicit `refresh()` command starts a download.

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

Both queries and commands can suspend. The `getFile()` query may wait for a local read. It returns `null` for a missing file without starting a download.

`FilesViewModel` exposes read-only state and a refresh command to Compose.

```kotlin
val uiState: StateFlow<FilesUiState>
fun refresh()
```

### Functional core, imperative shell

CQS distinguishes reads from changes. A pure function also returns the same result for the same inputs. For example, `getFile(path)` can return different data after a refresh. Read the file in the shell and parse the text in the core.

Keep both parts in `:app`. Dependencies point from shell to core. Core functions take immutable values and return decisions without calling repositories or Android APIs. The shell handles storage, networking, clock reads, and UUID generation. Pass timestamps and IDs to the core as values.

Test core decisions with JUnit 4. Use fakes to test I/O and failure handling in the shell.

| Package | Responsibility |
| --- | --- |
| `org/` (core) | Parse indexes and checksum rows, validate captures, and format outgoing records. |
| `sync/` (core) | Plan downloads, detect conflicts, and decide whether an upload needs review. |
| `data/` (shell) | Read local and staged files, call the core, execute transfers, and persist results. |

#### Reusing a cached file

The [download planner](#incremental-download) uses the staged index and checksums plus local snapshot metadata. Pass `null` for `checksum` when a fresh download is required.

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

### High cohesion and loose coupling

Group code that changes for the same reason. Keep public APIs small and implementation details private. Avoid catch-all utilities and cycles between packages or repositories.

Before splitting a component, trace its callers and dependencies. Keep the split only if it clarifies responsibilities without making callers coordinate internal steps.

- **Capture formatting** — Keep [title, body, and newline rules](#recommended-rules-for-building-outgoing-records) in `org/CaptureRecord.kt`. Expose `createCaptureRecord()` and use private helpers for validation and encoding. Retry decisions depend on transfer history and belong in `sync/`.
- **Staging** — Use a narrow interface when implementations vary or tests need a fake. The WebDAV implementation handles conditional headers and reports unsafe writes. The repository can defer an upload without interpreting headers.
- **Shared snapshots** — Give repositories access to a common snapshot store through a narrow API. Keep publication of the listing and contents in one operation. This avoids a dependency cycle between repositories.

### Connascence

Two components exhibit connascence when changing one requires changing the other to preserve correctness. Review the difficulty of the change, the package boundaries it crosses, and the number of affected callers.

#### Static connascence

Use names and types to distinguish values across boundaries. Named arguments clarify the direction of a TODO edit. A dedicated ID type prevents passing a path as the target. Use enums for fixed sets of choices.

```kotlin
val edit = TodoEdit(
    target = OrgId("task-01"),
    oldValue = "TODO",
    newValue = "DONE",
)
```

Define protocol formats and shared algorithms once. For example, keep `F()` in `org/` so screens can request a flag without building Org text. Let the planner compare [checksums](../references/org/org-mobile.md#5-checksums) as opaque strings. Centralize content verification to prevent callers from guessing an algorithm by digest length.

#### Dynamic connascence

Enforce runtime dependencies in the component that controls the operation.

| Dependency | How to contain it |
| --- | --- |
| Execution order | Expose one command such as `uploadPending()`. It checks the destination, [prepares the append](#recommended-rules-for-building-outgoing-records), and persists **Uploading** immediately before writing. |
| Timing | Serialize transfers per destination. Use conditional writes where supported and defer unsafe writes. Local locks cannot coordinate with Emacs or other devices. |
| Identity | Share one coordinator per destination across manual and background sync. Separate locks would allow concurrent writes. |
| Values | Publish related state atomically or define recovery after interruption. Keep the previous snapshot readable until the new listing and files are ready to switch together. |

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

Pass state and callbacks such as `onRefresh` and `onFileClick` to `FilesScreen`. Recomposition must never trigger sync. Compose Preview can show a refresh error alongside a saved list.

## 4. ViewModel and StateFlow

Use a [ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel) per screen. `FilesViewModel` combines repository data and refresh status in a read-only `StateFlow<FilesUiState>`.

On refresh, set `isRefreshing` and call the repository. On success, the snapshot flow supplies the new list. On an I/O exception, set `refreshError` and keep the previous list. Clear `isRefreshing` in either case.

| Example UI state field | Purpose |
| --- | --- |
| `snapshot` | Distinguish the absence of a snapshot from a successful download containing zero files. Include the time of the last successful download. |
| `isRefreshing` | Indicate that a refresh is in progress while keeping the list visible. |
| `refreshError` | Show the reason for the failure and a retry action alongside the previous list. |
| `pendingCount`, `unknownCount` | Show separate counts for pending uploads and changes whose outcomes need review. |

Collect state with [collectAsStateWithLifecycle()](https://developer.android.com/develop/ui/compose/state) at the screen's entry point.

### State restoration

The ViewModel retains state across rotations. Follow [Compose state saving guidance](https://developer.android.com/develop/ui/compose/state-saving) for system recreation.

- Use `rememberSaveable` for small UI details such as scroll position.
- Use `SavedStateHandle` for a selected file identifier or search query. Resolve the identifier against the current destination and snapshot. Return to the list if the file is missing.
- Load file bodies, saved drafts, and upload history from persistent storage, even on a fresh launch.

## 5. Dependency injection (DI)

Start with [manual injection](https://developer.android.com/training/dependency-injection/manual). Use `AppContainer` to hold shared storage and repositories.

- Construct an `OrgRepository` implementation with the local store and a `StagingDataSource`. Pass the repository to `FilesViewModel`.
- Supply `SafStagingDataSource` for a shared folder or `WebDavStagingDataSource` for WebDAV. Keep screen interactions the same for both.
- Inject [fakes](https://developer.android.com/training/testing/fundamentals/test-doubles) in tests to simulate failures such as a lost response after a successful append.

## Package dependencies

Each row lists the caller's allowed direct dependencies. **Root** means `com.nagayasuu.orgmobile` itself. Other groups include their subpackages. Create subpackages as responsibilities emerge. A dash denotes the same group. The [cycle rule](#architecture-fitness-functions) still applies between distinct packages in that group.

| Caller | org | sync | data | ui | di | Root |
| --- | --- | --- | --- | --- | --- | --- |
| org | — | No | No | No | No | No |
| sync | Models | — | No | No | No | No |
| data | Yes | Yes | — | No | No | No |
| ui | Models | Models | Repository API | — | No | No |
| di | Yes | Yes | Yes | Wiring | — | No |
| Root | No | No | No | Yes | Yes | — |

- **Models** — Depend only on immutable models. Keep format rules in `org/` and transfer decisions in `sync/`. Both packages follow the [functional core rules](#functional-core-imperative-shell).
- **Repository API** — Access `data/` from `ui/` only through public repository APIs. ViewModels can display immutable values and call queries and commands. Leave planning and conflict decisions to repositories and the core.
- **Folder access** — The UI can launch the picker and pass the selection to the data layer. Keep persisted permissions, `ContentResolver` file operations, DAOs, and WebDAV clients behind repositories.
- **Wiring** — Assemble UI dependencies such as ViewModel factories in `di/`. Root entry points such as `MainActivity` connect screens to those dependencies. Keep screen logic in `ui/` and inject dependencies so screens never look up the container.

## Architecture fitness functions

[PackageDependencyTest](../../app/src/test/java/com/nagayasuu/orgmobile/architecture/PackageDependencyTest.kt) uses ArchUnit to enforce one rule. No production package may depend on itself through one or more other packages.

The test imports the debug artifact containing `MainActivity` and excludes JVM tests and fixtures. It checks for `MainActivity` so an empty import fails. Each full package name, including the root, forms one node. Bytecode dependencies between packages form directed edges.

Generated Android resource IDs (`R` and its nested classes) form a separate slice. All packages can reference these IDs without depending on the root activity.

The root uses `ui.theme`. A reference from the theme to `MainActivity` would close a cycle. Pass the theme the values it needs instead. Longer cycles such as `data → sync → org → data` also fail.

Resolve cycles by moving shared responsibilities or extracting a contract.

Run `./gradlew :app:testDebugUnitTest` locally or inspect the same task in PR CI. Failures list the cycle and class dependencies. Review references within a package and one-way [boundary violations](#package-dependencies) manually.

### Planned checks

Add each check with the first production code it covers.

1. Verify that the import includes a representative production class and excludes fixtures.
2. Introduce a temporary violation and confirm the check fails.
3. Remove the violation and rerun the test.

| When introduced | Candidate ArchUnit check |
| --- | --- |
| Parser and planner | Enforce core package directions and reject direct Android, storage, networking, clock and UUID generation calls. |
| Repository and data sources | Reject dependencies from data to UI and from core to data. |
| ViewModel and screens | Reject direct dependencies on DAO and transport implementations. Check public getters for exposed mutable state flows. |

Bytecode checks cannot establish purity or detect all indirect writes. Review the meaning of commands and queries, and [test observable effects](testing.md#coroutines-and-flows).

## Sync and storage

### Incremental download

1. **Read the index first.** Enumerate its links. A valid index can have zero links. Keep the previous snapshot if the index file is unreadable, empty, or unrecognized. Ignore paths listed only in `checksums.dat`.
2. **Parse the checksum list.** Use the [checksum row format](../references/org/org-mobile.md#checksum-row-format). Compare checksum values as opaque strings for change detection.
3. **Plan the download.** Pause the entire update on a [name collision](../references/org/org-mobile.md#name-collisions) or if a path repeats within the index or within the checksum list. Otherwise, apply the first matching row to each linked file.

   | Condition | Action |
   | --- | --- |
   | The checksum file is missing, or any malformed row has no identifiable path | Fetch this file regardless of its cached checksum. |
   | The row for this path is missing or malformed | Fetch this file again. |
   | The file passes the [cache reuse check](#reusing-a-cached-file) | Reuse the cached file. |
   | Otherwise | Fetch this file. |

   If the checksum list exists but lacks the agenda row, mark the agenda's freshness as uncertain even after refetching. The [previous agenda may still be present](../references/org/org-mobile.md#what-happens-during-org-mobile-push).

4. **Verify the download.** Download changed files to a separate location. Reread the index and checksum list. If either changed, a required file is missing, or a checksum computed using a known algorithm does not match, keep the previous snapshot and retry. Mark content as unverified when the checksum or algorithm is unknown. External sync can mix files from different pushes even if both reads agree.
5. **Publish the snapshot.** Replace the listing, files, and verification status together after all required checks pass. If the new index omits a file, remove it from the listing and hold any pending operations on that file for review.

### Recommended rules for building outgoing records

#### Preconditions

1. Verify the [destination key](#destination-key) and reread the index. Stop if the destination changed, names collide, a read failed, or the format is unsupported.
2. For flags and edits, [refresh the source copies](#incremental-download) and repeat the [target checks](../product-specs/android-client.md#flag-and-edit-targets). Hold the change for review if the target is no longer eligible or the source field changed since editing began.
3. Reread `mobileorg.org`. Accept empty files, whitespace-only files, and recognized UTF-8 records. For a confirmed missing file on WebDAV, follow the [creation rules](#webdav-over-https).
4. Defer uploads on read or decoding errors, unknown records, or incomplete edits. A failed read never counts as an empty file.

#### Validation and encoding

Respect the [first-release limits](../product-specs/android-client.md#deferred-edits) and [record grammar](../references/org/org-mobile.md#records-in-mobileorgorg). Validate each complete record on the device. Emacs can process a partial edit during an append.

Emit one edit per field. Each edit requires old and new values and the end heading. A blank line can represent an [absent value](../references/org/org-mobile.md#edit-records).

| Input | Rule |
| --- | --- |
| Single-line field | Reject CR and LF. |
| Capture title | Require a nonempty title. If it starts with `F(` or `f(` after trimming leading whitespace, return the capture to drafts. |
| Capture body or flag note | Hold the record if any line starts with one or more stars followed by whitespace. |
| Flag or edit ID | Require the entire ID to match `[A-Za-z0-9._-]+` and preserve its case. This first-release restriction is narrower than Org's ID syntax. |
| Link description | Use `Item` if the target's display title contains a line break or either square bracket. |
| Ordinary tag edit | Preserve any existing `FLAGGED` tag. |
| Outgoing records | Normalize new body text to LF. End every record with LF and encode as UTF-8 without a BOM. |

#### Append postcondition

Let `existing` be the original bytes and `records` the encoded records in upload order. Here `+` concatenates bytes and `LF` is `0x0A`. A successful append must produce these bytes.

```text
separator = empty if existing is empty or ends in LF, otherwise LF
result    = existing + separator + records
```

### Recommended storage and retry behavior

Serialize uploads and downloads per [destination](#destination-key). Keep local changes separate from the snapshot. Retain drafts through failed downloads and process restarts.

| Record | Data to persist |
| --- | --- |
| Every change | Destination, unique local ID, and upload state |
| Flag or edit | Also the target entry |
| Edit | Also the old and new field values |

Take the old value from the staged source copy at the start of editing. When correcting one unsent edit, replace only the proposed value. If a later download changes the field, show the new source value alongside the original.

Preserve [separate edits in order](../references/org/org-mobile.md#edit-records), including repeated task completions. For successive edits to one field, use each predictable result as the next old value. If the result is uncertain, hold later edits until the next download.

#### Upload states

Persist each transition for captures, flags, and edits. Apply the [release compatibility contract](../product-specs/android-client.md#release-compatibility-contract) when migrating saved states.

| Current state | Event | Next state | Required action |
| --- | --- | --- | --- |
| Unsent | Preparation fails or is cancelled | Unsent | Retain the record. |
| Unsent | Preparation succeeds and the write is about to start | Uploading | Persist **Uploading** before issuing the write. |
| Uploading | The write is known not to have occurred, including HTTP 412 | Unsent | Apply the [retry rules](#retry-decisions) before trying again. |
| Uploading | The destination confirms the write | Written to staging | Record delivery to staging. Emacs import remains unconfirmed. |
| Uploading | Lost response, interrupted write with no known result, or restart in this state | Outcome unknown | Stop automatic retries and investigate. |
| Outcome unknown | Evidence remains inconclusive | Outcome unknown | Retain the history for review. Never resend automatically. |

#### Recovering an interrupted upload

On restart, the shell reads the saved state. The core maps it to the recovered state.

```kotlin
fun recoverUploadState(state: UploadState): UploadState =
    when (state) {
        UploadState.Uploading -> UploadState.OutcomeUnknown
        UploadState.Unsent,
        UploadState.WrittenToStaging,
        UploadState.OutcomeUnknown -> state
    }
```

Persist the recovered state before scheduling uploads. Test the transition with JUnit. Use a fake destination to verify that the next sync never automatically resends a record with an unknown outcome.

#### Retry decisions

Check for unresolved earlier writes first. An empty `mobileorg.org` cannot prove success. Emacs can clear the file even when an edit conflicts.

| Observation | Action |
| --- | --- |
| **Outcome unknown** | Compare the saved pre-write bytes, the intended result, and a fresh copy of `mobileorg.org`. Emacs may already have imported the records. If still unclear, ask the user to review it and follow the [upload state table](#upload-states). |
| Transient read failure or connection loss before writing | Keep the snapshot and unsent changes. Retry with bounded backoff. Recheck the destination before writing. |
| Authentication failure, expired folder access, or unsupported format | Preserve local data. Resume only after resolving the issue. |
| Conditional WebDAV write rejected with HTTP 412 | Keep changes **Unsent**. Discard only the stale payload. Reread and revalidate the latest file before rebuilding the payload. |
| Cancellation | Propagate cancellation and stop scheduling retries. Preserve the record according to the [upload states](#upload-states). |

In [Emacs retry tests](../references/org/org-mobile.md#conflicts-and-retries), resending a capture created duplicates. Sending a completion twice advanced a repeating task's schedule twice.

### Recommended storage options

#### Synced folder

Use `ACTION_OPEN_DOCUMENT_TREE` from the [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files). Retain the grant with `takePersistableUriPermission`. Ask the user to reselect the folder if access expires. A separate service must transfer files between device and desktop.

[ContentResolver write modes](https://developer.android.com/reference/android/content/ContentResolver#openOutputStream(android.net.Uri,%20java.lang.String)) vary by provider. Use read-only mode without write permission. Do the same if you cannot verify how the provider appends or replaces files. Distinguish read-only access from a failed read.

#### WebDAV over HTTPS

Issue a GET for each path. Use [conditional requests](https://www.rfc-editor.org/rfc/rfc9110.html#section-13.1) for both creation and replacement.

| Latest result | Action |
| --- | --- |
| Existing `mobileorg.org` with a strong ETag and conditional updates | PUT with `If-Match` using the ETag from the latest contents. |
| Confirmed absence of `mobileorg.org` | Create with `If-None-Match: *` only if the server supports conditional writes. |
| Weak or missing ETag on an existing file, or no conditional updates | Defer the write. |
| Authentication failure, permission error, or interrupted download | Treat the read as failed. Follow the [retry rules](#retry-decisions). |

#### Concurrent writers

In the [concurrent write simulation](../references/org/org-mobile-verification.md#simulating-concurrent-writes), replacing a file from a stale copy lost or duplicated captures. Even a conditional PUT can race with Emacs reading and clearing the file.

For initial deployments, run device uploads, Emacs pushes, and Emacs pulls one at a time. Allow external sync to finish between operations.
