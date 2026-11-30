# 07: Reference Budget cards and separate editing

Status: resolved

Blocked by: 02

Approval: the user approved this breakdown and its blocking edges on 2026-11-23. Implementation was completed on the isolated Ticket 07 branch and merged into the integration branch.

**What to build:** Users review one reference-style card per monthly Budget and create/edit definitions on a separate screen while their existing saved scopes remain independent of main Account selection.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 11, 24-26, 29, 82-86, 95; [Implementation Decisions](../spec.md#implementation-decisions) for retained Budget model, separate editing, independent header/scope, and progress presentation.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [02: Active Account drawer and archived Account journeys](02-active-account-drawer-and-archived-account-journeys.md).

## Observable acceptance criteria

- [x] Use blue header/plus, All budgets / selected month, and one white card per Budget containing name, month, saved scope, spent/limit, remaining/overspent, and conventional spent/limit progress. Omit unexplained black markers and Non-monthly grouping.
- [x] Plus opens separate creation; tapping a card opens editing. Remove the always-visible inline editor while preserving all existing fields, filters, nonempty explicit Account scope, positive amount validation, and stable saved identity.
- [x] Recurrence, no carryover, independent overlap, OR/AND restriction matching, all-month edits, and preserved archived scopes/history remain correct. Drawer Account changes do not alter the header, cards, or definitions.
- [x] Do not redo the already-settled legacy Budget conversion or add Budget deletion/stopping/archival. Existing Backups remain valid.
- [x] `preserveBudgetModelAndSeparateEditor` and `operateBudgetDrawerWithoutChangingBudgetScope` assert public progress and displayed values. Capture list, creation/editing, empty/over-budget, and large-font evidence. Verify part-aware spending when allocation support is present or lands later. Current captures: [budget list](../evidence/07/budget-list-normal.png), [creation](../evidence/07/budget-creation-normal.png), [editing](../evidence/07/budget-editing-normal.png), [Account drawer](../evidence/07/budget-account-drawer.png), [large-font combined restrictions](../evidence/07/large-font-combined.png), [over-budget](../evidence/07/large-font-over-budget.png), [category-only](../evidence/07/large-font-category-only.png), [tag-only](../evidence/07/large-font-tag-only.png), and [empty state](../evidence/07/budget-empty-large-font.png). Allocation support has not landed in this slice; later allocation integration remains covered by its owning tickets and ticket 14.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.

## Answer

- Final checks ran on Android 10 / API 29 emulator `emulator-5554`.
- `:app:testDebugUnitTest`: passed, 15/15. `python -m unittest discover -s scripts -p 'test_*.py'`: passed, 15/15.
- `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`: passed. The focused Android 10 integration journey passed 1/1 after the final test-harness adjustment.
- Both host-driven Overview process-restart checks passed (`selected` and `empty`). Their captured artifacts are in [host persistence evidence](../evidence/07/host-overview-persistence-2026-11-30/).
- The final unfiltered `:app:connectedDebugAndroidTest --console=plain` passed 111/111, with 0 failures, 0 errors, and 0 skipped tests. Summary: [full-suite report](../evidence/07/full-suite-passed-2026-11-30.txt); JUnit XML: [suite results](../evidence/07/full-suite-passed-2026-11-30.xml).
- Earlier attempts exposed an Activity font-configuration timing race in the integrated journey and an Android 10 Downloads filename collision after repeated exports. The Android test now waits for both applied and restored font configurations, waits for picker cancellation and Activity resume, and uses a unique export filename. Prior failure evidence remains preserved under `issues/evidence/07/`, including the [focused failure log](../evidence/07/focused-integrated-picker-failure-2026-11-30-test-results.log) and interrupted run folder [here](../evidence/07/full-suite-interrupted-2026-11-30/). The subsequent focused run and final full suite passed.
- Normal- and large-font screenshots are linked in the acceptance criteria above. No manual TalkBack/Switch Access test is claimed.
