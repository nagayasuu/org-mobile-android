# Android testing strategy

Use the [feature acceptance criteria](org-mobile.md#acceptance-criteria-by-feature) to decide what a test must prove. The scenarios below guide future implementation. They do not describe current test coverage. Follow the [recommended sequence](org-mobile.md#recommended-test-sequence) and write a failing test for each behavior before implementing it.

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

Run JVM tests with `./gradlew :app:testDebugUnitTest` and device tests with `./gradlew :app:connectedDebugAndroidTest`. See the [AAA examples](android-architecture.md#arrange-act-assert-aaa) and [JVM coverage guidance](android-architecture.md#jvm-coverage).

## Coroutines and flows

- Use [runTest and virtual time](https://developer.android.com/kotlin/coroutines/test) for coroutine unit tests. Share one `TestCoroutineScheduler` across injected test dispatchers. For local tests using `viewModelScope`, replace Main before creating the ViewModel and reset it in teardown.
- Run queued work at the current time with `runCurrent()`. To test a retry delay, assert no attempt before the deadline, advance to it with `advanceTimeBy`, then call `runCurrent()` and check the attempt count. Use `advanceUntilIdle()` for finite work. Avoid real sleeps.
- For [StateFlow tests](https://developer.android.com/kotlin/flow/test), read `value` after the action settles. With `stateIn` and `WhileSubscribed` or lazy sharing, start a collector in `backgroundScope` and let it subscribe before triggering the action. Rapid updates may skip intermediate values.
- To check progress, pause a fake download, assert that the saved list remains visible while refreshing, then release the fake with an error. Check that the list and error are visible and `isRefreshing` is false.
- Collect, cancel and collect again. Verify that observation alone causes no writes or sync requests. Tap **Refresh** once and verify one request, including after recomposition.

## Compatibility and recovery scenarios

### Reading

Follow the [incremental download procedure](org-mobile.md#recommended-incremental-download-procedure-for-android). Exercise these cases before adding uploads.

| Scenario | Expected result |
| --- | --- |
| First launch, then a successful download with no files | The UI distinguishes no saved snapshot from a valid empty list. |
| Configured index path, Japanese characters, spaces and equal filenames in different folders | Each relative path resolves to the correct content. Paths outside the staging root are rejected. |
| Matching cached file, missing checksums or mixed digest lengths | Reuse only verified complete matches for the same destination and path. Fetch uncertain files and keep the old snapshot if verification fails. |
| Second file fails, the index changes during transfer, or local publication fails | Compare an independent copy of the previous listing and bytes with the reopened store. Neither changes. |
| Reopen offline with or without agendas | Saved files remain readable. Preserve view order and hierarchy. Repeated views of one source ID do not count as duplicate source IDs. |

### Capture and sync

Check [outgoing records](org-mobile.md#recommended-rules-for-building-outgoing-records) and [retry behavior](org-mobile.md#recommended-storage-and-retry-behavior) separately. Assert both the local record state and the bytes written to staging.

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
- Preserve the first old value across corrections to an unsent field and the order of repeated completions. Use the [Emacs round trip](org-mobile-verification.md#round-trip) to check the imported result, including exactly one inbox entry per capture. A successful staging write alone cannot establish that result.

## Restoration and folder access

| Boundary | Verification |
| --- | --- |
| Recomposition and configuration change | Recompose and recreate the activity. Verify selection and scroll position survive where appropriate and no duplicate operation starts. |
| System recreation | Exercise [saved UI state](https://developer.android.com/develop/ui/compose/state-saving) with StateRestorationTester and recreate the ViewModel from saved identifiers. Verify a missing file falls back to the list. |
| Process death and fresh launch | In a separate device scenario, terminate the background process and reopen offline. Also start fresh without saved UI state. Verify committed files, drafts, destinations and upload history from disk. Activity recreation alone cannot prove persistence. |
| Device reboot | Reopen the selected folder using the persisted [SAF grant](https://developer.android.com/training/data-storage/shared/documents-files). Record the provider and device used for this check. |
| Read-only access, revoked grant or inaccessible moved folder | Allow reading when possible, block unsafe writes and retain pending records. Request reselection when access is lost. Verify the destination again before resuming after access returns. |

Report device, provider and Emacs checks separately when they require manual setup. The JVM suite and ordinary emulator run do not establish compatibility with every sync provider.
