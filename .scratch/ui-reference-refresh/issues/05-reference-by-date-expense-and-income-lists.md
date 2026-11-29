# 05: Reference By date Expense and Income lists

Status: claimed

Blocked by: 02, 03

Approval: the user approved this breakdown and its blocking edges on 2026-11-23. Publication is documentation only; implementation has not started.

**What to build:** Both directional lists show the selected month's correct activity in the red/green reference layout, with day grouping, filters, Transfer rules, and the three bottom actions.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 5-6, 10, 12, 21-22, 33-35, 39-41; [Implementation Decisions](../spec.md#implementation-decisions) for By date ordering, hierarchy, main scope, filters, and distinct Transfers.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [02: Active Account drawer and archived Account journeys](02-active-account-drawer-and-archived-account-journeys.md), [03: Transaction details and immutable direction](03-transaction-details-and-immutable-direction.md).

## Observable acceptance criteria

- [ ] Reproduce the appropriate header, Account/month summary, gray date/subtotal bands, white rows, Category/Tags/optional Note hierarchy, amount alignment, and red/green meaning. Omit search and floating plus; retain all three labeled bottom actions.
- [ ] By date is the initial list mode. Day/local-month boundaries, newest-first deterministic order, Category/Tag filters, zero selection, and contextual empty states use the existing correct finance data.
- [ ] Outgoing/incoming Transfers follow selected source/destination membership, open the existing Transfer, and remain excluded from daily/monthly flows, net, and Budget spending. Category/Tag filters hide Transfers.
- [ ] Ordinary Transaction rows open the details from 03, retain month/scope on return, and expose Account context without breaking the reference hierarchy.
- [ ] Preserve a working By date route while By category is delivered separately; do not expose a nonfunctional second tab. Keep the mode-state extension local to presentation and existing public summary behavior.
- [ ] `preserveSelectedMonthFinanceAndTransferRules` and directional portions of `shareMonthAndActiveAccountScopeAcrossDestinations` assert values, membership, filtering, and navigation. Capture normal/large-font/empty/filtered Expense and Income examples against their references.

## Verification and completion

- [ ] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [ ] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [ ] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [ ] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Answer

Implemented the Expense and Income By date lists, including month/account summaries, date grouping and subtotals, filters, contextual empty states, transfer membership and navigation, transaction details, and the three labeled actions. Added accessible tags for month navigation, account scope, and transaction rows. Status remains `claimed` because the required unfiltered Android suite has not passed.

Captured API 29 evidence in [evidence/05](evidence/05/): `expenses-normal.png`, `expenses-large-font.png`, `expenses-empty.png`, `expenses-filtered.png`, and matching Income screenshots. The prior host-driven Overview restart run passed both selected and empty scope scenarios on `emulator-5556`; evidence: `build/overview-persistence/20261127T111031638791Z/`. It was not rerun during the latest isolated triage because ticket 04 was using that emulator.

Checks completed on API 29 emulator `emulator-5556` (`xperia_xz2_compact_2(AVD) - 10`) and locally:

- `python -m unittest discover -s scripts -p 'test_*.py'`: 15/15 passed.
- `:app:testDebugUnitTest :app:lintDebug :app:ktlintCheck :app:assembleDebug :app:assembleDebugAndroidTest`: passed after `:app:ktlintFormat`.
- Focused instrumentation passed: `preserveSelectedMonthFinanceAndTransferRules`, `MonthlyLedgerTest.showDirectionTotalsAndPairedTransferInDayGroupedLedgers`, `OverviewAccountSelectionTest.shareMonthAndActiveAccountScopeAcrossDestinations`, `TransactionFlowTest.navigateFilterTransactionsAndQuickAddFromEveryMainArea`, `TransactionFlowTest.editTransactionKeepsIdentityAndRecalculatesBothAccountBalances`, `TransactionFlowTest.accountManagementWrapsArchiveActionAndKeepsArchivedHistoryReadOnly`, and `TransactionFlowTest.inspectDetailsThenEditWithFixedDirection` (1/1 each on their latest passing runs).
- After the Ticket 04 merge and test-driver fixes, `IntegratedAndroid10Test.operateRedesignedAppOnAndroid10` passed on API 29 / Android 10 (`emulator-5556`, `xperia_xz2_compact_2(AVD) - 10`): 1/1, 0 failures, 0 skips, in 5m 4s. This includes the drawer navigation, large-font restart, and overlapping-Budget path; the scrolled `Weekend spending` title and both `Spent EUR 12.00` cards were asserted. Log: `build/ticket05-integrated-focused-5556-budget-scroll.log`.
- `TransactionFlowTest.recordAndEditTransferThroughFullScreenEntry` has not completed successfully in isolation. Across three attempts, two failed at the existing Categories & Tags setup: `New account name` was found but not displayed while entering an account. The earlier attempt passed that setup and reached the second stale `>` month-arrow click; all four month changes in this journey are now migrated to semantic tags. The setup failure precedes the ticket's ledger journey.
- `TransactionFlowTest.renameAndArchiveClassificationsWithoutChangingTransactions` failed before reaching the ledger while clicking the offscreen `Add category` control in Categories & Tags. This organizer screen is outside ticket 05.
- Earlier serial unfiltered connected suite on `emulator-5556` (2026-11-27) completed 106/106 tests with 0 skipped and 3 failures. Full output: `build/ticket05-connected-full-20261127.log`; copied reports and failure artifacts: `build/ticket05-connected-full-20261127-artifacts/`. The transfer journey passed in this run. Offline review identified an ambiguous `EUR 30.00` query on Incomes and editor-scoping gaps in classification tests; no production regression was established by the captured semantics.
- `TransactionFlowTest.refreshClassificationChoicesWithoutResettingMonth` failed after category rename, with the editor open and a blank `Category name` field. Ticket 04's editor-scoped input handling was identified as the needed test-driver fix.
- The pre-Ticket-04-merge serial suite also completed 106/106 tests with 0 skipped and 3 failures. Full output: `build/ticket05-connected-full-final-20261127.log`. `createBudgetAndSeeExpenseProgressOnBudgetsAndOverview` and `refreshClassificationChoicesWithoutResettingMonth` passed isolated reruns (1/1 each). The transfer journey passed in the unfiltered suite.
- `editTransactionKeepsIdentityAndRecalculatesBothAccountBalances` failed before the Ticket 04 merge: the repository returned 900 minor units, but details displayed `EUR 8.25` after Activity recreation. The isolated run reproduced this (`build/ticket05-amount-reload-isolated-20261127.log`). After merging integration commit `f7d7191`, the amount/reload test passed 1/1 (`build/ticket05-amount-after-ticket04-20261127.log`).
- Latest verification on the integrated branch (`ui-reference-refresh`, `6478c4f`), API 29 emulator `xperia_xz2_compact(AVD) - 10` / `emulator-5554`, 2026-11-29: Python host-runner tests passed 15/15; `:app:testDebugUnitTest :app:lintDebug :app:ktlintCheck :app:assembleDebug :app:assembleDebugAndroidTest` passed; both host-driven Overview restart checks passed with selected and empty Account scope. The full unfiltered `:app:connectedDebugAndroidTest` run completed 110 tests, 0 skipped, 13 failed. Report: `app/build/outputs/androidTest-results/connected/debug/TEST-xperia_xz2_compact(AVD) - 10-_app-.xml`; Gradle report: `app/build/reports/androidTests/connected/debug/index.html`; failure artifacts: `app/build/outputs/connected_android_test_additional_output/debugAndroidTest/connected/xperia_xz2_compact(AVD) - 10/`.
- The 13 failures were `BudgetAccessibilityTest.operateNamedBudgetEditorAtLargeFont`, `BudgetAccessibilityTest.showsRenamedCategoryAndTagNamesForSavedBudget`, `IntegratedAndroid10Test.operateRedesignedAppOnAndroid10`, `OverviewAccountSelectionTest.selectAccountAndRetainMonthAcrossOverviewAndBudgetNavigation`, `TransactionFlowTest.createBudgetAndSeeExpenseProgressOnBudgetsAndOverview`, `TransactionFlowTest.editBudgetCategoryAndTagFiltersRecalculatesPastCurrentAndFutureMonthsOnBothScreens`, `TransactionFlowTest.manageTextOnlyDirectionScopedCategories`, `TransactionFlowTest.renameAndArchiveClassificationsWithoutChangingTransactions`, `TransactionFlowTest.transferDoesNotContributeToBudgetActualSpending`, `TransactionFlowTest.navigateFilterTransactionsAndQuickAddFromEveryMainArea`, `TransactionFlowTest.preserveSelectedMonthFinanceAndTransferRules`, `TransactionFlowTest.navigateReferenceShellAndBottomActions`, and `TransactionFlowTest.recurringBudgetUsesSharedMonthAndResetsWithoutCarryover`. Several integration journeys timed out while navigating to Budgets/classification screens; the required Ticket 05 journeys also failed.

Ticket 05 remains claimed and unresolved until the full unfiltered suite passes on the current tree. No failure is attributed to emulator overlap.
These artifact-backed causes are independent of the earlier nine-failure run; no failure is attributed to emulator overlap. Rerun both host-driven Android 10 Overview restart checks against the current merged tree, then run a clean serial unfiltered API 29 connected suite. Preserve reports and update this Answer with exact counts. Ticket 05 remains claimed and unresolved.
The test expectation updates retain value and direction assertions while matching the new row hierarchy: monthly totals now assert the full `EUR … this month` label and day subtotals separately; fixed account/direction headers use their stable semantics; transaction rows use stable ID tags and unsigned amount labels; and the Income details journey selects an Income row while continuing to assert Income direction in details. The fixed account drawer opener is asserted visible and clicked directly.

No manual TalkBack/Switch Access review is claimed. Ticket 05 remains unresolved until a serial unfiltered API 29 connected suite rerun against the current changes passes with no failures or skipped tests.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.
