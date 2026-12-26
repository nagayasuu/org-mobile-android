# Development workflow

## Before editing

1. Identify the behavior to change and the behavior to preserve.
2. For Org Mobile features, select the [acceptance criteria](../product-specs/android-client.md#acceptance-criteria-by-feature). Check the [protocol](../references/org/org-mobile.md) and [Emacs examples](../references/org/org-mobile-verification.md) for edge cases.
3. Review callers, dependencies, and the [package dependency table](architecture.md#package-dependencies).
4. Choose a [test environment](testing.md#where-to-test) where you can observe the result.

## Implement and verify

Apply every row that matches the change.

| Change | Before implementation | Verification |
| --- | --- | --- |
| Feature or bug fix | Write a test and confirm it fails for the expected reason. | Complete the [TDD cycle](testing.md#test-driven-development). |
| Refactoring | Cover any untested behavior that must stay the same. Confirm the tests pass. | Keep tests passing. Run `./gradlew :app:detekt` and resolve findings before finishing each refactoring. |
| Persistence or sync | Identify where each operation can be interrupted. | [Interrupt the operation](testing.md#compatibility-and-recovery-scenarios). Verify recovery after restart and check for duplicate writes on retry. |

Before completing implementation, run the [required checks](../../AGENTS.md#required-checks) with the [Gradle commands](../../AGENTS.md#build-run-and-check). Resolve findings and report which checks could not run and why.

Review the diff against the acceptance criteria. For user-visible changes, apply the [versioning and changelog rules](../../AGENTS.md#app-versioning).

## Commits and pull requests

Use short, imperative commit subjects such as `Initialize Android project`. Recent merges on `main` include the PR number, as in `Initialize Android project (#1)`.

The repository has no PR template. A useful PR description explains what changed and why, links related issues, and lists the checks you ran. Include screenshots for visible UI changes.

After the PR merges, delete its working branch locally and remotely.
