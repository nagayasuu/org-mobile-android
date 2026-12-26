# Android client compatibility requirements

Use the [Org Mobile protocol](../references/org/org-mobile.md) and [Emacs verification results](../references/org/org-mobile-verification.md) to interpret the criteria below. See the [sync design](../guidelines/architecture.md#sync-and-storage) and [test scenarios](../guidelines/testing.md#compatibility-and-recovery-scenarios) for implementation and verification.

## Release compatibility contract

Compare each update with behavior supported by the previous release. The proposed features below enter this contract when shipped. Treat these changes as breaking under the [app versioning rules](../../AGENTS.md#app-versioning).

- **Emacs interoperability** — Dropping support for a staging format or producing records in `mobileorg.org` that previously supported Emacs setups cannot import.
- **Sync behavior** — Removing a supported sync method, requiring users to recreate their settings, or making an existing action upload data that previously stayed local.
- **Local data** — Requiring manual migration to keep drafts or pending edits. An automatic migration that preserves data, destinations, and upload states is compatible.
- **Android support** — Raising `minSdk` and excluding previously supported devices.

Every update must preserve unsent work and records with an unknown upload outcome. If migration fails, retain the original data for recovery and pause uploads. Never automatically resend a record whose outcome is unknown.

## Acceptance criteria by feature

The middle column summarizes the expectations in [Org Mobile](https://orgmode.org/manual/Org-Mobile.html) and [Pushing to the mobile application](https://orgmode.org/manual/Pushing-to-the-mobile-application.html). The last column proposes acceptance criteria for this project's first release based on the tests. These criteria are specific to this project.

| Feature | Manual requirements and expectations | Proposed acceptance criteria for the first release |
| --- | --- | --- |
| Download | Read the index first and use checksums to fetch changes. | Support a configurable index path. Preserve relative paths, distinguishing identical filenames in separate directories, Japanese characters, and spaces. Handle missing checksum data and mixed digest lengths without losing data. |
| Offline reading | Show source copies and generated agendas. | Preserve view order and hierarchy, and separate display annotations from content. Distinguish repeated views of a single ID from duplicate source IDs. Support setups without agendas. |
| Capture | Append level-one entries to `mobileorg.org`. | Preserve existing contents and supply a missing final newline when necessary. Handle empty, LF-only, and populated files. Keep a local record through transfer failures. |
| TODO and tag edits | File-specific settings are encouraged. Clients must understand the state sets and exclusive groups from global settings. | Handle multiple sequences, sequences without separators, and mutually exclusive tags. Validate choices against the target file and retain the original field value. |
| Flags and edits | Reference an existing entry and record a request. | Allow changes only when the target ID occurs exactly once across all downloaded source copies. Explain why entries with missing, duplicate, unresolved, or OLP-only references and headings on the first line are read-only. The client cannot detect duplicates outside the snapshot or determine whether Emacs can resolve an ID. |
| Encryption | When enabled, Emacs and the app must use the same password. | Start with plaintext UTF-8. Block appends when encountering unsupported encryption or unknown formats. |

## Input handling

- Restrict staged paths to the selected root. Reject absolute paths, parent directory traversal, and references to external hosts. Do not automatically fetch links in body text or execute [shell or elisp links](https://orgmode.org/manual/External-Links.html).
