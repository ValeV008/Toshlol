# 11: Reference Categories and Tags management

Status: resolved

Blocked by: 01

Approval: The user approved this breakdown and its blocking edges on 2026-11-23 and requested implementation and verification using both AVDs on 2026-12-01.

**What to build:** The Categories and Tags destination uses separate tabs and the neutral reference style while existing creation/edit/archive and classification compatibility work end to end.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 4, 52-53, 88; [Implementation Decisions](../spec.md#implementation-decisions) for neutral management screens, text-only direction-specific classification, archived reference preservation, and compatible Tags.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [01: Reference navigation shell and Overview](01-reference-navigation-shell-and-overview.md).

## Observable acceptance criteria

- [x] Provide blue header, white lists/forms, separate Categories/Tags tabs, and functioning create/edit/archive paths without adding Category artwork or an icon picker.
- [x] Keep Income/Expense Category distinction and optional Tag/Category association. Do not confuse choosing a Category's direction in classification management with forbidden direction conversion of an existing Transaction.
- [x] Renames/archives remain intelligible on existing Transactions/parts and Budget scopes; compatible choices/defaults remain correct in whichever Transaction editor version is present. No archived restriction is silently broadened or dropped.
- [x] `operateAdaptedSecondaryFlows` covers both tabs, saved/reloaded classification changes, history references, and validation. Retain relevant existing classification tests; capture normal/large-font/empty/error layouts within this slice.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.

## Answer

Categories & Tags has a blue navigation header, separate selectable tabs, and white forms and rows. Both tabs support creating, renaming, and archiving records. Categories identify their Income or Expense direction. Tags can be independent or associated with a Category, and the association lists identify each Category's direction. Account editing is in the Accounts destination.

| Acceptance journey | Observed result |
| --- | --- |
| `operateAdaptedSecondaryFlows` | Both tabs showed their own empty state. A blank Category name showed an error and a canceled rename preserved the saved name. Renaming and archiving preserved the existing Transaction and Budget references. The archives reappeared after Activity recreation. The open Transaction pickers excluded the archived records from new entries. |
| Existing Category and Tag management tests | Matching names in different directions remained distinct, duplicates within a direction were rejected, and independent and associated Tags remained selectable on compatible Transactions. |
| `classificationNamesArchivesAndBudgetReferencesPersistAfterDatabaseReopen` | Reopening Room preserved the archived Category and Tag IDs and their new names on an ordinary Transaction and a classified split part. The Budget retained its Category and Tag restrictions and counted EUR 17.50. The unrelated EUR 3.00 split part stayed outside the Budget. |
| `operateClassificationManagementAtLargeFont` and `showEmptyAndErrorStatesAtLargeFont` | Both tabs and archived actions stayed accessible at 2× content font scale. Expense rendered on one line. The empty messages and validation remained visible and readable. |

### Verification

- **147/147 Android tests passed** on Android 10 (API 29). `emulator-5554` passed 78 tests and `emulator-5556` passed 69. The combined runner results matched unfiltered discovery with zero failures, errors, skips, or duplicates. [Suite result and reports](../evidence/11/full-android-ticket11-final/)
- **15 JVM and 15 Python tests passed.** Android lint, Kotlin formatting, both APK builds, and both Overview process-restart cases passed. [Commands and reports](../evidence/11/README.md#host-and-focused-checks)
- Eleven final screenshots cover the management forms, lists, empty states, archived rows, and validation at normal and 2× content font sizes. Automated accessibility verification used Compose semantics. Manual TalkBack and Switch Access were outside the agreed verification scope. [Captures](../evidence/11/README.md#captures)
- Independent standards and specification reviews used `52280fa` as the base. The review fixes, failed runs, and focused confirmations are retained. The final rerun included the corrected classification, large-font ledger, and Android Documents interactions. [Reviews and test iterations](../evidence/11/README.md#reviews-and-focused-failures)
