# Android testing strategy

Use the [feature acceptance criteria](../product-specs/android-client.md#acceptance-criteria-by-feature) to decide what a test must prove. The scenarios below guide future implementation. They do not describe current test coverage. Follow the [recommended sequence](#recommended-test-sequence) and write a failing test for each behavior before implementing it.

## Test-driven development

1. **Red** — Write a test first. Verify it fails for the expected reason.
2. **Green** — Write just enough code to pass.
3. **Refactor** — Improve the code while keeping tests green. Run `./gradlew :app:detekt` and resolve violations before finishing each refactoring.

Do not skip tests or weaken assertions to make a build pass. When a requirement changes, update the expected behavior in the test and explain the change.

Use JUnit 4 for pure Kotlin tests in `app/src/test/java/`. Use AndroidJUnit4 in `app/src/androidTest/java/`, with Compose UI testing or Espresso as needed. Mirror production packages, suffix test classes with `Test`, and describe behavior in method names like `addition_isCorrect`. No coverage threshold is configured.

## Where to test

| Subject | Test environment | What to assert |
| --- | --- | --- |
| Org parser and formatter | JUnit 4 on the JVM | Parsed values and exact output bytes for representative Org input, including invalid and boundary cases. |
| Sync planner, conflict detector and retry policy | JUnit 4 on the JVM | Given immutable metadata, fixed times and IDs, check the selected action and reason. |
| Repository | JVM with fake storage and staging | Committed contents, pending operations and actual writes after success, failure or cancellation. |
| ViewModel | JVM with a fake repository | Screen state after each action, including the previous list and a useful error after failure. |
| Persistence and folder access | AndroidJUnit4 with real storage and a test document provider | Reopen stored data and exercise Android permission handling. |
| Compose | AndroidJUnit4 and Compose UI tests | Visible content, enabled actions and callbacks in response to user input. |

Use real core functions and representative files. Prefer [controllable fakes](https://developer.android.com/training/testing/fundamentals/test-doubles) for I/O failures. A fake staging destination can save the bytes and then lose the response. Use a mock when a specific interaction is the behavior under test and the result is otherwise hard to observe. Verify provider capabilities separately with the actual provider before enabling writes.

Run JVM tests with `./gradlew :app:testDebugUnitTest` and device tests with `./gradlew :app:connectedDebugAndroidTest`. See the [AAA examples](#arrange-act-assert-aaa) and [JVM coverage guidance](#jvm-coverage).

## Recommended test sequence

| Stage | Checks |
| --- | --- |
| 1. Reading | Parse the index, multiple TODO sequences, paths containing spaces and Japanese characters, and mixed checksum formats. Navigate from an agenda entry with a unique ID to its staged source copy. Open the previous snapshot offline. |
| 2. Capture | Retain drafts through restarts. Preserve existing staged records. Verify each capture appears exactly once in the inbox after pull. Avoid duplicate uploads after connection loss. |
| 3. Flags and edits | Round-trip an ID-based flag and TODO edit. Test stale old values, missing IDs, duplicate IDs, and the same item in multiple views. Then check tags, priorities, and heading edits. |
| 4. Broader compatibility | Test multiple Org versions, outline paths, body and date edits, encryption, and conflicts between devices separately. |

Use JUnit 4 for pure Kotlin tests of parsing and record generation. Use AndroidJUnit4 for folder selection, permissions, and display after restart. The [Emacs verification results](../references/org/org-mobile-verification.md) cover local file exchange with Emacs. Android devices, sync providers, and WebDAV servers have yet to be tested.

## Coroutines and flows

- Use [runTest and virtual time](https://developer.android.com/kotlin/coroutines/test) for coroutine unit tests. Share one `TestCoroutineScheduler` across injected test dispatchers. For local tests using `viewModelScope`, replace Main before creating the ViewModel and reset it in teardown.
- Run queued work at the current time with `runCurrent()`. To test a retry delay, assert no attempt before the deadline, advance to it with `advanceTimeBy`, then call `runCurrent()` and check the attempt count. Use `advanceUntilIdle()` for finite work. Avoid real sleeps.
- For [StateFlow tests](https://developer.android.com/kotlin/flow/test), read `value` after the action settles. With `stateIn` and `WhileSubscribed` or lazy sharing, start a collector in `backgroundScope` and let it subscribe before triggering the action. Rapid updates may skip intermediate values.
- To check progress, pause a fake download, assert that the saved list remains visible while refreshing, then release the fake with an error. Check that the list and error are visible and `isRefreshing` is false.
- Collect, cancel and collect again. Verify that observation alone causes no writes or sync requests. Tap **Refresh** once and verify one request, including after recomposition.

## Compatibility and recovery scenarios

### Reading

Follow the [incremental download procedure](../references/org/org-mobile.md#recommended-incremental-download-procedure-for-android). Exercise these cases before adding uploads.

| Scenario | Expected result |
| --- | --- |
| First launch, then a successful download with no files | The UI distinguishes no saved snapshot from a valid empty list. |
| Configured index path, Japanese characters, spaces and equal filenames in different folders | Each relative path resolves to the correct content. Paths outside the staging root are rejected. |
| Matching cached file, missing checksums or mixed digest lengths | Reuse only verified complete matches for the same destination and path. Fetch uncertain files and keep the old snapshot if verification fails. |
| Second file fails, the index changes during transfer, or local publication fails | Compare an independent copy of the previous listing and bytes with the reopened store. Neither changes. |
| Reopen offline with or without agendas | Saved files remain readable. Preserve view order and hierarchy. Repeated views of one source ID do not count as duplicate source IDs. |

### Capture and sync

Check [outgoing records](architecture.md#recommended-rules-for-building-outgoing-records) and [retry behavior](architecture.md#recommended-storage-and-retry-behavior) separately. Assert both the local record state and the bytes written to staging.

| Scenario | Expected result |
| --- | --- |
| Empty, LF-only or populated file with or without a final LF | Preserve the existing bytes, insert a missing separator when needed and append one complete UTF-8 record. |
| Invalid title, embedded heading, unreadable file, unknown record or unsupported encryption | Preserve user input and issue no write. A failed read never counts as an empty file. |
| Switch accounts or staging roots with pending changes | Keep drafts and changes bound to the original destination. No pending record crosses destinations. |
| Foreground and background sync overlap | Pause the first transfer. Verify that the second cannot start a competing transfer for the same destination. |
| Cancel before writing, then separately interrupt after a write may have started | Keep the first record unsent. Preserve uncertainty about the second and propagate cancellation in both cases. |
| Fake commits an append and drops the response, or the process restarts during upload | On the next sync, retain the unknown outcome and issue no second append. An empty staging file alone cannot prove import. |
| WebDAV returns HTTP 412 or lacks a strong validator for replacement | Retain pending changes. Discard stale combined bytes after 412 and re-read before rebuilding. Never send an unconditional replacement. |

### Flags and edits

- Test missing, unresolved, duplicate and outline-only IDs, plus first-line headings. Check the read-only explanation. For an otherwise eligible unique ID, verify the generated target and original field value.
- Cover multiple TODO sequences, exclusive tag groups and preservation of FLAGGED. If the target disappears or its field changes before upload, retain the edit for review.
- Preserve the first old value across corrections to an unsent field and the order of repeated completions. Use the [Emacs round trip](../references/org/org-mobile-verification.md#round-trip) to check the imported result, including exactly one inbox entry per capture. A successful staging write alone cannot establish that result.

## Restoration and folder access

| Boundary | Verification |
| --- | --- |
| Recomposition and configuration change | Recompose and recreate the activity. Verify selection and scroll position survive where appropriate and no duplicate operation starts. |
| System recreation | Exercise [saved UI state](https://developer.android.com/develop/ui/compose/state-saving) with StateRestorationTester and recreate the ViewModel from saved identifiers. Verify a missing file falls back to the list. |
| Process death and fresh launch | In a separate device scenario, terminate the background process and reopen offline. Also start fresh without saved UI state. Verify committed files, drafts, destinations and upload history from disk. Activity recreation alone cannot prove persistence. |
| Device reboot | Reopen the selected folder using the persisted [SAF grant](https://developer.android.com/training/data-storage/shared/documents-files). Record the provider and device used for this check. |
| Read-only access, revoked grant or inaccessible moved folder | Allow reading when possible, block unsafe writes and retain pending records. Request reselection when access is lost. Verify the destination again before resuming after access returns. |

Report device, provider and Emacs checks separately when they require manual setup. The JVM suite and ordinary emulator run do not establish compatibility with every sync provider.

## Arrange-Act-Assert (AAA)

- **Arrange** the inputs, initial state, and test doubles. Extract repetitive setup into helpers while keeping the conditions that determine the outcome visible in the test.
- **Act** by exercising the behavior under test. Keep this step short and focused.
- **Assert** the expected return value or observable effects.
- Separate phases with one blank line. Avoid extra blank lines within a phase and redundant phase labels. Omit separators when a short test is already clear.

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

- Use line and branch coverage to find untested behavior. Keep CI free of minimum coverage thresholds.
- Prioritize assertions about data integrity, conflicts, and recovery from sync failures. Avoid tests written solely to raise percentages.
- Before refactoring code with gaps in its tests, capture the current behavior in tests and verify they pass before and after the change.

Run `./gradlew :app:createDebugUnitTestCoverageReport` and open `app/build/reports/coverage/test/debug/index.html`. Pull request CI reads the totals from `report.xml` in the same directory and displays line and branch coverage in the GitHub Actions job summary. Download the `android-reports` artifact within seven days for the HTML and XML reports.

These figures cover debug JVM tests only. Instrumented tests run separately. A missing counter or a metric with no measurable items appears as `N/A`. A result of 0% means the report includes measurable items and the tests exercised none of them. CI checks that the reports are generated and applies no minimum percentage.

Use the HTML report to find untested decisions in changed code. For example, if the successful download path runs but the failure branch remains uncovered, simulate a failure on the second file and assert that both the previous listing and file contents survive. Even a covered branch needs an assertion that detects an incorrect result.
