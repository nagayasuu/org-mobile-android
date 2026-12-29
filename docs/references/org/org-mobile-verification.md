# Verifying Org Mobile sync in Emacs

These tests reproduce the [Org Mobile protocol examples](org-mobile.md) on Linux with GNU Emacs 31.1, Org 9.8.7, and UTF-8. Local appends simulate Android uploads. No device or server is required. Results apply to these inputs and versions. They do not establish underlying causes or guarantee behavior on other versions.

## Round trip

Run the entire block in Bash with Emacs and a checksum utility. These tests used `shasum`. The subshell uses a temporary `HOME` to isolate your Emacs settings and Org files. The first output line gives the workspace path. Files remain there after the run.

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

Compare `first-push/`, the submission in `sent.org`, and `stage/` after the second push. Agenda dates and generated IDs may vary. The observed pull summary was `1 new, 1 edits, 1 flags, 0 errors`. Batch mode uses an explicit `org-save-all-org-buffers` call to save changes to disk.

## Checksums, conflicts, and retries

Run this block separately in Bash on Linux with Emacs, GNU sed, `shasum`, `md5sum`, and `sha256sum`. If another Org version fails a check, inspect the workspace printed at startup.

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

Expect one conflict on the first pull and two advances of the repeating task on the second.

### Observed checksum behavior

The tests varied `org-mobile-checksum-binary` and compared the results with checksums calculated independently from the staged files. The table covers plaintext UTF-8 with LF line endings.

| Configured command | Full digest of the initial `tasks.org` | Source copy in `checksums.dat` | Index, agenda, and `mobileorg.org` |
| --- | --- | --- | --- |
| `shasum` (default in this environment) | `b7888848fa67f82a7674b108bb505ff4149ed625` | All 40 hexadecimal digits of SHA-1 | All 32 hexadecimal digits of MD5 |
| `md5sum` | `dfef0b2124a090833611b82332bbe7fe` | All 32 digits of MD5 | All 32 digits of MD5 |
| `sha256sum` | `c51fc51e2ba20a3ece1737d25cfd08aabb69d496512c3b456f408e03191d13aa` | **First 40 digits** of SHA-256 | All 32 digits of MD5 |

With `org-mobile-checksum-binary` set to `nil`, the first push stopped with a missing checksum command error before Emacs generated the index or the checksum file.

Source digests matched the raw bytes for empty files, a UTF-8 byte order mark (BOM), CRLF endings, and a missing final newline. Changing the BOM or line endings before verification changes the digest. [Encrypted files](org-mobile.md#7-encryption) require separate treatment.

## Index entries and edit targets

Run this Bash test independently. It uses separate Emacs processes for push and pull. The final step deliberately overwrites a test capture in the temporary directory.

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
| First push | `first-push/index.org` lists global and local TODO sequences. The exclusive tags `east` and `west` lose their grouping braces. |
| First pull | **Expect two errors.** `DONE` is invalid in `tasks.org`. Emacs cannot locate the entry in `extra.org` despite its ID appearing in the agenda. |
| Second pull | The changes to `OK` and `DONE` succeed. Earlier errors remain in the inbox. |
| After changing views | `stale-view/` has current source copies. The old agenda and index link remain. The agenda checksum row is missing. |
| After the name collision | The staged `mobileorg.org` matches the source of that name. The pending capture is gone. |

## Additional cases

Start each case in a fresh [round trip](#round-trip) workspace. Adapt the inputs and replace the assertions as indicated. After pull, compare the original file, inbox, and staged `mobileorg.org`.

| Test input or setup | Observed result on Org 9.8.7 |
| --- | --- |
| Send `OPEN → DONE` for a task currently in `TODO`. | The state stayed `TODO`. An inbox error identified the expected and actual states. |
| Request the current value. Test `WAIT → TODO`, `old → Review the spec`, `:home: → :work:urgent:`, and `B → A` separately. | State, heading, tags, and priority stayed unchanged. Each test reported zero errors despite the incorrect old value. |
| Change `tags` from `:work:urgent:` to `:work:home:other:`. | Emacs applied both exclusive tags `work` and `home` and the unlisted tag `other`. |
| Address a TODO edit to `id:missing`. | The inbox contained `BAD REFERENCE`. Emacs emptied the staged file despite the failure. |
| Remove the title and parent heading. Put `* TODO [#A] Review the spec :work:urgent:` on line 1. Reset before testing each action. | A TODO edit and a flag each left `Before first headline` in the inbox. A heading edit reported zero errors but had no effect. All three actions succeeded with a title line above the heading. Resetting matters because Emacs can insert `#+LAST_MOBILE_CHANGE:` above the heading. |
| Remove the ID, set `org-mobile-force-id-on-agenda-items` to `nil`, and push. | A TODO edit to `olp:tasks.org:Work/Review the spec` succeeded. For the nested file, the agenda emitted `olp:café list.org:/Buy apples`. Emacs could not find that heading. |
| Use a blank line for an absent TODO state or tag list. | Adding and clearing each field worked. |

### Body and date edits

| Test input or setup | Observed result on Org 9.8.7 |
| --- | --- |
| Keep the source property drawer. Send only prose as the old `body`. | Emacs reported a body conflict. |
| Insert `-f org-id-update-id-locations` immediately before `-f org-mobile-pull`. Use the four lines from `:PROPERTIES:` through `Check the acceptance criteria.` as the old `body`. Send only prose as the new value. | The ID and property drawer disappeared. In one run without prior ID registration, the same input interrupted pull with `Invalid search bound`. |
| Add a schedule and child heading to the source. Register the ID before pull. Include the `SCHEDULED` line and property drawer in both `body` values. | Emacs updated the prose and preserved the schedule, ID, and child heading. |
| Send `F(edit:scheduled)`, `F(edit:deadline)`, or an unknown edit type. | Emacs counted the edits and reported zero errors. The fields stayed unchanged. Check the file as well as the summary. |

### Priorities

| Test input or setup | Observed result on Org 9.8.7 |
| --- | --- |
| Change a blank priority to `A`. | Emacs added the priority. |
| Clear `A` with a blank line or a single space. | Both attempts timed out after six seconds. |
| Retry the blank line with `--eval '(setq unread-command-events (list 32))'` before pull. | Emacs prompted for a choice. The simulated space key cleared the priority. Unattended [priority removal](https://orgmode.org/manual/Priorities.html) remains unreliable. |
| Set `org-priority-highest`, `org-priority-lowest`, and `org-priority-default` to 1, 4, and 2. Send `1 → 2`. | Emacs changed `[#1]` to `[#2]`. |

### Record formatting and flags

| Test input or setup | Observed result on Org 9.8.7 |
| --- | --- |
| Send a TODO edit to `id:test-01` using CRLF or omit the final newline. | Both edits worked. For captures, Emacs converted CRLF to LF in the inbox and added a missing final newline. |
| Include a normal child heading in a capture. Separately, include a flag as a child heading. | Ordinary children and grandchildren stayed in the capture. Emacs removed `** F() [[id:test-01][Review the spec]]` and flagged the source entry. Lowercase `f()` had the same effect. |
| Send two flags for one item with notes A then B. | Only B remained in `THEFLAGGINGNOTE`. Multiline notes used literal `\n` for line breaks. |
| Send only a heading. Compare one-character titles (`* A` or U+4E00) with two-character titles (`* AB` or U+30E1 U+30E2). | Both short titles reached the inbox with `0 new`. Both longer titles produced `1 new`. |

### Index path

Create `stage/dir/` and set `org-mobile-index-file` to `"dir/start.org"`. The index linked to `file:tasks.org`. The copy was at `stage/tasks.org`. The checksum list contained `dir/start.org` and `tasks.org`.

### Forced changes and ambiguous references

#### Forced changes

Use `test-01` from the round trip. Restore the original before each run and send these edits in order.

| Field | Change |
| --- | --- |
| `todo` | `WAIT → DONE` |
| `heading` | `Old name → Updated` |
| `tags` | `:home: → :work:` |
| `priority` | `C → B` |

Insert a setting such as `--eval "(setq org-mobile-force-mobile-change '(todo))"` just before `-f org-mobile-pull`. Compare results with the [forced changes table](org-mobile.md#forced-changes).

#### Duplicate IDs

Duplicate the entire `** TODO` entry in the same file, including its properties. Change only the second title to `Duplicate`. A TODO edit to `[[id:test-01][Duplicate]]` changed only the first entry to `DONE`.

#### Identical outline paths

Set `org-mobile-force-id-on-agenda-items` to `nil`. Give `tasks.org` and `sub/tasks.org` each a title line and `* TODO Buy apples`. Push both files.

The agenda listed `olp:tasks.org:/Buy apples` twice. An edit to that address changed the root file. An edit to `olp:sub/tasks.org:/Buy apples` changed the nested file.

### Simulating concurrent writes

Each simulated client read `mobileorg.org`, appended to its own copy, and unconditionally replaced the entire file. These local tests controlled the order of operations without WebDAV or Android hardware.

| Sequence of operations | Inbox after pull |
| --- | --- |
| After push, both clients read the same file. One appends `* First` and the other appends `* Second`. Write the copies in that order, then pull. | Only `Second` remained. The second write erased the first. |
| Write `* First`. Let the client read it, then pull in Emacs. Append `* Second` to the stale copy, write it back, and pull again. | Emacs imported the original twice. The inbox contained `First`, `First`, `Second` in that order. |
