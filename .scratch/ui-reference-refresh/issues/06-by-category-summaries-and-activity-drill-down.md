# 06: By category summaries and activity drill-down

Status: resolved

Blocked by: 05

Approval: the user approved this breakdown and its blocking edges on 2026-11-23. The user later authorized implementation through this ticket.

**What to build:** Users switch between functioning By date/By category tabs, see descending Category totals, and open the matching classified activity without changing scope.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 36-40; [Implementation Decisions](../spec.md#implementation-decisions) for Category grouping, Uncategorized, drill-down, Transfer exclusion, and per-part classification reads.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [05: Reference By date Expense and Income lists](05-reference-by-date-expense-and-income-lists.md).

## Observable acceptance criteria

- [x] Both tabs function in Expenses and Incomes; By date remains the initial view. Switching preserves direction, selected month/Accounts, and applicable filters.
- [x] By category shows matching totals largest first, including Uncategorized when applicable. Totals are based on movements, not displayed labels or duplicated card/group metadata; Transfers are absent.
- [x] A Category opens its matching activity, whose rows open details and return without losing context. Existing Tag filtering remains usable.
- [x] Use the existing public Transaction/summary outputs. If Transaction split support is already present, group/count matching parts individually; otherwise the later allocation ticket must verify that combined behavior when it lands.
- [x] `switchCategorySummaryAndDrillDown` asserts actual totals, ordering, unclassified values, filtering, and Transfer absence. Capture the adapted normal/large-font Category summary and drill-down as part of this slice.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Answer

- Implemented the category summary and matching activity drill-down in Expenses and Incomes. The existing Category/Tag filters and selected month/Accounts scope apply to both views. Transfer rows remain exclusive to By date. Split allocation is not present yet and remains with the later allocation ticket.
- `switchCategorySummaryAndDrillDown` passed on `xperia_xz2_compact(AVD) - 10` (Android 10/API 29), 1 test, 0 skipped. It verifies totals/order, Uncategorized, Transfer exclusion, Tag filtering, both directions, and returning from transaction details. Evidence: [`evidence/06`](evidence/06/), with normal and large-font summary/drill-down screenshots.
- Final completion checks passed on 2026-11-30: Python host-runner tests (15); JVM unit tests; Android lint; Kotlin formatting (`:app:ktlintCheck`); Debug and Android-test builds; and both host-driven Android 10 Overview restart checks. Selected and empty Account scopes both passed. Evidence: [`result.json`](../../../build/overview-persistence/20261130T084916547338Z/result.json).
- The final full, unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed on Android 10/API 29: 111 tests, 0 failures, 0 errors, 0 skipped; 23m 40s. See [`full-suite-pass-2026-11-30.txt`](evidence/06/full-suite-pass-2026-11-30.txt), [`full-suite-pass-2026-11-30.xml`](evidence/06/full-suite-pass-2026-11-30.xml), and `app/build/reports/androidTests/connected/debug/index.html`.
- During resumption, the first fresh full run completed 111 tests with one failure in `BackupImportUiTest.settingsLaunchesDocumentPickerForMergeAndCancellationReturnsToSettings`. UI Automator selected the toolbar's “Downloads” title instead of the root-list row; the roots panel remained open and obscured the document list. The test then navigated away while trying to recover. Failure report, screenshot, hierarchy, and logcat are preserved in [`full-suite-picker-failure-2026-11-30`](evidence/06/full-suite-picker-failure-2026-11-30/). The test now targets the root row by `android:id/title`, closes the roots panel only if it remains open, and uses a 30-second system-picker result wait. Its focused rerun passed (1 test), and the subsequent full suite passed cleanly.
- The earlier November 29 run and interrupted continuation are historical: the full run reported a transient tag-editor state failure, and its focused rerun passed; the disconnected continuation reported `UiAutomation not connected!`. The old log remains at [`connected-run-2026-11-30-logcat.txt`](evidence/06/connected-run-2026-11-30-logcat.txt). The final clean full run above supersedes those incomplete results.
- Manual TalkBack/Switch Access checks were not performed. Split allocation remains owned by the later split ticket.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.
