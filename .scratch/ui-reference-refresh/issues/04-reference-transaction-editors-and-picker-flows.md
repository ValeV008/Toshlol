# 04: Reference Transaction editors and picker flows

Status: resolved

Blocked by: 03

Approval: the user approved this breakdown and its blocking edges on 2026-11-23. Publication is documentation only; implementation has not started.

**What to build:** Users create and edit ordinary Income and Expense through the screenshot-based amount, colored picker rows, Note editor, and consistent save/cancel flow.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 45-59; [Implementation Decisions](../spec.md#implementation-decisions) for reference editor layout, active Account/defaults, classification compatibility, keyboard/pickers, and dirty drafts.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [03: Transaction details and immutable direction](03-transaction-details-and-immutable-direction.md).

## Observable acceptance criteria

- [x] The two editors reproduce the red/green amount and Category/Tags/Account/Date hierarchy as closely as possible. Currency is display-only; there are no unsupported location/recurrence/reminder/photo controls or direction selector.
- [x] Amount opens the numeric keypad; Aa opens the optional Note editor; Category/Tags/Account open bottom sheets; Date opens a calendar. Category None and multiple compatible Tags work without Category-specific artwork.
- [x] Account is mandatory/active, defaults to the most-recently-used active Account on creation, and loads the original on edit. Date defaults to today's local date. Editing another field never moves money to a primary Account.
- [x] One top-right save check, top-left cancel, Back/dismiss discard behavior, and dirty-draft confirmation work consistently. Invalid positive-amount/date/classification choices show field errors without losing the draft.
- [x] A saved ordinary Transaction is observable in details, monthly money, and relevant Budget reads; reopen/restart preserves it. Preserve archived classification references under existing edit rules while preventing new invalid assignments.
- [x] `operateReferenceEntryPickersAndDrafts` plus `inspectDetailsThenEditWithFixedDirection` verify public/screen outcomes. Capture both editors, picker/calendar/Note, empty/validation states, and large-font layouts; do not defer their appearance to final integration.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.

## Answer

Implemented the Income and Expense transaction editor, amount keypad, Category/Tags/Account sheets, calendar picker, optional Note sheet, save/cancel and dirty-draft confirmation flows. Editing preserves transaction identity, direction, account and classification compatibility; creation defaults to the active account and current local date. Picker and Note sheets now render inside the editor Dialog so they appear above the editor window, while the calendar remains topmost.

### Verification

- Device: Android 10 / API 29, emulator-5554.
- `:app:testDebugUnitTest :app:lintDebug :app:ktlintCheck :app:assembleDebug :app:assembleDebugAndroidTest`: BUILD SUCCESSFUL (5m 52s).
- `python -m unittest discover -s scripts -p 'test_*.py'`: 15 passed.
- Full unfiltered Android instrumentation: 108 tests passed, 0 failures, 0 skipped (30m 33.686s). The run includes the picker/editor draft journey, fixed-direction details/edit journey, validation without mutation, optional-free save, calendar persistence, large-font, archive/rename and classification-refresh coverage.
- Focused layered picker journey: 1/1 passed; focused large-font editor journey: 1/1 passed.
- Host-driven Overview process-restart checks: selected selection passed and empty selection passed.
- Visual inspection confirmed Category and Note sheets appear above the editor; inspected normal and large-font editor, picker, calendar, and Note captures.

### Evidence

- [Expense editor, normal font](evidence/04/expense-editor-normal.png)
- [Expense editor, large font](evidence/04/expense-editor-large.png)
- [Income editor, normal font](evidence/04/income-editor-normal.png)
- [Income editor, large font](evidence/04/income-editor-large.png)
- [Category picker](evidence/04/category-picker-normal.png)
- [Calendar picker](evidence/04/calendar-normal.png)
- [Note editor, normal font](evidence/04/note-editor-normal.png)
- [Note editor, large font](evidence/04/note-editor-large.png)
- [Empty-amount validation state](evidence/04/validation-empty-normal.png)
- [Focused validation test report](evidence/04/focused-validation-20261127.txt)
- [Unfiltered instrumentation report](evidence/04/full-instrumentation-20261127.txt)
- [Overview selected-state restart](evidence/04/overview-selected-after-restart.png) and [empty-state restart](evidence/04/overview-empty-after-restart.png); machine result: [overview-restart-result.json](evidence/04/overview-restart-result.json). Full host-run artifacts are in `build/overview-persistence/20261127T155037935781Z/`.

### Limitations

TalkBack and Switch Access were not manually exercised; no manual accessibility claim is made. The empty-amount validation state is captured and linked above.
