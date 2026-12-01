# 09: Edit and delete Transaction split parts safely

Status: resolved

Blocked by: 08

Approval: the user approved this breakdown and its blocking edges on 2026-11-23. Publication is documentation only; implementation has not started.

**What to build:** Users correct a part's amount/classification/Note, move the complete group to another Account/date, or delete a selected part without leaving inconsistent relationships or financial totals.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 62, 71-75, 79-81, 95-97; [Implementation Decisions](../spec.md#implementation-decisions) for per-part mutations, current totals, shared fields, sole-survivor normalization, archives, and atomic Backup-aware transitions.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [08: Create, view, and back up Transaction splits](08-create-view-and-back-up-transaction-splits.md).

Review base: `bbc7fb1`. The working tree was clean at claim. This ticket uses the approved Transaction repository, monthly projection, Account/Budget, Backup, and accessible UI test interfaces.

## Observable acceptance criteria

- [x] Editing amount/Category/Tags/Note affects only the opened part. EUR 40 -> EUR 45 in a EUR 40 + EUR 20 group becomes EUR 65; balances, group details, directional lists, filters, and matching Budget spending all reflect the correction once.
- [x] Account/date changes state their all-parts effect and update the group atomically, including balances and affected month views. Reject archived/invalid targets without partial changes. Direction remains immutable through UI and public operations.
- [x] Confirmed deletion removes only the selected part; cancellation changes nothing. When one remains, it is an ordinary Transaction without stale membership/marker and can use ordinary Split behavior. Archived history stays read-only.
- [x] Extend 08's supported persistence/Backup transition behavior in the same slice; stable unaffected identities, coherent snapshots, no deletion propagation, supported repeated Merge, explicit conflict rejection, and rollback remain covered. Do not defer these cases to a final Backup ticket.
- [x] `editPartAndRecalculateCurrentTotal`, `changeSharedAccountOrDateAtomically`, `deletePartAndNormalizeSoleSurvivor`, and mutation cases of `reconcileSplitTransitionsWithoutViolatingMergePolicy` assert reopened/public snapshots and displayed results. Capture edited/group-shared-field/deletion/sole-survivor states, including large fonts.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.

## Answer

Implemented and verified on 2026-12-01. Expense and Income part details expose Edit and Delete. Amount, Category, Tags, and Note affect the opened part. Account and date apply to the complete split in one commit, and the editor states that scope. Deletion confirmation identifies the selected part. A sole survivor keeps its identity and becomes an ordinary Transaction that can be split again.

The existing Room lineage and Backup version 5 preserve the history needed for Merge decisions. Compatible edits reconcile by stable identity and version. Merge rejects incompatible memberships in either direction, and Overwrite restores the authoritative snapshot. Failed and invalid mutations and imports preserve the prior ledger.

| Acceptance journey | Observed results |
| --- | --- |
| `editPartAndRecalculateCurrentTotal` | EUR 40.00 became EUR 45.00 in a EUR 60.00 split. The group totaled EUR 65.00, the sibling stayed EUR 20.00, and directional totals, Category and Tag views, the Account balance, and matching Budget spending reflected the correction. Public and UI direction checks passed. |
| `changeSharedAccountOrDateAtomically` | Both parts moved to Savings and the next month. Account balances, the old and new monthly ledgers, and the matching Budget reflected the move. Invalid or archived targets and a simulated commit error retained the prior snapshot. Archived split history stayed read-only. |
| `deletePartAndNormalizeSoleSurvivor` | Cancellation retained both parts. Confirmation removed the selected part, and the survivor retained its amount and identity, lost its split marker and related-part actions, and could use Split. A simulated deletion failure rolled back. |
| `reconcileSplitTransitionsWithoutViolatingMergePolicy` | Repeated Merge preserved edits and shared date changes. Incompatible memberships were rejected without deletion propagation. Overwrite restored the normalized survivor and an injected Overwrite failure retained the prior snapshot. |

### Verification

- **141/141 Android tests passed** across `emulator-5554` (73) and `emulator-5556` (68), both Android 10/API 29. Unfiltered discovery and the two complete runner shards matched exactly, with zero failures, errors, skipped tests, or duplicates. [Result, XML, raw runner logs, device configuration, and APK hashes](../evidence/09/full-android-verified/)
- **15 JVM tests and 15 Python host-runner tests passed.** Android lint, Kotlin formatting, and both debug APK builds passed. [Commands and reports](../evidence/09/README.md#required-checks)
- **Both host-driven Overview restart cases passed** on the finished APKs. Cash selection and explicitly empty selection both persisted. [Overview result and captures](../evidence/09/overview-restart-verified/)
- Independent standards and specification reviews used `bbc7fb1` as the base and included the new source files. Follow-up fixes and the earlier failed attempts are recorded in the verification evidence. [Reviews and failure evidence](../evidence/09/README.md)
- Fifteen final Android captures include both editor directions, invalid amount, shared Account and date, deletion, and ordinary survivor states at normal font and 1.6× where applicable. Device animation and font settings were restored. Manual TalkBack and Switch Access were outside the agreed verification scope. [Screenshots and settings](../evidence/09/README.md#visual-scope)
