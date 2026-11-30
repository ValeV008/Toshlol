# 07: Reference Budget cards and separate editing

Status: claimed

Blocked by: 02

Approval: the user approved this breakdown and its blocking edges on 2026-11-23. Implementation is in progress on the isolated Ticket 07 branch.

**What to build:** Users review one reference-style card per monthly Budget and create/edit definitions on a separate screen while their existing saved scopes remain independent of main Account selection.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 11, 24-26, 29, 82-86, 95; [Implementation Decisions](../spec.md#implementation-decisions) for retained Budget model, separate editing, independent header/scope, and progress presentation.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [02: Active Account drawer and archived Account journeys](02-active-account-drawer-and-archived-account-journeys.md).

## Observable acceptance criteria

- [ ] Use blue header/plus, All budgets / selected month, and one white card per Budget containing name, month, saved scope, spent/limit, remaining/overspent, and conventional spent/limit progress. Omit unexplained black markers and Non-monthly grouping.
- [ ] Plus opens separate creation; tapping a card opens editing. Remove the always-visible inline editor while preserving all existing fields, filters, nonempty explicit Account scope, positive amount validation, and stable saved identity.
- [ ] Recurrence, no carryover, independent overlap, OR/AND restriction matching, all-month edits, and preserved archived scopes/history remain correct. Drawer Account changes do not alter the header, cards, or definitions.
- [ ] Do not redo the already-settled legacy Budget conversion or add Budget deletion/stopping/archival. Existing Backups remain valid.
- [ ] `preserveBudgetModelAndSeparateEditor` and `operateBudgetDrawerWithoutChangingBudgetScope` assert public progress and displayed values. Capture list, creation/editing, empty/over-budget, and large-font evidence. Verify part-aware spending when allocation support is present or lands later. Current captures: [budget list](../evidence/07/budget-list-normal.png), [creation](../evidence/07/budget-creation-normal.png), [editing](../evidence/07/budget-editing-normal.png), [Account drawer](../evidence/07/budget-account-drawer.png), [large-font combined restrictions](../evidence/07/large-font-combined.png), [over-budget](../evidence/07/large-font-over-budget.png), [category-only](../evidence/07/large-font-category-only.png), [tag-only](../evidence/07/large-font-tag-only.png), and [empty state](../evidence/07/budget-empty-large-font.png).

## Verification and completion

- [ ] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [ ] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [ ] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [ ] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.

## Answer

Implementation is in place; completion remains blocked on the required unfiltered Android connected suite. The normal-font budget list image was refreshed after the 48dp month-control fix; it shows centered month navigation with both arrow controls visible. The linked screenshots are preserved under `issues/evidence/07/` and are separate from the earlier design effort.

- Focused device: Android 10 / API 29 emulator `emulator-5554`.
- `preserveBudgetModelAndSeparateEditor`: passed, 1 test, 0 failures. This run includes the 48dp next-month control width and screen-bound assertions.
- After the combined suite exposed merged-card semantics in the budget accessibility journeys, `BudgetAccessibilityTest.operateNamedBudgetEditorAtLargeFont` and `BudgetAccessibilityTest.showsRenamedCategoryAndTagNamesForSavedBudget` passed serially on Android 10 / API 29 `emulator-5554` (1/1 each, 0 failures). Card-child finders use the unmerged tree; the over-budget card assertion and screenshot are captured before navigating to the separate editor. The second journey retains its existing visible `Selected:` checks for renamed archived Categories and Tags.
- Earlier focused budget drawer navigation: passed, 1 test, 0 failures. It verifies changing the drawer Account does not change the Budget scope.
- Host checks already completed: Python runner 15/15 and both host-driven API 29 Overview process-restart checks passed.
- Kotlin formatting, main and Android-test compilation, and debug APK/Android-test APK assembly passed after the latest UI change. The branch is updated to the latest integration tip, including Ticket 05. Keep this ticket claimed until the full connected suite and remaining completion checks pass.
- `BudgetAccessibilityTest.operateNamedBudgetEditorAtLargeFont` and `BudgetAccessibilityTest.showsContextualEmptyBudgetState` passed serially on the same Android 10 / API 29 emulator. The empty-state image is [captured here](../evidence/07/budget-empty-large-font.png).
- The unfiltered `:app:connectedDebugAndroidTest` run was interrupted at the user's request after 89 of 111 tests completed (0 skipped at interruption). It had reported three failures before interruption: `IntegratedAndroid10Test.operateRedesignedAppOnAndroid10` timed out recreating an Activity; `TransactionFlowTest.manageTextOnlyDirectionScopedCategories` timed out waiting for Compose; and `TransactionFlowTest.renameAndArchiveClassificationsWithoutChangingTransactions` found the category editor text still `Groceries` rather than the expected value. Partial instrumentation output and per-test logs are in [interrupted-suite evidence](../evidence/07/full-suite-interrupted-2026-11-30/). Earlier full-suite attempts also exposed order-dependent failures in unrelated account/tag journeys; the affected individual journeys passed when rerun alone. The required full suite therefore remains incomplete and failing, and the ticket stays claimed.
- No manual TalkBack/Switch Access test is claimed.
