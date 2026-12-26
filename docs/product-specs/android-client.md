# Android client compatibility requirements

Use the [Org Mobile protocol](../references/org/org-mobile.md) and [Emacs verification results](../references/org/org-mobile-verification.md) to interpret these requirements. See the [sync design](../guidelines/architecture.md#sync-and-storage) and [test scenarios](../guidelines/testing.md#compatibility-and-recovery-scenarios) for implementation and verification.

## Acceptance criteria by feature

The middle column summarizes [Org Mobile](https://orgmode.org/manual/Org-Mobile.html) and [Pushing to the mobile application](https://orgmode.org/manual/Pushing-to-the-mobile-application.html). The last column proposes first-release criteria based on the Emacs tests.

| Feature | Org manual | Proposed first release |
| --- | --- | --- |
| Download | Read the index first. Use checksums to fetch changes. | Allow a configurable index path. Preserve relative paths, including spaces and Japanese characters. Distinguish identical filenames in different folders. Handle missing checksums and mixed digest lengths without data loss. |
| Offline reading | Show source copies and generated agendas. | Support setups with or without agendas. Preserve view order and hierarchy. Keep display annotations separate from content. Distinguish repeated views from duplicate source IDs. |
| Capture | Append level-one entries to `mobileorg.org`. | Preserve all existing bytes. [Insert LF](../guidelines/architecture.md#append-postcondition) only if a nonempty file lacks a final LF. Handle empty, LF-only, and populated files. Keep a local record if transfer fails. |
| TODO and tag edits | Support global state sets and exclusive tag groups. File-specific settings are encouraged. | Handle multiple TODO sequences, sequences without separators, and mutually exclusive tags. Validate choices against the target file. Retain the original field value. |
| Flags and edits | Reference an existing entry and record a request. | Apply the [target checks](#flag-and-edit-targets). Explain why a target is read-only. |
| Encryption | When enabled, both sides must use the same password. | Start with plaintext UTF-8. Block appends for unsupported encryption or unknown formats. |

### Deferred edits

Defer [body, date, and time edits](../references/org/org-mobile-verification.md#body-and-date-edits) and [priority removal](../references/org/org-mobile-verification.md#priorities) beyond the first release. Offer a flag with a review note where appropriate.

### Flag and edit targets

Let `n` count source entries with the target ID in the current snapshot. Exclude agenda views. Apply the first matching row.

| Condition | Result |
| --- | --- |
| No ID, including an outline path (OLP) alone | Read-only. An ID is required. |
| `n = 0` | Read-only. No source entry matches the ID. |
| `n > 1` | Read-only. The ID is duplicated. |
| `n = 1` and the source heading is on line 1 | Read-only. The heading is on the first line. |
| `n = 1` and the source heading is below line 1 | The target passes this check. Apply the [outgoing record rules](../guidelines/architecture.md#recommended-rules-for-building-outgoing-records) before upload. |

The [ID check](../references/org/org-mobile.md#identifying-the-target) cannot detect duplicates outside the snapshot or guarantee that Emacs can locate the original during pull.

## Input handling

| Input | Constraint |
| --- | --- |
| Staged path | Require a relative path within the selected root. Reject parent directory traversal and references to external hosts. |
| Link in body text | Never fetch automatically. |
| [Shell or elisp link](https://orgmode.org/manual/External-Links.html) | Never execute. |

## Release compatibility contract

Compare each update with the previous release. A feature enters this contract when it ships. Classify changes in this table as [breaking](../../AGENTS.md#app-versioning).

| Area | Breaking change |
| --- | --- |
| Emacs interoperability | Drop a supported staging format or produce `mobileorg.org` records that a previously supported Emacs setup cannot import. |
| Sync behavior | Remove a supported sync method, require users to recreate settings, or make an existing action upload previously local data. |
| Local data | Require manual migration to retain drafts or pending edits. |
| Android support | Raise `minSdk` and exclude previously supported devices. |

An automatic migration is compatible if it preserves data, destinations, and upload states. The following rules apply even to breaking updates.

| Condition | Required outcome |
| --- | --- |
| Any update | Preserve unsent work and records with unknown upload outcomes. |
| Migration fails | Retain the original data for recovery and pause uploads. |
| Upload outcome is unknown | Never resend the record automatically. |
