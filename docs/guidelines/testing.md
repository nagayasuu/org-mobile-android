# Android testing strategy

Derive expected behavior from the [acceptance criteria](../product-specs/android-client.md#acceptance-criteria-by-feature). The [test sequence](#recommended-test-sequence) and [scenarios](#compatibility-and-recovery-scenarios) describe planned tests. See [JVM coverage](#jvm-coverage) for measurement instructions.

## Test-driven development

For each new feature or bug fix, follow this cycle.

1. **Red** — Write a test first. Verify it fails for the expected reason.
2. **Green** — Write just enough code to pass.
3. **Refactor** — Improve the code while keeping tests green. Follow the [refactoring checks](development-workflow.md#implement-and-verify).

When refactoring existing code, first add tests for any uncovered behavior you need to preserve. Verify that they pass before and after the refactoring.

Do not skip tests or weaken assertions to make a build pass. When a requirement changes, update the expected behavior in the test and explain the change.

## Where to test

- **JVM** — Use JUnit 4 in `app/src/test/java/`. Run `./gradlew :app:testDebugUnitTest`.
- **Device or emulator** — Use AndroidJUnit4 in `app/src/androidTest/java/`. Add Compose UI testing or Espresso as needed. Run `./gradlew :app:connectedDebugAndroidTest`.

On a development machine with a compatible GPU, select **Hardware** for the AVD's graphics acceleration in Device Manager, or start it with `emulator -avd <name> -gpu host`. Check the emulator startup log for the host graphics adapter. Use `-gpu software` if hardware rendering causes display or startup problems.

Mirror production packages. End test class names with `Test`. Describe behavior in method names such as `addition_isCorrect`.

| Subject | Test environment | What to assert |
| --- | --- | --- |
| Org parser and formatter | JUnit 4 on the JVM | Parsed values and exact output bytes for representative Org input, including invalid and boundary cases. |
| Sync planner, conflict detector and retry policy | JUnit 4 on the JVM | Given immutable metadata, fixed times and IDs, check the selected action and reason. |
| Repository | JVM with fake storage and staging | Committed contents, pending operations and actual writes after success, failure or cancellation. |
| ViewModel | JVM with a fake repository | Screen state after each action, including the previous list and a useful error after failure. |
| Persistence and folder access | AndroidJUnit4 with real storage and a test document provider | Reopen stored data and exercise Android permission handling. |
| Compose | AndroidJUnit4 and Compose UI tests | Visible content, enabled actions and callbacks in response to user input. |

Use real core functions and representative files. Prefer [controllable fakes](https://developer.android.com/training/testing/fundamentals/test-doubles) for I/O failures. A fake can save the bytes and then drop the response. Use a mock when the interaction itself matters and is hard to observe otherwise.

Verify write capabilities with the actual provider before enabling writes. Report manual device, provider, and Emacs checks separately. JVM and emulator tests alone cannot establish compatibility with every provider.

## Arrange-Act-Assert (AAA)

1. **Arrange** inputs, initial state, and test doubles. Extract repetitive setup while keeping decisive inputs visible.
2. **Act** on one behavior. Keep this step short.
3. **Assert** the return value or observable effects.

Separate phases with one blank line. Omit separators when a short test is already clear. Avoid extra blank lines within phases and redundant phase labels.

For a pure function, check the return value. Here only the incomplete download prevents reuse. The destination, path, and checksum match.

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

For a repository command, inspect stored data. This proposed fixture starts with a saved snapshot and two changed files. The first download succeeds. Failure on the second must leave the snapshot intact.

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

`readFilesByPath()` returns an independent copy of the paths and text. Comparing both detects changes to the listing or any file.

For Compose, set up screen state and callbacks, perform a user action, then check the visible result or callback. For example, tap **Refresh** once and verify one request.

## Coroutines and flows

Use [`runTest` and virtual time](https://developer.android.com/kotlin/coroutines/test) for coroutine unit tests. Share one `TestCoroutineScheduler` across injected dispatchers. For local `viewModelScope` tests, replace Main before creating the ViewModel and reset it in teardown.

| Behavior | How to verify |
| --- | --- |
| Queued work | Use `runCurrent()` for work due now and `advanceUntilIdle()` for finite work. Avoid real sleeps. |
| Retry delay | Assert no attempt before the deadline. Advance to it with `advanceTimeBy`, call `runCurrent()`, and check the attempt count. |
| [StateFlow](https://developer.android.com/kotlin/flow/test) | Read `value` after the action settles. Rapid updates may skip intermediate values. For `stateIn` with `WhileSubscribed` or lazy sharing, let a `backgroundScope` collector subscribe before the action. |
| Refresh progress | Pause a fake download. Check that the saved list stays visible. Release the fake with an error. Verify the list and error are visible and `isRefreshing` is false. |
| Observation | Collect, cancel, and collect again. Verify no writes or sync requests. Tap **Refresh** once and check for one request even after recomposition. |

## Recommended test sequence

| Stage | Checks |
| --- | --- |
| 1. Reading | Parse the index, multiple TODO sequences, paths containing spaces and Japanese characters, and mixed checksum formats. Navigate from an agenda entry with a unique ID to its staged source copy. Open the previous snapshot offline. |
| 2. Capture | Retain drafts through restarts. Preserve existing staged records. Verify each capture appears exactly once in the inbox after pull. Avoid duplicate uploads after connection loss. |
| 3. Flags and edits | Round-trip an ID-based flag and TODO edit. Test stale old values, missing IDs, duplicate IDs, and the same item in multiple views. Then check tags, priorities, and heading edits. |
| 4. Broader compatibility | Test multiple Org versions, outline paths, body and date edits, encryption, and conflicts between devices separately. |

The [Emacs verification results](../references/org/org-mobile-verification.md) cover local file exchange with Emacs. Verify the Android client, sync providers, and WebDAV servers separately.

## Compatibility and recovery scenarios

Use the [Emacs round trip](../references/org/org-mobile-verification.md#round-trip) to verify import. Expect exactly one inbox entry per capture. A successful staging write alone cannot establish import.

### Reading

Follow the [incremental download procedure](architecture.md#incremental-download). Exercise these cases before adding uploads.

| Scenario | Expected result |
| --- | --- |
| First launch, then a successful download with no files | The UI distinguishes no saved snapshot from a valid empty list. |
| Configured index path, Japanese characters, spaces and equal filenames in different folders | Each relative path resolves to the correct content. Paths outside the staging root are rejected. |
| Matching cached file, missing checksums, or mixed digest lengths | Reuse a complete cached file only if the destination, relative path, and checksum string all match. Refetch files with missing checksums. Indicate when content cannot be verified. |
| Download, verification, or local publication fails | Preserve the previous snapshot. |
| Index or checksum list changes during transfer | Preserve the previous snapshot and retry the download. |
| Reopen offline with or without agendas | Saved files remain readable. Preserve view order and hierarchy. Repeated views of one source ID do not count as duplicate source IDs. |

To verify snapshot preservation, reopen the store. Compare the listing and file bytes with an independent copy of the previous snapshot. Both must be unchanged.

### Capture and sync

Check [outgoing records](architecture.md#recommended-rules-for-building-outgoing-records) and [retry behavior](architecture.md#retry-decisions) separately. Assert both the local record state and the bytes written to staging.

| Scenario | Expected result |
| --- | --- |
| Empty, LF-only, or populated file | Compare the complete result with the [expected bytes](#append-examples). |
| Invalid title, embedded heading, unreadable file, unknown record or unsupported encryption | Preserve user input and issue no write. A failed read never counts as an empty file. |
| Change the account, staging root, or index path with pending changes | Keep drafts and changes bound to the original destination. No pending record crosses destinations. |
| Foreground and background sync overlap | Pause the first transfer. Verify that the second cannot start a competing transfer for the same destination. |
| Cancel before the write starts | Propagate cancellation. The record remains **Unsent**. |
| Cancel during a write whose result is unknown | Propagate cancellation. The state becomes **Outcome unknown**. |
| A fake commits an append but drops the response, or the app restarts in **Uploading** | Treat the outcome as unknown. Verify no automatic second append, even if `mobileorg.org` is empty. |
| A conditional WebDAV write returns HTTP 412 | Keep the changes **Unsent**. Discard the stale payload. Reread and revalidate the file before rebuilding it. |
| An existing WebDAV file lacks a strong validator | Retain pending changes. Never send an unconditional replacement. |

#### Append examples

Append one capture, `"* New\n"`, in each independent test. Compare the exact UTF-8 bytes. Quotes delimit strings and `\n` represents one LF byte.

| Existing bytes | Expected bytes after append |
| --- | --- |
| `""` | `"* New\n"` |
| `"\n"` | `"\n* New\n"` |
| `"* Old"` | `"* Old\n* New\n"` |
| `"* Old\n"` | `"* Old\n* New\n"` |

### Flags and edits

| Scenario | Expected result |
| --- | --- |
| Each row of the [target decision table](../product-specs/android-client.md#flag-and-edit-targets) | Verify the explanation for each read-only target. For eligible targets, check the generated link. For edits, also check the old value. |
| Multiple TODO sequences or exclusive tag groups | Validate choices against the target file. Preserve any existing `FLAGGED` tag during ordinary tag edits. |
| Target disappears or its field changes before upload | Retain the edit for review. |
| Correct one unsent edit from `A → B` to `A → C` | Emit one edit with old value `A` and new value `C`. |
| Submit two separate edits with predictable results, `A → B` then `B → C` | Emit both edits in order. The second old value is `B`. |
| Complete a repeating task more than once | Preserve the order of completions. |

### Restoration and folder access

| Boundary | Verification |
| --- | --- |
| Recomposition and configuration change | Recompose and recreate the activity. Verify selection and scroll position survive where appropriate and no duplicate operation starts. |
| System recreation | Test [saved UI state](https://developer.android.com/develop/ui/compose/state-saving) with `StateRestorationTester`. Recreate the ViewModel from saved identifiers. If the file is missing, expect the list. |
| Process death and fresh launch | On a device, terminate the background process and reopen offline. Also launch without saved UI state. Verify files, drafts, destinations, and upload history from disk. Activity recreation alone cannot prove persistence. |
| Device reboot | Reopen the selected folder using the persisted [SAF grant](https://developer.android.com/training/data-storage/shared/documents-files). Record the provider and device used for this check. |
| Read-only access, revoked grant or inaccessible moved folder | Allow reading when possible, block unsafe writes and retain pending records. Request reselection when access is lost. Verify the destination again before resuming after access returns. |

## JVM coverage

Use line and branch coverage to find untested behavior. Prioritize data integrity, conflicts, and recovery from sync failures. Avoid tests written solely to raise percentages.

Run `./gradlew :app:createDebugUnitTestCoverageReport`. Open `app/build/reports/coverage/test/debug/index.html`. PR CI reads `report.xml` in the same directory and posts the totals in the GitHub Actions job summary. Both reports are available in the `android-reports` artifact for seven days.

Coverage includes debug JVM tests only. Instrumented tests run separately. CI checks that both reports exist. Keep CI free of percentage thresholds.

For each line or branch counter, let `total = covered + missed`.

| Condition | CI summary |
| --- | --- |
| Counter absent or `total = 0` | `N/A` |
| `total > 0` and `covered = 0` | `0.0%` |
| `covered > 0` | `100 × covered / total` percent, rounded to one decimal place |

Inspect changed code in the HTML report. For example, if only successful downloads are covered, [fail the second download](#arrange-act-assert-aaa) and verify that the listing and contents survive. Even a covered branch needs an assertion that detects an incorrect result.
