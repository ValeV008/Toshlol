# 10: Unsplit with a cancellable recombination draft

Status: resolved

Blocked by: 08

Approval: The user approved this breakdown and its blocking edges on 2026-11-23 and requested implementation and verification using both AVDs on 2026-12-01.

**What to build:** Users open Unsplit from a part, choose the resulting ordinary Transaction's classification/Note, and save or cancel a complete recombination without changing money accidentally.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 76-79, 95-97; [Implementation Decisions](../spec.md#implementation-decisions) for Unsplit, draft boundaries, explicit final metadata, immutable direction, and coherent persistence/Backup transitions.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [08: Create, view, and back up Transaction splits](08-create-view-and-back-up-transaction-splits.md).

## Observable acceptance criteria

- [x] Existing part details expose Unsplit instead of Split again. It drafts one ordinary Transaction at the current sum, preserving shared Account/date/fixed direction and allowing explicit Category/Tags/Note choice rather than arbitrary metadata inheritance.
- [x] Save commits the complete replacement once; balances/monthly money remain unchanged and there are no stale countable parts/markers/relationships. Classification changes affect Category/Tag/Budget results according to the chosen final fields.
- [x] Cancel/discard/invalid Save/failure leave every original part, field, identity, and relationship intact. No nested allocation or direction conversion is possible.
- [x] Extend 08's stable transition, migration/serialization where needed, supported Backup reconciliation/conflict handling, and atomic snapshot tests. Use the current sum even if supplied by a coherent supported imported snapshot or later edited group; do not assume the initial allocation total is immutable.
- [x] `unsplitDraftCommitsOnlyOnSave`, Unsplit cases of `cancelOrFailGroupOperationWithoutPartialChanges`, and `reconcileSplitTransitionsWithoutViolatingMergePolicy` cover public and UI results. Capture the Unsplit entry, final-metadata draft, cancel/validation, and resulting ordinary details at normal and large fonts.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.

## Answer

Expense and Income part details expose Unsplit. The draft shows the current combined amount, Account, date, and direction as fixed values. Category, Tags, and Note start empty and can be chosen before Save. Save atomically produces one ordinary Transaction and shows its details. The opened part retains its ID and creation time. The other parts and their Tag links are removed.

The existing Room and Backup schemas represent the replacement as a sole member for reconciliation. Re-splitting carries forward the original payment's lineage. Merge preserves compatible stable-ID updates and rejects conflicting or ambiguous legacy reallocations atomically. Overwrite remains available for a validated authoritative snapshot.

| Acceptance journey | Observed result |
| --- | --- |
| `unsplitDraftCommitsOnlyOnSave` and `showUnsplitDraftAtLargeFont` | Discard kept both untouched parts. Save moved EUR 60.00 into one ordinary Expense with Dining, Lunch, and the chosen Note. The ledger, Tag filter, Category totals, and matching Budget showed the same EUR 60.00. The draft preserved its displayed Account through Activity recreation. A stale Income draft rejected Save, then reopening showed and saved the current EUR 61.00 with Income direction. |
| `recombineEditedPartsIntoOneOrdinaryTransaction` and `cancelOrFailGroupOperationWithoutPartialChanges` | The EUR 45.00 and EUR 20.00 parts became one EUR 65.00 Expense. The Account balance stayed at −EUR 65.00 and the monthly Expense total at EUR 65.00. Invalid context or classification, an injected commit failure, and coroutine cancellation preserved the complete prior snapshot. Replaying a committed draft was rejected. |
| `reconcileSplitTransitionsWithoutViolatingMergePolicy` and legacy allocation regressions | A supported imported snapshot with an edited total recombined to EUR 65.00. Overwrite restored both split and recombined states as requested. Repeated Merge was idempotent, compatible independent payments merged, and competing splits failed in both directions without changing the prior snapshot. |

### Verification

- **146/146 Android tests passed** on Android 10 (API 29). `emulator-5554` passed 78 tests and `emulator-5556` passed 68. The combined runner results matched unfiltered discovery with zero failures, errors, skips, or duplicates. [Suite result and reports](../evidence/10/full-android-ticket10/)
- **15 JVM and 15 Python tests passed.** Android lint, Kotlin formatting, both APK builds, and both Overview process-restart cases passed. [Commands and reports](../evidence/10/README.md#host-and-focused-checks)
- Twelve final captures cover the action, draft, discard, validation, and ordinary details at normal and 1.6× font sizes. Automated accessibility checks used Compose semantics. Manual TalkBack and Switch Access were outside the agreed verification scope. [Captures](../evidence/10/README.md#captures)
- Independent standards and specification reviews used `4756906` as the base. The review fixes and initial failure evidence are retained. The older Backup format leaves some legacy lineage ambiguous when origin records are missing or creation timestamps collide. Those conflicting cases require Overwrite. [Review and failure evidence](../evidence/10/README.md#review-and-iteration)
