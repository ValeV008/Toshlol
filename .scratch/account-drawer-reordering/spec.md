# Account drawer reordering

Status: implementation complete; the required full connected-suite check remains blocked by six unrelated failures reproduced on base commit `395f711`.

## User goal

As a user, I want to arrange Accounts in the shared right drawer so that I can keep them in the order that works for me.

## Scope and behavior

- Reordering is available only in the shared right drawer used from Overview, Expenses, Incomes, and Budgets. The chosen order is the same on each screen.
- To move an Account, press and hold its name, then drag it up or down. A normal tap on the name does nothing. There is no handle, menu, keyboard action, or other reorder method.
- The Account name must be easy to pick up. Give its touch target generous padding, at least 48 dp in each dimension where layout permits, and make the name region the drag target. Starting near the edges of that target must work; users must not need to hit a precise pixel. Keep the selection switch outside the drag target.
- Show the Account moving during the drag. Slightly separate the Accounts above and below the intended drop position to make the destination clear. Show distinct pickup feedback on the dragged Account.
- Auto-scroll the drawer near its top and bottom edges while an Account is being dragged.
- Dropping inserts the Account at the indicated position and shifts the other Accounts without changing their relative order. The first and last positions are valid drop positions. If there is no position change, leave the order unchanged.
- Closing the drawer or otherwise interrupting an unfinished drag cancels that move and restores the last saved order.
- Save a completed reorder so it persists after closing and reopening the drawer and across app restarts.
- Add newly created Accounts at the end. Hide archived Accounts from the drawer; if an archived Account is restored, return it to its prior position.
- Reordering changes presentation only. Account selection and financial data do not change. The existing switch remains independently operable.

## Acceptance and verification

- Exercise a real hold-and-drag gesture using the center and near-edge start points within the Account-name touch target; the move must not depend on a precise pixel.
- Verify pickup feedback, live movement, the visible destination gap, and insertion on release.
- Verify edge auto-scroll can move an Account beyond the initially visible portion of a long list.
- Verify moving to the first and last positions, and canceling by closing the drawer or interrupting the drag.
- Verify tapping the name does not reorder, and the Account selection switch still works without starting a drag.
- Reorder an Account, close the right drawer, reopen it, and verify the changed order persists.
- Verify the same order from Overview, Expenses, Incomes, and Budgets.
- Verify order persists across an app restart.
- Verify new Accounts appear last, archived Accounts are hidden, and restored Accounts return to their prior position.
- Verify a one-Account or empty active-Account list remains usable and does not expose a broken reorder interaction.

## Design notes

Account is a finance domain entity. Its drawer position is a presentation preference, so this behavior does not add a glossary term or change Account domain rules. The repo's local-first data decision remains in force.

The previous account-reordering implementation was removed by resetting the branch to `b24723c` after the user reported buggy behavior and difficult drag activation. That earlier implementation is not acceptance evidence for this design.

## Implementation verification

- Passed: account reordering, cancellation, edge auto-scroll, persistence, switch independence, cross-screen order, new-account append, archived-account hiding/restoration, and one-account/empty-list coverage in `OverviewAccountSelectionTest` on both API 29 emulators.
- Passed: archived-account restoration focused test after setting the account active through `RoomBackupImporter` with `OVERWRITE` mode.
- Passed: 16 Python host-runner tests; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`; host-driven process-stop/relaunch persistence checks.
- Blocked: final unfiltered `:app:connectedDebugAndroidTest --console=plain` completed all 163 tests on each emulator. `emulator-5554` had six failures (the integrated navigation test, both `MonthlyLedgerTest` failures, and three `TransactionFlowTest` failures); `emulator-5556` had zero failures. All six failures were reproduced on base commit `395f711`. The account reordering tests passed on both, and `OverviewAccessibilityTest#largeFontDrawerSelectionPreservesActivityOrder` passed on both after its direct-state fixture was updated with account IDs.
- Final full-suite reports and logs are preserved under `build/verification-evidence/account-reordering-final-20261210/`. The earlier run under `build/verification-evidence/20261209-203705/` predates the final ViewModel-backed persistence verification and is superseded by this run.
