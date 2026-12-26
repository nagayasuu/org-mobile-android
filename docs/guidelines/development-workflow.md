# Development workflow

## Before editing

Identify the behavior the task changes. For Org Mobile features, select the relevant [acceptance criteria](../product-specs/android-client.md#acceptance-criteria-by-feature) and check the [protocol](../references/org/org-mobile.md) and [Emacs examples](../references/org/org-mobile-verification.md) for edge cases.

Review callers, dependencies and the [package dependency table](architecture.md#package-dependencies). Choose the [test environment](testing.md#where-to-test) that can observe the result.

## Implement and verify

1. For features and fixes, follow the [TDD cycle](testing.md#test-driven-development). Before refactoring existing behavior, cover gaps with passing tests.
2. For persistence and sync, exercise [interruption and recovery](testing.md#compatibility-and-recovery-scenarios). Check what survives a restart and whether retrying could duplicate a write.
3. Run the [required checks](../../AGENTS.md#static-analysis) using the [Gradle commands](../../AGENTS.md#build-run-and-check). Resolve findings and report any checks that could not run and why.
4. Review the diff against the acceptance criteria. Apply the [versioning and changelog rules](../../AGENTS.md#app-versioning) for user-visible changes.

## Commits and pull requests

Use short, imperative commit subjects. Recent merged commits include a PR number, as in `Initialize Android project (#1)`.

The repository has no PR template. A useful PR description explains what changed and why, links related issues, and lists the checks you ran. Include screenshots for visible UI changes.

After a pull request is merged, delete its working branch from the remote and
the local repository.
