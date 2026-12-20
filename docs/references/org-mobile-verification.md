# Verifying Org Mobile sync in Emacs

These tests reproduce the file formats and pull results in the [Org Mobile protocol guide](org-mobile.md). They ran on Linux with GNU Emacs 31.1, Org 9.8.7, and UTF-8. Appending test records to a local staging file simulates the Android client. The tests require neither an Android device nor a server.

## Round trip

Run the entire block in Bash with Emacs and a checksum utility installed. The test environment used `shasum`. The subshell sets `HOME` to a temporary directory so the test runs independently of your Emacs settings and Org files. The first line of output gives the path to the test files, which remain available after the run.

```bash
(
    set -eu
    work=$(mktemp -d)
    cd "$work"
    export HOME="$PWD"
    printf 'Workspace %s\n' "$HOME"
    mkdir -p .emacs.d org/notes stage
    cat > setup.el <<'ELISP'
;; -*- lexical-binding: t; -*-
(require 'org-mobile)
(message "Emacs %s / Org %s" emacs-version (org-version))
(setq org-directory (expand-file-name "~/org/")
      org-agenda-files (list (expand-file-name "~/org/tasks.org"))
      org-mobile-files (list 'org-agenda-files
                             (expand-file-name "~/org/notes/café list.org"))
      org-mobile-directory (expand-file-name "~/stage/")
      org-mobile-inbox-for-pull (expand-file-name "~/org/inbox.org")
      org-mobile-agendas 'default
      org-todo-keywords '((sequence "TODO(t)" "WAIT(w)" "|" "DONE(d)"))
      org-tag-alist '((:startgroup) ("home") ("work") (:endgroup) ("urgent"))
      org-tag-persistent-alist '(("phone")))
ELISP
    cat > org/tasks.org <<'ORG'
#+TITLE: Development plan
* Work
** TODO [#A] Review the spec :work:urgent:
:PROPERTIES:
:ID: test-01
:END:
Check the acceptance criteria.
ORG
    cat > 'org/notes/café list.org' <<'ORG'
#+TODO: ASK | OK
* ASK Buy apples
ORG

    emacs -Q --batch -l setup.el -f org-mobile-push
    cp -R stage first-push
    cat stage/index.org stage/checksums.dat stage/agendas.org
    grep -Fq ':ORIGINAL_ID: test-01' stage/agendas.org
    test -f 'stage/notes/café list.org'

    cat >> stage/mobileorg.org <<'ORG'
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
ORG
    cp stage/mobileorg.org sent.org
    emacs -Q --batch -l setup.el -f org-mobile-pull -f org-save-all-org-buffers
    cat org/inbox.org org/tasks.org
    test -f stage/mobileorg.org
    test ! -s stage/mobileorg.org
    grep -Fq '* TODO Print handouts :phone:' org/inbox.org
    test "$(grep -c '^\* ' org/inbox.org)" = 1
    grep -Fq '** DONE [#A] Review the spec' org/tasks.org
    grep -Fq ':FLAGGED:' org/tasks.org
    grep -Fq 'Check with the owner.' org/tasks.org
    cmp first-push/tasks.org stage/tasks.org

    emacs -Q --batch -l setup.el -f org-mobile-push
    grep -Fq '** DONE [#A] Review the spec' stage/tasks.org
    printf 'Round trip passed\n'
)
```

Inspect `first-push/` for the initial files, `sent.org` for the client's submission, and `stage/` for the files after the second push. Agenda dates and generated IDs can vary between runs. The observed pull summary was `1 new, 1 edits, 1 flags, 0 errors`. The test calls `org-save-all-org-buffers` explicitly to write the changes to disk in batch mode.

## Checksums, conflicts, and retries

Run this test independently in Bash on Linux with Emacs, GNU sed, `shasum`, `md5sum`, and `sha256sum`. The assertions reflect observations on Org 9.8.7. If a check fails on another version, inspect the files in the directory printed at startup.

```bash
(
    set -eu
    work=$(mktemp -d)
    cd "$work"
    export HOME="$PWD"
    printf 'Workspace %s\n' "$HOME"
    mkdir -p .emacs.d org stage
    cat > setup.el <<'ELISP'
;; -*- lexical-binding: t; -*-
(require 'org-mobile)
(message "Emacs %s / Org %s" emacs-version (org-version))
(setq org-directory (expand-file-name "~/org/")
      org-agenda-files (list (expand-file-name "~/org/tasks.org"))
      org-mobile-directory (expand-file-name "~/stage/")
      org-mobile-inbox-for-pull (expand-file-name "~/org/inbox.org")
      org-mobile-agendas '("t")
      org-todo-keywords '((sequence "TODO" "WAIT" "|" "DONE")))
ELISP
    cat > org/tasks.org <<'ORG'
#+TITLE: Plan
* Work
** TODO [#A] Review the spec :work:urgent:
:PROPERTIES:
:ID: test-01
:END:
Task details.
ORG
    for program in shasum md5sum sha256sum; do
        emacs -Q --batch -l setup.el \
            --eval "(setq org-mobile-checksum-binary (executable-find \"$program\"))" \
            -f org-mobile-push
        cp stage/checksums.dat "$program.dat"
        expected=$("$program" stage/tasks.org | cut -d ' ' -f 1)
        grep -Fx "${expected:0:40}  tasks.org" "$program.dat"
        for file in index.org agendas.org mobileorg.org; do
            expected=$(md5sum "stage/$file" | cut -d ' ' -f 1)
            grep -Fx "$expected  $file" "$program.dat"
        done
    done

    # Push with a pending capture. Only the first edit should conflict on pull.
    printf '* New note\n' > stage/mobileorg.org
    emacs -Q --batch -l setup.el -f org-mobile-push
    grep -Fxq '* New note' stage/mobileorg.org
    cp stage/checksums.dat before.dat
    todo_edit() {
        printf '* F(edit:todo) [[id:test-01][Review the spec]]\n** Old value\n%s\n** New value\n%s\n** End of edit\n' "$1" "$2"
    }
    todo_edit WAIT DONE >> stage/mobileorg.org
    todo_edit TODO DONE >> stage/mobileorg.org
    cmp before.dat stage/checksums.dat
    emacs -Q --batch -l setup.el -f org-mobile-pull -f org-save-all-org-buffers
    grep -Fq '** DONE' org/tasks.org
    grep -Fq '** TODO' stage/tasks.org
    grep -Fq 'F(edit:todo)' org/inbox.org
    test -f stage/mobileorg.org
    test ! -s stage/mobileorg.org
    grep -Fxq 'd41d8cd98f00b204e9800998ecf8427e  mobileorg.org' stage/checksums.dat
    grep -v '  mobileorg.org$' before.dat > other-before.dat
    grep -v '  mobileorg.org$' stage/checksums.dat > other-after.dat
    cmp other-before.dat other-after.dat

    # Resend the capture and complete a repeating task twice.
    sed -e 's/\*\* DONE/** TODO/' \
        -e '/^:PROPERTIES:/i SCHEDULED: <2026-12-20 Sun +1d>' \
        org/tasks.org > updated.org
    cp updated.org org/tasks.org
    emacs -Q --batch -l setup.el -f org-mobile-push
    printf '* New note\n' >> stage/mobileorg.org
    todo_edit TODO DONE >> stage/mobileorg.org
    todo_edit TODO DONE >> stage/mobileorg.org
    emacs -Q --batch -l setup.el -f org-mobile-pull -f org-save-all-org-buffers
    test "$(grep -Fxc '* New note' org/inbox.org)" = 2
    grep -Fq 'SCHEDULED: <2026-12-22' org/tasks.org
    grep -Fq '** TODO' org/tasks.org
    printf 'Checksum, conflict, and retry tests passed\n'
)
```

The first pull should report one conflict. The second should advance the repeating task twice. The table shows the checksums of the initial `tasks.org` before either pull. Only the `sha256sum` result was truncated in `checksums.dat`.

| Command | Full digest of the original file | Portion in `checksums.dat` |
| --- | --- | --- |
| `shasum` | `b7888848fa67f82a7674b108bb505ff4149ed625` | All 40 digits |
| `md5sum` | `dfef0b2124a090833611b82332bbe7fe` | All 32 digits |
| `sha256sum` | `c51fc51e2ba20a3ece1737d25cfd08aabb69d496512c3b456f408e03191d13aa` | First 40 digits |

## Index entries and edit targets

This independent Bash test runs push and pull in separate Emacs processes. The final step deliberately overwrites a test capture in the temporary directory.

```bash
(
    set -eu
    work=$(mktemp -d)
    cd "$work"
    export HOME="$PWD"
    printf 'Workspace %s\n' "$HOME"
    mkdir -p .emacs.d org stage
    cat > setup.el <<'ELISP'
;; -*- lexical-binding: t; -*-
(require 'org-mobile)
(message "Emacs %s / Org %s" emacs-version (org-version))
(setq org-directory (expand-file-name "~/org/")
      org-agenda-files (list (expand-file-name "~/org/tasks.org"))
      org-mobile-files (list 'org-agenda-files (expand-file-name "~/org/extra.org"))
      org-mobile-directory (expand-file-name "~/stage/")
      org-mobile-inbox-for-pull (expand-file-name "~/org/inbox.org")
      org-mobile-agendas '("t")
      org-todo-keywords '((sequence "TODO" "WAIT" "|" "DONE"))
      org-tag-alist '((:startgroup) ("home") ("work") (:endgroup)))
ELISP
    cat > org/tasks.org <<'ORG'
#+TODO: ASK(a) | OK(k)
#+TAGS: { east west }
* ASK Review the spec
:PROPERTIES:
:ID: local-01
:END:
ORG
    cat > org/extra.org <<'ORG'
#+TITLE: Extra
* TODO Go shopping
:PROPERTIES:
:ID: extra-01
:END:
ORG
    emacs -Q --batch -l setup.el -f org-mobile-push
    cp -R stage first-push
    grep -Fx '#+TODO: TODO WAIT | DONE' stage/index.org
    grep -Fx '#+TODO: ASK | OK' stage/index.org
    grep -Fx '#+TAGS: { home work } east west' stage/index.org
    grep -F ':ORIGINAL_ID: extra-01' stage/agendas.org

    write_todo_edit() {
        printf '* F(edit:todo) [[id:%s][Item]]\n** Old value\n%s\n** New value\n%s\n** End of edit\n' "$1" "$2" "$3"
    }
    write_todo_edit local-01 ASK DONE >> stage/mobileorg.org
    write_todo_edit extra-01 TODO DONE >> stage/mobileorg.org
    emacs -Q --batch -l setup.el -f org-mobile-pull -f org-save-all-org-buffers
    grep -F 'not valid in this file' org/inbox.org
    grep -F 'BAD REFERENCE' org/inbox.org
    grep -Fxq '* ASK Review the spec' org/tasks.org
    grep -Fxq '* TODO Go shopping' org/extra.org
    test -f stage/mobileorg.org
    test ! -s stage/mobileorg.org

    # Use the local TODO state and include the extra file in ID searches.
    cp org/inbox.org errors.org
    write_todo_edit local-01 ASK OK >> stage/mobileorg.org
    write_todo_edit extra-01 TODO DONE >> stage/mobileorg.org
    emacs -Q --batch -l setup.el \
        --eval '(setq org-id-extra-files (list (expand-file-name "~/org/extra.org")))' \
        -f org-mobile-pull -f org-save-all-org-buffers
    grep -Fxq '* OK Review the spec' org/tasks.org
    grep -Fxq '* DONE Go shopping' org/extra.org
    cmp errors.org org/inbox.org

    # Push again with no agenda views configured.
    emacs -Q --batch -l setup.el \
        --eval "(setq org-mobile-agendas 'custom org-agenda-custom-commands nil)" \
        -f org-mobile-push
    grep -Fxq '* OK Review the spec' stage/tasks.org
    grep -Fxq '* DONE Go shopping' stage/extra.org
    cmp first-push/agendas.org stage/agendas.org
    grep -Fq '[[file:agendas.org]' stage/index.org
    test -s stage/checksums.dat
    test "$(grep -c '  agendas\.org$' stage/checksums.dat)" = 0
    cp -R stage stale-view

    # Create a name collision in the temporary staging directory only.
    printf '* Pending note\n' > stage/mobileorg.org
    printf '#+TITLE: Source with a reserved name\n* Completion log\n' > org/mobileorg.org
    emacs -Q --batch -l setup.el \
        --eval '(add-to-list (quote org-mobile-files) (expand-file-name "~/org/mobileorg.org"))' \
        -f org-mobile-push
    cmp org/mobileorg.org stage/mobileorg.org
    grep -Fq '[[file:mobileorg.org]' stage/index.org
    test "$(grep -c '  mobileorg\.org$' stage/checksums.dat)" = 2
    printf 'Index, edit target, and name collision tests passed\n'
)
```

| Step | Expected observations |
| --- | --- |
| First push | `first-push/index.org` lists both global and file-specific TODO sequences. The braces around the file's mutually exclusive tags `east` and `west` disappear in the index. |
| First pull | **Expect two errors.** `DONE` is invalid in `tasks.org`. The ID from `extra.org` appears in the agenda, but Emacs cannot locate the original entry. |
| Second pull | Both changes to `OK` and `DONE` succeed. The earlier errors remain in the inbox. |
| After changing the views | The source copies in `stale-view/` are up to date. The old agenda and its index link remain, but its checksum row is missing. |
| After the name collision | The staged `mobileorg.org` matches the source file with that name. The pending capture is gone. |

## Additional cases

Each row describes a separate test. Start with the [round trip](#round-trip) setup in a fresh workspace each time. Adjust the source files and outgoing records as indicated. After pulling, compare the original file, the inbox, and the staged `mobileorg.org`. Replace the round trip assertions with the checks for each case.

| Test input or setup | Observed result on Org 9.8.7 |
| --- | --- |
| Send a TODO edit with old value `OPEN`, current state `TODO`, and new value `DONE`. | The state stayed `TODO`. An inbox error identified the expected and actual states. |
| Set the new value to the current value. Send one of `WAIT → TODO`, `old → Review the spec`, `:home: → :work:urgent:`, or `B → A` per run. | The state, heading, tags, and priority each stayed unchanged. All tests reported zero errors despite the mismatched old value. |
| Change `tags` from `:work:urgent:` to `:work:home:other:`. | Emacs applied both mutually exclusive tags `work` and `home` and the unlisted tag `other`. |
| Address a TODO edit to `id:missing`. | The inbox contained `BAD REFERENCE`. Emacs emptied the staged file despite the failed edit. |
| Remove the file title and parent heading. Make `* TODO [#A] Review the spec :work:urgent:` the first line. Test a TODO edit, a flag, and a heading edit separately, resetting the file each time. | The TODO edit and flag each left `Before first headline` in the inbox. The heading edit reported zero errors but had no effect. Resetting matters because Emacs can insert `#+LAST_MOBILE_CHANGE:` above the first heading. |
| Remove the ID, set `org-mobile-force-id-on-agenda-items` to `nil`, and push. | A TODO edit addressed to `olp:tasks.org:Work/Review the spec` succeeded. For the file in the subdirectory, the agenda emitted `olp:café list.org:/Buy apples`. Emacs could not find the heading at that address. |
| Keep the property drawer in the source and send only the prose as the old `body` value. | Emacs reported a body conflict. |
| Add `-f org-id-update-id-locations` immediately before `-f org-mobile-pull`. Use the four lines from `:PROPERTIES:` through `Check the acceptance criteria.` as the old `body` and send only prose as the new value. | The ID and property drawer disappeared from the original. In one run without prior ID registration, the same input interrupted the pull with `Invalid search bound`. |
| Include the `SCHEDULED` line and property drawer in both `body` values. | With the ID location registered in advance, Emacs updated the prose and preserved the schedule, ID, and child heading. |
| Send `F(edit:scheduled)`, `F(edit:deadline)`, or an unknown edit type. | Emacs counted the edits, reported zero errors, and left the target fields unchanged. Check the actual file as well as the summary. |
| Use a blank line for an absent TODO state or tag list. | Both adding and clearing each field worked. |
| Change the priority from a blank line to `A` and, separately, from `A` to a blank line. | Adding the priority succeeded. Clearing it timed out after six seconds with either a blank line or a single space. With a blank line and `--eval '(setq unread-command-events (list 32))'` before pull, Emacs prompted for a choice and the simulated space key cleared the priority. Unattended removal remains unreliable. See [Priorities](https://orgmode.org/manual/Priorities.html). |
| Set `org-priority-highest`, `org-priority-lowest`, and `org-priority-default` to 1, 4, and 2 respectively. | Sending `1` and `2` as the old and new `priority` values changed `[#1]` to `[#2]`. |
| Send a TODO edit to `id:test-01` using CRLF or omit the final newline. | Both edits worked. In the test inbox, capture text with CRLF became LF and Emacs added a missing final newline. |
| Include a normal child heading in a capture. In a separate run, include a flag as a child heading. | Ordinary children and grandchildren stayed in the capture. Emacs removed `** F() [[id:test-01][Review the spec]]` from the capture and flagged the source entry. Lowercase `f()` had the same effect. |
| Create `stage/dir/` and set `org-mobile-index-file` to `"dir/start.org"`. | The index linked to `file:tasks.org`. The copy was at `stage/tasks.org`. The checksum file listed `dir/start.org` and `tasks.org`. |
| Send two flags for the same item with notes A and B, in that order. | Only B remained in `THEFLAGGINGNOTE`. For a multiline note, the property represented line breaks as literal `\n` sequences. |
| Send only a heading with a one-character title, either `* A` or a single Japanese character (U+4E00). | Both appeared in the inbox with a count of `0 new`. Two-character titles, `* AB` and the Japanese characters U+30E1 U+30E2, each produced `1 new`. |

### Forced changes and ambiguous references

- **Forced changes** — Use `test-01` from the round trip and send four edits in order. For `todo`, `heading`, `tags`, and `priority`, use `WAIT → DONE`, `Old name → Updated`, `:home: → :work:`, and `C → B` respectively. Restore the original file before each run. Insert a setting such as `--eval "(setq org-mobile-force-mobile-change '(todo))"` just before `-f org-mobile-pull`. Compare the results with [section 6 of the protocol guide](org-mobile.md#6-changes-and-conflicts).
- **Duplicate IDs** — In the same file, duplicate the entire `** TODO` entry, including its properties. Change only the second heading's title to `Duplicate`. Sending a TODO edit to `[[id:test-01][Duplicate]]` changed only the first entry to DONE.
- **Identical outline paths** — Set `org-mobile-force-id-on-agenda-items` to `nil`. Include both `tasks.org` and `sub/tasks.org` in the push. Give each a title line and `* TODO Buy apples`. The agenda contained `olp:tasks.org:/Buy apples` twice. An edit using that address changed the file at the root. Using `olp:sub/tasks.org:/Buy apples` changed the file in the subdirectory.

### Simulating concurrent writes

These local tests controlled the order of reads and writes to `mobileorg.org`. Each simulated client appended to its own copy and unconditionally replaced the entire file. The tests did not use WebDAV or Android hardware.

| Sequence of operations | Inbox after pulling |
| --- | --- |
| After the first push, have two clients read the same file. Append `* First` to the first copy and `* Second` to the second. Write the first copy, write the second copy, then pull. | Only `Second` remained. The second write erased the first. |
| Write `* First`. Let the client read it, then pull in Emacs. Have the client append `* Second` to its stale copy and write it back. Pull again. | The inbox contained `First`, `First`, `Second` in that order. Emacs imported the original capture twice. |

These observations apply to the tested inputs and environment. They do not establish the underlying causes or guarantee behavior across Org versions.
