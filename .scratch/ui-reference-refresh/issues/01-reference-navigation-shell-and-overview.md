# 01: Reference navigation shell and Overview

Status: resolved

Blocked by: None (can start immediately)

Approval: the user approved this breakdown and its blocking edges on 2026-11-23, then authorized implementation via `implement-spec` on 2026-11-26.

**What to build:** The app opens into the new reference shell and a complete blue-header Overview, with correct existing financial information, six-destination drawer navigation, Settings footer access, and the three working bottom actions.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 1-10, 12, 21-22, 30-32, 98-100; [Implementation Decisions](../spec.md#implementation-decisions) for visual authority, navigation, Overview order, existing finance preservation, and shared scope. [Testing Decisions](../spec.md#testing-decisions) and [reference inventory](../spec.md#further-notes) apply.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

## Observable acceptance criteria

- [x] The left drawer reaches Overview, Expenses, Incomes, Budgets, Categories and Tags, and Accounts; Settings is at its bottom. The old Overview/Expenses/Income navigation tabs disappear without removing access to any required function.
- [x] Overview uses the agreed blue/off-white/white system and exact section order: combined selected-month Closing balance, monthly Income/Expenses/net, Account cards, Budget progress, recent activity. Existing correct amounts and month context remain unchanged.
- [x] Add expense, Add income, and Transfer money are visible, labeled, and functional. Shared header/action components accommodate later screen tickets without duplicating financial calculations. Do necessary small prefactoring before switching this live journey.
- [x] Overview empty selection remains zero/no matching activity/no selection prompt; independently scoped Budget progress may remain nonzero. No fabricated financial records, percentages, or update timestamps appear.
- [x] Long content and large fonts remain readable and actions do not obscure the final activity row. Other destinations remain usable while their owning refresh tickets are pending.
- [x] `navigateReferenceShellAndBottomActions` and the Overview part of `preserveSelectedMonthFinanceAndTransferRules` assert displayed values and navigation. Save normal/large-font Overview and left-drawer evidence against the reference roles.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Answer

Implemented the reference navigation shell and Overview. Overview now uses the blue/off-white/white visual system and the agreed order of selected-month Closing balance, monthly Income/Expenses/net, Account cards, Budget progress, and recent activity. The drawer exposes Overview, Expenses, Incomes, Budgets, Categories and Tags, and Accounts, with Settings at the bottom. The old navigation tabs are removed. The three bottom actions remain visible and working on the main finance screens. The shared quick-action component provides the shell-level actions without moving calculations into UI code.

The public UI journeys cover displayed finance values, empty Account selection, navigation, and quick actions. Captured Android 10 evidence: [normal Overview](evidence/01/ui-reference-refresh-01/overview-normal.png), [large-font Overview](evidence/01/ui-reference-refresh-01/overview-large-font.png), and [drawer](evidence/01/ui-reference-refresh-01/drawer-normal.png).

Verification on 2026-11-26, API 29 Android 10 emulators:

- Python host tests: `python -m unittest discover -s scripts -p 'test_*.py'` — 15 passed.
- JVM tests: `:app:testDebugUnitTest` — 15 passed, 0 failures/errors/skips.
- `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` — all passed (`BUILD SUCCESSFUL`).
- Host-driven Overview process restart checks on `emulator-5554`: saved Account selection restored after force-stop/process restart, and explicitly empty selection remained empty; both passed. Evidence: `build/overview-persistence/20261126T200624917382Z/` (`result.json`, `commands.log`, screenshots, UI dumps, and logcat).
- Full unfiltered `:app:connectedDebugAndroidTest` on `emulator-5554`: 99/99 passed, 0 skipped, 0 failures/errors; `BUILD SUCCESSFUL` in 19m31s. Reports and raw results: `build/preserve-success-artifacts-12-seventh-full-suite/` and `app/build/reports/androidTests/connected/`.
- Normal/large-font screenshot evidence is in `.scratch/ui-reference-refresh/issues/evidence/01/ui-reference-refresh-01/`.

One earlier unchanged full-suite run had a single intermittent timeout in `TransactionFlowTest.refreshClassificationChoicesWithoutResettingMonth` while searching for the renamed category after save. Its failure screenshot, semantics, and logcat are preserved at `build/preserve-failure-artifacts-11-sixth-full-suite/`. The exact test passed in the subsequent 5556 `TransactionFlowTest` class run (25/25, zero failures) and in the clean full 5554 rerun (99/99, zero failures); no timeout or assertion changes were made. No required checks remain outstanding. Manual TalkBack/Switch Access review was not performed or claimed.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.
