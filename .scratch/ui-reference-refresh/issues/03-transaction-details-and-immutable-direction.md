# 03: Transaction details and immutable direction

Status: resolved

Blocked by: 01

Approval: the user approved this breakdown and its blocking edges on 2026-11-23. Publication is documentation only; implementation began from integration tip 612f4b9 on branch ui-reference-refresh-03.

**What to build:** Ordinary Transaction rows open reference-style details before editing, with correct metadata, existing delete confirmation, and fixed Income/Expense direction through both UI and public editing behavior.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 42-46, 59; [Implementation Decisions](../spec.md#implementation-decisions) for details-first navigation, immutable direction, preserved Account/identity, and destructive confirmation.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [01: Reference navigation shell and Overview](01-reference-navigation-shell-and-overview.md).

## Observable acceptance criteria

- [x] Transaction taps from Overview and both directional lists open amount/metadata/optional Note details with back/edit/delete. Omit empty optional metadata and unsupported Make transfer conversion.
- [x] Edit opens the current valid editing flow, retaining identity and original Account. Delete requires confirmation; cancellation and validation failure leave the Transaction unchanged.
- [x] Creation direction follows Add expense/Add income. No direction selector remains and public save/edit rejects conversion of an existing Transaction, preserving all other data on failure.
- [x] Keep Categories appropriate to the immutable direction and existing compatible-Tag/archive restrictions. Do only the minimal public-boundary/state cleanup needed for this behavior; do not create another finance module.
- [x] Split/Unsplit are not dead controls before their owning capability tickets. The details interface must accommodate their later addition without changing ordinary values or navigation.
- [x] `inspectDetailsThenEditWithFixedDirection` asserts displayed detail values, confirmation, Account/identity preservation, and rejection through the public edit boundary. Capture both details directions against their new references.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Answer

Implemented and verified on branch `ui-reference-refresh-03`, synced with integration commit `577c80a` (ticket 02). Ticket 03 remains a separate branch for the integration owner to merge.

- Device: Android 10 / API 29 emulator `emulator-5556` (`xperia_xz2_compact_2(AVD) - 10`).
- Critical journeys: the focused budget + classification regressions passed 2/2; `inspectDetailsThenEditWithFixedDirection` and the full connected suite passed. The suite covers details display, editing, fixed direction, delete confirmation/cancellation, persistence, account/identity, and Backup behavior via public application interfaces.
- Host tests: `python -m unittest discover -s scripts -p 'test_*.py'` — 15/15 passed.
- Gradle gates: `:app:testDebugUnitTest :app:lintDebug :app:ktlintCheck :app:assembleDebug :app:assembleDebugAndroidTest` — all passed.
- Overview restart persistence: `python scripts/verify_overview_persistence.py --serial emulator-5556 --skip-build` — selected and empty scopes both passed after process restart.
- Unfiltered Android 10 connected suite: `:app:connectedDebugAndroidTest` — 106 tests, 0 skipped, 0 failed; `BUILD SUCCESSFUL` in 24m 31s. Report: `app/build/reports/androidTests/connected/debug/index.html`.
- Details screenshots (normal and large font, both directions): `app/build/outputs/connected_android_test_additional_output/debugAndroidTest/connected/xperia_xz2_compact_2(AVD) - 10/ui-reference-refresh-03/`.
- The two earlier UI regressions were reproduced and fixed: the budget checkbox is revealed after dismissing the keyboard; keyboard dismissal no longer sends a second Back event that could leave the app. Added state assertions around classification edit/save to identify UI state transitions.
- No manual TalkBack/Switch Access result is claimed. No unresolved automated failures or skipped checks remain.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.
