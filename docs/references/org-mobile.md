# Org Mobile protocol and Android client requirements

**Emacs owns the original Org files. Android reads staged copies offline and appends captures and change requests to `mobileorg.org`.** A successful upload confirms that the records reached the staging area. Only a later pull in Emacs can apply the changes.

The [Org Mobile chapter of The Org Manual](https://orgmode.org/manual/Org-Mobile.html) describes the workflow and expectations for mobile clients. It leaves some file formats and cross-version behavior unspecified. This guide distinguishes four kinds of information, reviewed on 2026-12-20.

- **Manual** — Behavior described in the official manual. References for general Org syntax appear alongside the relevant rules.
- **Public settings** — Help for variables and commands in GNU Emacs 31.1 with Org 9.8.7 (`C-h v` and `C-h f`). Defaults were checked in that environment.
- **Observed** — Results from running public commands with independently created test data. See the [verification procedures and edge cases](org-mobile-verification.md). No source code from existing implementations was reused.
- **Recommendation** — Design choices proposed for this Android client. [Section 7](#7-android-client-compatibility-requirements) summarizes the proposed scope.

## 1. Purpose and operation

[Org Mobile](https://orgmode.org/manual/Org-Mobile.html) is a file exchange protocol for using a desktop Org setup on the go. Emacs selects the files and generates agenda views. A mobile device downloads a snapshot for offline reading and capture. To edit an existing entry, the client records the target and the requested change. Emacs processes the request on import, so the client can leave agenda queries and repeating task logic to Emacs.

**Recommendation** — Show the last downloaded snapshot, pending local actions, and upload status separately. The originals can change while the device is offline. Even after an upload, the previous state can remain visible until Emacs publishes a new snapshot.

## 2. Sync protocol and data flow

**Manual** — Both sides need read and write access to a shared directory called the staging area. See [Setting up the staging area](https://orgmode.org/manual/Setting-up-the-staging-area.html), [Pushing to the mobile application](https://orgmode.org/manual/Pushing-to-the-mobile-application.html), and [Pulling from the mobile application](https://orgmode.org/manual/Pulling-from-the-mobile-application.html).

**Terminology** — The opening of the manual's pull section covers downloading files, appending changes, and moving records to the inbox. Following the command help and observed behavior, this guide uses *push* and *pull* for the Emacs commands and *download* and *upload* for Android operations. Running `org-mobile-pull` does not import drafts still on the device or changes made directly to staged copies of source files.

```mermaid
sequenceDiagram
    participant E as Emacs
    participant S as Staging area
    participant A as Android

    E->>S: org-mobile-push<br/>Publish files, views, index and checksums
    A->>S: Read the index, then checksums
    S-->>A: Index and checksum list
    A->>S: Request changed files
    S-->>A: Source copies and agenda views
    Note over A: Browse the offline snapshot<br/>Queue captures, flags and edits

    A->>S: Read mobileorg.org
    S-->>A: Current contents
    A->>S: Append queued records to mobileorg.org

    E->>S: org-mobile-pull<br/>Read mobileorg.org
    S-->>E: Pending records
    E->>E: Append records to the inbox
    E->>S: Clear mobileorg.org
    E->>E: Apply flags and edits to originals
    Note over E: Keep captures and errors in the inbox

    E->>E: Save changes
    E->>S: org-mobile-push<br/>Publish the updated snapshot
    A->>S: Download changes
    S-->>A: Updated snapshot
```

| Step | Operation | Result |
| --- | --- | --- |
| 1 | Emacs runs `org-mobile-push` | Emacs stages copies of selected files, agenda views, an index, and checksums. |
| 2 | Android downloads | The client reads the index, fetches changed files, and makes the snapshot available offline. |
| 3 | Android uploads | The client appends new notes (captures), review flags, and edit events to the staged `mobileorg.org`. |
| 4 | Emacs runs `org-mobile-pull` | Emacs moves the records to its local inbox, empties the staged `mobileorg.org`, then processes changes. Review captures and errors in the inbox and flagged entries in a dedicated agenda. |
| 5 | Emacs saves and pushes again, then Android downloads | The client receives the latest source data. A capture appears in the next snapshot only if the inbox or the file it was moved to is included in the push. |

These operations can happen at different times as long as both sides use the same staging area. With folder sync, the device writes to its local folder, a separate service transfers the file to the desktop, and Emacs imports it. The [Org FAQ](https://orgmode.org/worg/org-faq/) also describes transferring files between a local working directory and remote storage.

## 3. File types, structure, and roles

| Location and file | Contents | Android behavior |
| --- | --- | --- |
| Staging area — `index.org` | Available states, tags, priorities, and links to staged files. The name is configurable. | Read first. |
| Staging area — `checksums.dat` | Checksum values and relative paths. A typical push includes rows for the index and `mobileorg.org`. | Read to detect changes. |
| Staging area — `agendas.org` | Views generated by Emacs. Some configurations omit this file. | Read when linked from the index. |
| Staging area — e.g. `sub/tasks.org` | A copy of an original file at its relative path. | Read the copy and record edits separately. |
| Staging area — `mobileorg.org` | Org text containing captures, edits, and flags. The help for `org-mobile-capture-file` describes the name as fixed. | Read the latest contents and append, even when the index has no link to this file. |
| Desktop — originals and inbox | The user's Org files and the destination for pulled records. | Use the staging area. Never write directly to the originals or inbox. |

**Name collisions** — Keep the relative paths of published source files distinct from the index, `agendas.org`, `checksums.dat`, and `mobileorg.org`. In a test with a source file named `mobileorg.org` at the root, push overwrote pending captures and added a link to that file in the index. Root-level source files named `index.org` or `agendas.org` also produced duplicate checksum rows for their respective paths. We recommend blocking writes to a staging area with such collisions and asking the user to check the configuration.

### Index

**Observed** — The first push in the [round trip](org-mobile-verification.md#round-trip) generated this `index.org`.

```org
#+READONLY
#+TODO: TODO WAIT | DONE
#+TODO: ASK | OK
#+TAGS: { home work } urgent phone
#+ALLPRIORITIES: A B C
* [[file:agendas.org][Agenda Views]]
* [[file:notes/café list.org][notes/café list.org]]
* [[file:tasks.org][tasks.org]]
```

- **Observed** — The target after `file:` identifies the file to fetch. The description supplies the display text. The index listed `tasks.org` and `sub/tasks.org` separately. It preserved the two consecutive spaces in `sub/two  spaces.org` and the literal symbols in `sub/a#b%20c.org`. Even with the index at `dir/start.org`, `file:tasks.org` referred to `tasks.org` at the staging root. A push with no files or views produced a valid index with zero links.
- **Recommendation** — Store the staging root and relative index path separately. Resolve targets against the root. For WebDAV, encode each path segment when constructing the URL. A literal `%20` in a filename becomes `%2520` in the URL. [Org's link format](https://orgmode.org/manual/Link-Format.html) requires escaping square brackets, yet the test index contained a literal `x[y].org`. Report ambiguous links and skip fetching them.

### Index choices and file-specific settings

**Manual** — [Org Mobile](https://orgmode.org/manual/Org-Mobile.html) advises configuring important states and tags globally in `org-todo-keywords`, `org-tag-alist`, and `org-tag-persistent-alist`. Clients must understand the sets of TODO states and mutually exclusive tags derived from those settings. The manual also encourages support for file-specific settings.

| Field | Meaning in Org | Observed limits of the index |
| --- | --- | --- |
| [TODO states](https://orgmode.org/manual/Per_002dfile-keywords.html) | `#+TODO:` and `#+SEQ_TODO:` define sequences. `#+TYP_TODO:` defines types. Treat each line separately. States after the vertical bar count as done. Without the bar, only the last state counts as done. The name in `WAIT(w@/!)` is `WAIT`. | The index included global `TODO WAIT` with done state `DONE` and local `ASK` with done state `OK`. Emacs rejected `ASK → DONE` in the file with the local definition. In another test, the index merged multiple local definitions into one line. |
| [Tags](https://orgmode.org/manual/Setting-Tags.html) | `#+TAGS:` supplies choices. An empty declaration uses a dynamic list. At most one tag in `{ home work }` can be selected. `#+STARTUP: noptag` disables the addition of persistent tags. | The index preserved braces for a group in `org-tag-alist`. In some tests it listed members of groups from `org-tag-persistent-alist` or local `{ east west }` as independent choices. Pull accepted `:work:home:other:` despite the exclusivity rule. |
| [Priorities](https://orgmode.org/manual/Priorities.html) | In a source file, `#+PRIORITIES: A C B` specifies highest, lowest, and default in that order. The index lists individual choices in `#+ALLPRIORITIES:`. The default for `org-mobile-allpriorities` is `A B C`. | With a numeric range of 1 to 12 and a default of 5, the index still listed `A B C`. Sending `10 → 11` for `[#10]` worked. |

**Recommendation** — When the target file defines TODO states, use those definitions. Preserve case and omit selection keys and logging directives from outgoing values. Preserve existing unknown tags and switch selections within exclusive groups. If the index loses the scope of a global setting or a tag group's exclusivity, let the user supply missing configuration on the device. Defer edits whose valid values remain uncertain.

### Source files and agendas

**Org syntax** — A heading starts at the beginning of a line with one or more stars followed by whitespace. The number of stars gives the level. Parse the TODO state, priority, `COMMENT` marker, title, and trailing tags separately. The section starts just after the heading and ends immediately before the next heading of any level or at the end of the file. It can contain scheduling and deadline information, properties, and prose. See [Org Syntax](https://orgmode.org/worg/org-syntax.html).

**Observed** — These excerpts show the same entry in `tasks.org` and `agendas.org`. Some alignment spaces are omitted in the agenda excerpt.

```org
* Work
** TODO [#A] Review the spec :work:urgent:
:PROPERTIES:
:ID: test-01
:END:
Check the acceptance criteria.
```

```org
#+READONLY
* ToDo: ALL<after>KEYS=t TITLE: All TODO</after>
**  TODO [#A] Review the spec :work:urgent:<before>tasks:</before>
   Check the acceptance criteria.
   :PROPERTIES:
   :ORIGINAL_ID: test-01
   :END:
```

- **Observed** — View headings contained `<after>` annotations. Entries had `<before>` annotations and an indented `ORIGINAL_ID` after the prose. The weekly agenda used level 2 for dates and level 3 for entries. The TODO list used level 2 for entries. The same ID appeared in both views. Some entries showed the planning line and only the beginning of the body.
- **Recommendation** — Treat annotations as agenda display information. Preserve the order of dates, time grid lines, and rows without references. Read old values for edits from the staged source copy. Never use an agenda excerpt as the `body` value.
- **Manual** — Emacs assigns IDs to entries referenced by the agenda by default. With `org-mobile-force-id-on-agenda-items` set to `nil`, a unique outline path can identify an entry. See the [notes on pushing](https://orgmode.org/manual/Pushing-to-the-mobile-application.html).

### Records in `mobileorg.org`

**Manual** — Each capture and edit event appears as a level-one entry in the inbox. Emacs annotates failed events with an error and leaves them in the inbox. A client can also request review by flagging an entry. Emacs adds the `FLAGGED` tag to the original entry. Flags and edit conflicts have separate workflows. See [Pulling from the mobile application](https://orgmode.org/manual/Pulling-from-the-mobile-application.html).

**Public settings and observations** — The help for `org-mobile-action-alist` describes `F(action:data)` followed by a link to the entry. The `:data` part is optional. A [public example of submitted records](https://superuser.com/questions/1704651/emacs-org-mode-mobile-org-mobile-pull-issue) also informed the test. This input contains a capture, a TODO edit, and a flag with a note, in that order. The test used UTF-8, LF line endings, and a final newline.

```org
* TODO Print handouts :phone:
Two copies for the meeting.
* F(edit:todo) [[id:test-01][Review the spec]]
** Old value
TODO
** New value
DONE
** End of edit
* F() [[id:test-01][Review the spec]]
Check with the owner.
```

The capture remained in the inbox. Emacs changed the original entry to `DONE` and added the `FLAGGED` tag and `THEFLAGGINGNOTE` property. Sending only the `F()` heading with its link also flagged the entry and left the note property empty.

## 4. Push and pull behavior

**Public settings** — See the [Org variable reference](https://orgmode.org/worg/doc.html) or use `C-h v` in Emacs.

| Emacs setting | What to check during development |
| --- | --- |
| `org-directory` | Base directory for the originals. Keep published files under this directory and preserve relative paths. The [push notes](https://orgmode.org/manual/Pushing-to-the-mobile-application.html) say a symbolic link should have the same name as its target. |
| `org-mobile-directory` | Staging area. It can be a locally mounted directory or a remote location accessed through TRAMP. WebDAV is one option. |
| `org-mobile-files` / `org-mobile-files-exclude-regexp` | The default list is `(org-agenda-files)`. Entries can be files, directories, or the symbols `org-agenda-files` and `org-agenda-text-search-extra-files`. A regular expression controls exclusions. |
| `org-mobile-agendas` | `default` selects the weekly agenda and TODO list. `custom` selects custom views. The default value `all` selects both sets. A list of selection keys is also valid. |
| `org-mobile-index-file` | Index path relative to the staging root. The default is `index.org`. The tests also used `start.org`. |
| `org-mobile-inbox-for-pull` | Local Emacs inbox. The default is `~/org/from-mobile.org`. Keep it under `org-directory` and outside the staging area and the web server's document root. |

### What happens during `org-mobile-push`

The tests covered four steps in the [push procedure](https://orgmode.org/manual/Pushing-to-the-mobile-application.html).

1. **File selection** — When `org-mobile-files` contained a directory, Emacs included its immediate `.org` files. It skipped nested `.org` files and immediate `.txt` files. Removing a file from the selection or excluding it removed the file from the next index and checksum list. The previous staged copy remained.
2. **Agenda generation and saving** — Setting `org-mobile-agendas` to `'("t")` generated the TODO list. Emacs added IDs to the originals of listed TODO entries that lacked IDs. Completed entries and ordinary headings absent from the list received no IDs. On a first push with `'custom` and no custom views, Emacs generated neither an agenda nor an agenda link. The undocumented value `nil` gave the same result. **Switching to either setting after generating an agenda left the old file and index link in place. Only the checksum row disappeared.**
3. **Copying files** — After a staged source copy was modified or deleted, pushing again restored it from the original. Without the name collisions described in section 3, push preserved pending captures in `mobileorg.org`. Push alone left the captures outside the inbox.
4. **Writing the index and checksums** — Emacs reported copying the files, writing the index, then writing checksums. The tests could not establish whether the update is atomic across files. Clients should allow for changes during a download.

### What happens during `org-mobile-pull`

The table compares the [manual's pull procedure](https://orgmode.org/manual/Pulling-from-the-mobile-application.html) with the test results.

| Condition | Observed behavior on Org 9.8.7 |
| --- | --- |
| `mobileorg.org` missing, zero bytes, LF only, or spaces and LF only | Emacs reported `No new items`. The inbox, staging files, and checksums stayed unchanged. |
| New records | Emacs appended the records to the existing inbox and emptied the staged file. Removing either the index or the checksum file separately still allowed capture import. |
| Successful edit | Emacs removed the processed event from the inbox and changed the source buffer. Immediately after a batch pull, the inbox was saved but the source file on disk still held the old value. The tests explicitly saved the buffers. |
| Some edits conflict | Captures and failed events stayed in the inbox. Other successful edits took effect. The staged file was empty. Errors persisted in the inbox through the next normal pull. |
| After editing and before pushing again | Staged source copies and the agenda still showed the previous data. The next push published the changes. |

**Manual** — [Review flagged entries](https://orgmode.org/manual/Pulling-from-the-mobile-application.html) in the dedicated Emacs agenda. Press `?` to display the entire note and press it again to remove the tag and note. Resolve failed events left in the inbox manually.

**Observed** — `org-mobile-pre-push-hook` and `org-mobile-post-push-hook` ran before and after publishing. `org-mobile-pre-pull-hook` ran even on an empty pull. By the time `org-mobile-before-process-capture-hook` exposed the incoming records, the staged `mobileorg.org` was already empty. `org-mobile-post-pull-hook` ran for a pull with captures and for a pull with only conflicts. It did not run on an empty pull. A custom transfer step needs to propagate the emptied `mobileorg.org` to remote storage. See the [public hook documentation](https://orgmode.org/worg/doc.html).

## 5. Checksums

The [manual](https://orgmode.org/manual/Pushing-to-the-mobile-application.html) describes using `checksums.dat` for incremental downloads. The row format and digest choices below were observed in the test environment and may vary across versions.

**Observed** — This `checksums.dat` came from the same push as the index in section 3. The generated files matched MD5. The staged source copies matched SHA-1 with `org-mobile-checksum-binary` set to `shasum`. **Rows in a single file can have different digest lengths.** Generated IDs and agenda dates can change the values between runs.

```text
91d38bd67eed71402e4261ee7a869847  index.org
68b329da9893e34099c7d8ad5cb9c940  mobileorg.org
33ffbb9a00f2d45e00d776d48eaa8e52b55b6595  notes/café list.org
b8e5711d03537d2cd5ad68171159cff5133f2a48  tasks.org
509da12f5c5dc983e4c087103e6f90e8  agendas.org
```

### Comparing checksum results

The tests varied `org-mobile-checksum-binary` and compared the results with checksums calculated independently from the staged files. The table covers plaintext UTF-8 with LF line endings.

| Configured command | Source copy | Index, agenda, and `mobileorg.org` |
| --- | --- | --- |
| `shasum` (default in this environment) | All 40 hexadecimal digits of SHA-1 | All 32 hexadecimal digits of MD5 |
| `md5sum` | All 32 digits of MD5 | All 32 digits of MD5 |
| `sha256sum` | **First 40 digits** of SHA-256 | All 32 digits of MD5 |
| `nil` | The first push stopped with a missing checksum command error. | Emacs generated neither the index nor the checksum file. |

- **Source copies** — Digests matched the raw bytes even for an empty file, a UTF-8 byte order mark (BOM), CRLF line endings, or a missing final newline. Changing the BOM or line endings before verification changes the digest.
- **Capture file** — The first push produced one LF byte with digest `68b329da9893e34099c7d8ad5cb9c940`. Appending records alone left `checksums.dat` unchanged. After import, the file was zero bytes with digest `d41d8cd98f00b204e9800998ecf8427e`. Pushing again restored the LF. When the pending capture was `* Note` followed by CRLF, push preserved the CRLF bytes, but the recorded digest matched MD5 of the text with LF.
- **Encryption** — Two first pushes with identical inputs, one encrypted and one in plaintext, produced different bytes for all four Org files and identical `checksums.dat` files. A client cannot assume that hashing the raw encrypted bytes will reproduce the listed values.

### Recommended incremental download procedure for Android

1. Read the index first and enumerate its links. Ignore paths that appear only in `checksums.dat`. If the index is unreadable, keep the previous snapshot. Distinguish a valid index with zero links from an empty or unrecognized file.
2. Remove the line ending from each checksum row. Split once at the first pair of consecutive ASCII spaces. The left side is the value and the entire right side is the relative path. Preserve all spaces in the path. **Compare checksum values as opaque strings for change detection.** A 40-digit value alone cannot identify SHA-1. Reuse a complete cached file only when the sync destination, relative path, and value match the last successful download.
3. If the checksum file is missing or a malformed row has no identifiable path, fetch every linked file again. If the affected path is known, refetch that file. A missing agenda row in an otherwise present list may indicate the stale view described in section 4. Even after refetching, mark its freshness as uncertain. Pause the update if a path occurs twice within the index or checksum list, or if a name collision from section 3 occurs.
4. Read the index and checksum list again after downloading. Keep the previous snapshot and retry if either changed, a required file is unavailable, or a downloaded file fails verification with a known algorithm. Indicate when checksums are unavailable or the algorithm is unknown and content could not be verified. External sync can still mix files from different pushes even if both reads agree.
5. On success, replace the file listing and cache together. Remove items missing from the new index from the listing and hold any pending operations on them for review. Always reread `mobileorg.org` before uploading. Android should never modify `checksums.dat`.

## 6. Changes and conflicts

### Identifying the target

The following tests used Org 9.8.7. Matching a source `ID` to an agenda `ORIGINAL_ID` and constructing a link are separate from Emacs being able to locate the original during pull.

- **ID** — An agenda value of `ORIGINAL_ID: test-01` corresponds to `ID: test-01` in the original. Use `id:test-01` as the outgoing link target. A TODO edit with a stale display name succeeded when the ID matched. A missing ID caused `BAD REFERENCE`. When two entries shared an ID, Emacs silently updated the first even though the link description named the second.
- **Search scope** — A file listed only in `org-mobile-files` produced `BAD REFERENCE` on pull in a separate process even though its unique ID appeared in the published file and agenda. The edit succeeded after adding the file to `org-agenda-files` or `org-id-extra-files`, or explicitly passing it to `org-id-update-id-locations`. See the [ID lookup settings](https://orgmode.org/worg/doc.html) and the [reproduction steps](org-mobile-verification.md#index-entries-and-edit-targets).
- **First line** — When a heading with an ID occupied the first line of the original file, a TODO edit and a flag each failed with `Before first headline`. A heading edit had no effect despite a zero error count. The tests succeeded with a title line above the heading.
- **Outline path (OLP)** — Existing IDs remained in use when automatic ID assignment was disabled. Entries without IDs produced references such as `olp:tasks.org:Work/Review the spec` for a nested heading and `olp:tasks.org:/Buy apples` for a top-level heading. Use the OLP directly without prepending `id:`.
- **Path collisions** — Identical headings in `tasks.org` and `sub/tasks.org` both appeared as `olp:tasks.org:/Buy apples` in the agenda. An edit to that address changed only the root file. An explicitly supplied `olp:sub/tasks.org:/Buy apples` changed the nested file. The agenda alone could not distinguish the two entries.

### Edit records

**Observed** — Each `F(edit:type)` record changes one field of one entry. The rows below are independent tests.

| Type | Old value | New value | Outcome and constraints |
| --- | --- | --- | --- |
| `todo` | `TODO` | `DONE` | Changed the state. A blank line represented an absent state. |
| `heading` | `Review the spec` | `Revise the spec` | Changed the title, excluding the stars, state, priority, and trailing tags. |
| `tags` | `:work:urgent:` | `:home:` | Replaced the tags directly attached to the heading. Preserve the old tag order. |
| `priority` | `A` | `B` | Omit the brackets and `#`. Using `[#A]` as the old value failed. For a heading with no explicit priority, use a blank line for the old value. Leave out the display default. |
| `body` | Original section including properties | Updated section | **Omitting the property drawer from the new value deleted the original ID.** Verify the full range, including planning lines and properties. |

**Recommendations based on the tests**

- Emit the exact English headings `** Old value`, `** New value`, and `** End of edit` in the order shown in the [record example](#records-in-mobileorgorg). For an absent TODO state or tag list, put one blank line immediately after the corresponding heading. Translating the value headings into Japanese caused a failure. Omitting the new value section cleared a TODO state. Some edits took effect without the end marker, so never publish a partial record.
- Take the old value from the source copy available when editing began. For consecutive edits to the same field, use the preceding result as the next old value. If the result is unpredictable, hold later edits until the next download.
- Take old tags from the original heading. Adding [inherited tags](https://orgmode.org/manual/Tag-Inheritance.html), separating tags with spaces, or reordering `:work:urgent:` to `:urgent:work:` each caused a conflict.
- Account for the effect of `F()` on tags. Sending a tag edit with the pre-flag tag list after a flag caused a conflict. Sending the tag edit before the flag allowed both to succeed. When the same ID received two flags, only the last note survived.
- Protect both capture titles and bodies against unintended events. Emacs interpreted a nested `** F() [[id:test-01][Review the spec]]` and a lowercase `** f()` followed by a link as flags. See section 7.

### Conflicts and retries

The default value of `org-mobile-force-mobile-change` is `nil`. The tests below targeted the same ID. Conflict handling depends on the field's current, old, and new values. A file checksum alone cannot predict the result. **When the current value already matched the new value, all four tested field types accepted a mismatched old value without reporting an error.**

| Input or condition | Original and inbox after pull |
| --- | --- |
| Edit only the prose on the desktop and send `TODO → DONE` from the device. | Emacs preserved the new prose and changed the state to DONE. |
| Current state TODO, request `WAIT → DONE`. | The state stayed TODO. The inbox recorded the expected WAIT and actual TODO. |
| Current state TODO, request `WAIT → TODO`. | The state stayed TODO with zero errors. The same held for heading, tags, and priority when the requested new value matched the current one. |
| Send `TODO → WAIT` followed by `WAIT → DONE` in the same batch. | Emacs applied both edits in order, ending at DONE. |
| Send `TODO → WAIT` followed by `TODO → DONE`. | The state stayed WAIT. Only the second edit conflicted. |
| Send a capture, an edit with a stale old value, a valid priority edit, and a valid TODO edit together. | The later edits succeeded. The inbox retained the capture and the error. The summary was `1 new, 3 edits, 0 flags, 1 errors`. |
| Send two copies of the same capture in each of two uploads. | The inbox contained four captures. Emacs did not deduplicate them. |
| Send `TODO → DONE` twice for an ordinary task. | The task ended at DONE with zero errors. |
| Send the same completion twice for `SCHEDULED: <2026-12-20 Sun +1d>`. | The date advanced to December 22 and the state returned to TODO with zero errors. See [Repeated tasks](https://orgmode.org/manual/Repeated-tasks.html). |

**Observed forced changes** — Four edits to the TODO state, heading, tags, and priority each supplied an old value different from the original. See the [variable documentation](https://orgmode.org/worg/doc.html).

| `org-mobile-force-mobile-change` | Changes applied | Errors |
| --- | --- | --- |
| `nil` | None | 4 |
| `'(todo)` | TODO state only | 3 |
| `'(heading priority tags)` | Heading, priority, and tags | 1 |
| `t` | All four fields | 0 |

Even with forced changes, missing IDs and undefined TODO states caused errors. Emacs added `#+LAST_MOBILE_CHANGE:` to the original even when a conflict prevented the TODO edit. Neither an updated timestamp nor an empty staged file proves that an individual edit succeeded.

## 7. Android client compatibility requirements

### Release compatibility contract

Compare each update with behavior supported by the previous release. The proposed features below enter this contract when shipped. Treat these changes as breaking under the [app versioning rules](../../AGENTS.md#app-versioning).

- **Emacs interoperability** — Dropping support for a staging format or producing records in `mobileorg.org` that previously supported Emacs setups cannot import.
- **Sync behavior** — Removing a supported sync method, requiring users to recreate their settings, or making an existing action upload data that previously stayed local.
- **Local data** — Requiring manual migration to keep drafts or pending edits. An automatic migration that preserves data, destinations, and upload states is compatible.
- **Android support** — Raising `minSdk` and excluding previously supported devices.

Every update must preserve unsent work and records with an unknown upload outcome. If migration fails, retain the original data for recovery and pause uploads. Never automatically resend a record whose outcome is unknown.

### Acceptance criteria by feature

The middle column summarizes the expectations in [Org Mobile](https://orgmode.org/manual/Org-Mobile.html) and [Pushing to the mobile application](https://orgmode.org/manual/Pushing-to-the-mobile-application.html). The last column proposes acceptance criteria for this project's first release based on the tests. These criteria are specific to this project.

| Feature | Manual requirements and expectations | Proposed acceptance criteria for the first release |
| --- | --- | --- |
| Download | Read the index first and use checksums to fetch changes. | Support a configurable index path. Preserve relative paths, distinguishing identical filenames in separate directories, Japanese characters, and spaces. Handle missing checksum data and mixed digest lengths without losing data. |
| Offline reading | Show source copies and generated agendas. | Preserve view order and hierarchy, and separate display annotations from content. Distinguish repeated views of a single ID from duplicate source IDs. Support setups without agendas. |
| Capture | Append level-one entries to `mobileorg.org`. | Preserve existing contents and supply a missing final newline when necessary. Handle empty, LF-only, and populated files. Keep a local record through transfer failures. |
| TODO and tag edits | File-specific settings are encouraged. Clients must understand the state sets and exclusive groups from global settings. | Handle multiple sequences, sequences without separators, and mutually exclusive tags. Validate choices against the target file and retain the original field value. |
| Flags and edits | Reference an existing entry and record a request. | Allow changes only when the target ID occurs exactly once across all downloaded source copies. Explain why entries with missing, duplicate, unresolved, or OLP-only references and headings on the first line are read-only. The client cannot detect duplicates outside the snapshot or determine whether Emacs can resolve an ID. |
| Encryption | When enabled, Emacs and the app must use the same password. | Start with plaintext UTF-8. Block appends when encountering unsupported encryption or unknown formats. |

### Recommended rules for building outgoing records

1. **Check the destination.** Identify a sync destination by the staging root, account, and index path. Recheck the index before uploading. Stop if the destination changed, names collide, a read failed, or the format is unsupported. Before sending flags or edits, run the incremental download in section 5. Hold the change for review if the ID is no longer unique, the target disappeared, or the field being edited changed.
2. **Build each record.** Start a capture with one star, one ASCII space, and a nonempty single-line title. Optional body text begins on the next line. A flag consists of `* F() [[id:test-01][Review the spec]]` and an optional note. Emit one edit per field using the format in section 3. Use `Item` as the link description if the title contains a line break or square bracket. For the first release, require the entire outgoing ID to match `[A-Za-z0-9._-]+` and preserve case. This restriction applies only to the client. Org IDs can have a broader syntax.
3. **Validate input.** Reject CR and LF in titles and other single-line fields. Return a capture to drafts if its title starts with `F(` or `f(` after leading whitespace is removed. Also hold a capture or flag if a line in the body or note starts with one or more stars followed by whitespace. Normalize new body text to LF and end each record with LF. Preserve any existing `FLAGGED` tag during ordinary tag edits.
4. **Append safely.** Read the latest `mobileorg.org` and preserve its existing bytes. Accept zero-byte files, whitespace-only files, and recognized UTF-8 records. If the existing contents are nonempty and lack a trailing LF, insert one LF at the boundary. Append new UTF-8 records in order without a BOM. Defer the upload on a UTF-8 decoding error, an unknown record, or an edit missing its old value, new value, or end heading.

### Recommended storage and retry behavior

- Persist the last successful download and locally created changes separately. For each change, store the destination, a unique local identifier, target, old value, new value, and upload state. Overlay pending changes when displaying the snapshot. Keep drafts through failed downloads and process restarts.
- Persist **Uploading** before starting a write. A failure before the write starts leaves the record **Unsent**. Mark a confirmed write **Written to staging**. Use **Outcome unknown** if the response is lost or the process restarts while a record is still marked **Uploading**. Import conflicts remain possible even when the staged file is empty. Neither the manual nor the tests established a per-record acknowledgment of successful application.
- Keep the first old value when correcting a simple unsent edit to the same field. Show a comparison if a later download changes the target value. Preserve the sequence of operations when order matters, such as completing a repeating task that advances its schedule.
- If connectivity fails after a write, compare the saved contents from before the write, the intended result, and a fresh download. Emacs may already have imported the records. If the outcome is unclear, retain the history for review and disable automatic retries.
- Serialize uploads and downloads per destination. [WorkManager unique work](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work) is an option for background jobs. Coordinating writes with other devices and Emacs requires additional measures.
- Validate each complete record on the device before uploading. Emacs can process incomplete edits if it reads a file during an append. Based on the [additional tests](org-mobile-verification.md#additional-cases), defer body edits, date and time edits, and priority removal in the first release. Offer a flag with a review note when appropriate.

### Recommended storage options

| Transport | Implementation guidance |
| --- | --- |
| Synced folder | Use `ACTION_OPEN_DOCUMENT_TREE` from the [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files) and retain the granted permissions with `takePersistableUriPermission`. Use read-only mode without write permission. Ask the user to select the folder again if access expires. A separate mechanism must transfer files between the device and desktop. |
| WebDAV over HTTPS | Issue a GET for each path. For an existing capture file, send a PUT with `If-Match` using the strong ETag returned with the latest contents. Avoid overwriting if the ETag is weak or missing, or the server lacks conditional updates. For creation, use `If-None-Match: *` only after confirming the target is absent. See [HTTP conditional requests](https://www.rfc-editor.org/rfc/rfc9110.html#section-13.1). |

On HTTP 412, keep local changes unsent and discard only the combined payload built from the stale file. Rebuild it from the latest contents on retry. Never interpret an authentication failure, permission error, or interrupted download as an empty file. If an earlier PUT has an unknown outcome, follow the [retry guidance](#recommended-storage-and-retry-behavior) first.

[ContentResolver write modes](https://developer.android.com/reference/android/content/ContentResolver#openOutputStream(android.net.Uri,%20java.lang.String)) vary by provider. Use read-only mode if append or replacement behavior cannot be verified. In the [concurrent write simulation](org-mobile-verification.md#simulating-concurrent-writes), unconditional replacement based on a stale copy lost or duplicated captures. Even conditional PUT cannot prevent every race between Emacs reading and clearing the file. For initial deployments, avoid overlapping device uploads, Emacs pushes and pulls, and uploads from other devices. Allow external sync to finish between operations.

### Input handling and encryption

- **Recommendation** — Restrict staged paths to the selected root. Reject absolute paths, parent directory traversal, and references to external hosts. Do not automatically fetch links in body text or execute [shell or elisp links](https://orgmode.org/manual/External-Links.html).
- **Manual** — Encryption requires OpenSSL on the Emacs side and the same password on both sides. Filenames remain visible. The body of the [staging area instructions](https://orgmode.org/manual/Setting-up-the-staging-area.html) says to set the password in `org-mobile-use-encryption`, while the footnote refers to `org-mobile-encryption-password`.
- **Public settings and observations** — The [variable reference](https://orgmode.org/worg/doc.html) identifies `org-mobile-use-encryption` as the switch and `org-mobile-encryption-password` as the AES-256 password. With the switch set to `t` and a test password configured, push encrypted the index and `mobileorg.org` as well as the other Org files. `checksums.dat` remained plaintext. Android encryption compatibility remains untested.

### Recommended test sequence

| Stage | Checks |
| --- | --- |
| 1. Reading | Parse the index, multiple TODO sequences, paths containing spaces and Japanese characters, and mixed checksum formats. Navigate from an agenda entry with a unique ID to its staged source copy. Open the previous snapshot offline. |
| 2. Capture | Retain drafts through restarts. Preserve existing staged records. Verify each capture appears exactly once in the inbox after pull. Avoid duplicate uploads after connection loss. |
| 3. Flags and edits | Round-trip an ID-based flag and TODO edit. Test stale old values, missing IDs, duplicate IDs, and the same item in multiple views. Then check tags, priorities, and heading edits. |
| 4. Broader compatibility | Test multiple Org versions, outline paths, body and date edits, encryption, and conflicts between devices separately. |

Use JUnit 4 for pure Kotlin tests of parsing and record generation. Use AndroidJUnit4 for folder selection, permissions, and display after restart. The empirical results here cover local file exchange with Emacs. Android devices, sync providers, and WebDAV servers have yet to be tested.
