# 12: Reference Transfer entry and related history

Status: resolved

Blocked by: 01

Approval: the user approved this breakdown and its blocking edges on 2026-11-23, and requested implementation with both AVDs on 2026-12-01.

**What to build:** Users create, inspect/edit, and confirm deletion of Transfers through the adapted amount/From/To/Date flow, with correct paired activity and balances.

## Parked worktree changes

Before implementation, inspect the local Git stash entry labeled `parked Ticket 12 worktree before single-checkout workflow` (`git stash list --format='%gd %gs'`, then `git stash show -p <ref>`). It contains uncommitted work from the removed Ticket 12 worktree; review it before deciding what to restore.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 10, 41, 89, 95; [Implementation Decisions](../spec.md#implementation-decisions) for distinct Transfers, explicit endpoints, amount/date entry, archive restrictions, and no classification fields.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [01: Reference navigation shell and Overview](01-reference-navigation-shell-and-overview.md).

## Observable acceptance criteria

- [x] Transfer money opens reference-style large amount and From Account / To Account / Date controls, configured currency, usable save/cancel/validation, and compatible normal/large-font layouts. Do not add Category, Tags, Note, per-Transfer currency, or Transaction-conversion controls.
- [x] Require positive precise amount and two explicit distinct active endpoints; preserve existing edit/delete confirmations, identity, validation, and read-only archived history behavior.
- [x] Saving/reopening reflects correct endpoint balances and related directional/Account-history rows, with one Overview activity item and no Income/Expense/net/Category/Budget inflation. Preserve the current source/destination membership rules.
- [x] `operateAdaptedSecondaryFlows` and `preserveSelectedMonthFinanceAndTransferRules` cover actual public/displayed amounts and validation. Retain existing Transfer persistence/Backup coverage and capture entry, invalid endpoints, paired activity, and history.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics and UI Automator at Android system boundaries. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference at normal and large font sizes with the agreed adaptations; retain the entry, error, endpoint, paired activity, Account-history, and large-font captures.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in this Answer. Manual TalkBack/Switch Access testing was not claimed.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Keep the previously implemented effort and its evidence unchanged.

## Answer

Transfer entry now uses a full-screen blue reference form with a prominent amount and configured currency, explicit From Account and To Account pickers, a Date picker, numeric keypad, and Save/Cancel actions. Only active Accounts appear in the endpoint pickers. Positive amount, valid date, and distinct endpoints are required. The flow keeps Transfer persistence separate from Income and Expense, and exposes edit and delete through the existing confirmations. Accessible endpoint choices identify the direction and selected Account.

| Acceptance journey | Observed result |
| --- | --- |
| `recordAndEditTransferThroughFullScreenEntry` | Saved and reopened a Transfer with the same identity and endpoints, edited its amount, and confirmed deletion. |
| `transferEntryUsesReferenceAccountAndDatePickers` and `transferEntryRemainsUsableAtLargeFontScale` | Account and calendar pickers support selection/cancellation. The form remains readable at increased font scale and omits Category, Tags, and Note. |
| `operateAdaptedSecondaryFlows` and `preserveSelectedMonthFinanceAndTransferRules` | Positive-amount and distinct-endpoint validation retained the draft. The saved Transfer updated both displayed Account balances and appeared once in Overview activity, with directional Cash and reserve history rows. Transfer amounts did not inflate Income, Expense, net, or Budget totals. |
| Existing Transfer repository and Backup tests | Transfer identity, endpoint validation, persistence, balances, and Backup round-trips remain covered. |

### Verification

- **15/15 JVM tests and 15/15 Python host tests passed.** Android lint, Kotlin formatting, `assembleDebug`, and `assembleDebugAndroidTest` passed in the final Gradle run. [Gradle log](../evidence/12/final-checks/gradle-required-final-pass-3.log); [Python log](../evidence/12/final-checks/python-host-tests-final.log)
- **Both host-driven Overview restart checks passed** on API 29: `emulator-5554` and `emulator-5556`. [5554 evidence](../evidence/12/final-checks/overview-persistence-final-5554/); [5556 evidence](../evidence/12/final-checks/overview-persistence-final-5556/)
- **148/148 unfiltered Android tests passed** on API 29 x86_64: 79 on `emulator-5554` and 69 on `emulator-5556`; zero failures, errors, skips, or duplicate/missing test IDs. [Runner result, logs, and XML reports](../evidence/12/full-android-verified/)
- The integrated Android 10 journey passed on both AVDs. Final UI captures include normal entry, validation, invalid endpoints, paired Overview activity, both Account histories, and large-font entry. [Screenshots](../evidence/12/screenshots/)
- Earlier failures are retained under [baseline-failure evidence](../evidence/12/baseline-failure/): one formatting run exposed ktlint's explicit-`Unit` conflict (resolved with the repository suppression), the first unfiltered suite exposed a stale endpoint label/selection assertion (updated and rerun successfully), and one parallel focused run had an account-creation timeout whose isolated retry and final full suite passed. Native JVM memory-crash files from the initial constrained environment are preserved there as well. No required check remains failing or unavailable.
- The requested parked Ticket 12 stash label was not present when checked.
