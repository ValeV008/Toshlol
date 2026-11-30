# 08: Create, view, and back up Transaction splits

Status: resolved

Blocked by: 04, 05

Approval: the user approved this breakdown and its blocking edges on 2026-11-23 and separately authorized implementation on 2026-11-30.

**What to build:** An ordinary Expense or Income can be allocated into two or more durable, independently classified parts, seen as separate marked rows and related details, counted once, and preserved through supported Backup workflows.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 60-70, 78-81, 95-97; [Implementation Decisions](../spec.md#implementation-decisions) for Transaction split creation, identity/membership, exact initial money, reference form, related reads, part-aware projections/matching, and compatible atomic persistence/Backup.

Also apply the parent specification's [shared stories](../spec.md#user-stories) 1-6 and 92-100 where relevant: visual fidelity, currency/direction clarity, readable large-font/empty/error states, accessible controls, existing-data/Backup preservation, native offline Android 10 behavior, and evidence separate from the prior effort. Follow its [Testing Decisions](../spec.md#testing-decisions), [Out of Scope](../spec.md#out-of-scope), and [reference roles](../spec.md#further-notes).

Prerequisite tickets: [04: Reference Transaction editors and picker flows](04-reference-transaction-editors-and-picker-flows.md), [05: Reference By date Expense and Income lists](05-reference-by-date-expense-and-income-lists.md).

## Observable acceptance criteria

- [x] Before mutation, document the concrete stable-identity/group-membership, migration/versioning, and Backup reconciliation contract for initial allocation and later ordinary/part transitions. It must support the specified future edits/deletion/Unsplit without violating immutable direction, no-deletion-propagation Merge, conflict rejection, or atomicity. Do not invent a different product policy or discard previous finance/Budget history.
- [x] Ordinary details expose Split for both directions. Follow the supplied Split form: shared Account/date, two initial stacked part cards, Amount/Category/Tags, remaining total, Add part, per-card remove, and Aa Note. Reuse the confirmed picker/keypad behavior and correct red/green styling.
- [x] Save requires at least two positive parts exactly totaling the original; allow incomplete drafts but reject incomplete/invalid Save without mutation. Cancel, discard, storage failure, and validation failure retain the original complete Transaction and ledger.
- [x] Persist/reload the relationship, separate marked rows, own part values, current combined total, and tappable related details. No extra original/group movement remains countable. Public balances, monthly/day totals, Category/Tag filters, and Budget restrictions count matching parts once; EUR 40/20 gives the required EUR 60 total and per-scope amounts.
- [x] If By category or refreshed Budget cards have landed, verify their combined part-aware outputs now; if not, existing public matching/filtering reads must already be correct and those presentation tickets inherit the integration obligation.
- [x] Add and test explicit non-destructive upgrade and supported Backup DTO/validation/export/import handling in this slice. Retain supported older Backups/legacy Budget provenance, idempotent supported Merge, reference/conflict rejection, and complete Overwrite/cancellation/rollback. Never infer groups from equal amounts/dates or silently duplicate money in incompatible Merge outcomes.
- [x] Until 09/10 supply grouped mutations, do not allow new parts to fall through ordinary single-record Account/date/delete logic or expose nonfunctional mutation controls. Ordinary Transaction editing still works; allocation creation, viewing, and Backup behavior are complete and independently demoable.
- [x] `createExactTransactionSplitForBothDirections`, `showSeparatePartsAndRelatedDetails`, `matchPartsToCategoryFiltersAndBudgets`, initial `cancelOrFailGroupOperationWithoutPartialChanges`, and `upgradeAndRoundTripTransactionSplitData` cover public results, reopen/migration, and supported Backup states. Capture both creation directions, marked rows/details, per-part Notes, validation, and large fonts.

## Verification and completion

- [x] Exercise the named critical journeys above through the confirmed public Transaction/application-repository, monthly-summary, Account/Budget, and Backup interfaces as applicable. Use Compose accessible semantics for in-app behavior and UI Automator for system document-picker flows. Assert displayed values, committed/reopened snapshots, selection, validation, and cancellation rather than private helpers or direct database tables.
- [x] Match the owning reference as closely as possible at normal font size, including layout, spacing, typography, colors, generic icons, amounts, and control placement, with only agreed adaptations. Retain the normal/large-font screenshots above; do not defer this slice's fidelity or behavior coverage to integration.
- [x] Pass the full repository [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against finished changes: all JVM and Python host-runner tests, Android lint/Kotlin formatting and required builds, both host-driven Android 10 Overview restart checks, and the full unfiltered Android 10 connected suite with no failures, errors, or skipped tests. Focused tests alone do not complete the ticket.
- [x] Record device/API, check results and test counts, screenshots, reports, failure evidence, and limitations in the ticket's Answer. Leave unresolved if a required check is unavailable or failing. Do not claim manual TalkBack/Switch Access testing that the user declined.

## Delivery boundaries

Implement the approved slice end to end, preserving prerequisites and existing working finance behavior. Reuse existing public boundaries and do small necessary prefactoring before changing the live journey; avoid broad rewrites and screen-specific test interfaces. Later capabilities belong to their owning tickets, and incomplete controls must not be exposed. Publication is documentation only and does not authorize implementation, migrations, installation, or release. Keep the previously implemented effort and its evidence unchanged.

## Implementation contract (recorded before persistence changes)

Review base: `170914045c7dea7bac3d29bceaa7f74760463842`; clean working tree at claim. Confirmed seams: public Transaction repositories, monthly projections, Account/Budget reads, Backup import/export, and Compose accessible semantics.

- Room 10 adds nullable Transaction lineage and a durable split lineage record with its own UUID, original Transaction ID, immutable direction, exact current member IDs, and timestamps. Existing rows stay ordinary; no relationships are inferred. Legacy Budget records/scopes/provenance are unchanged.
- Allocation retains the original Transaction ID and creation time on the first part; additional parts and lineage receive fresh IDs. Every part receives the same monotonically newer commit timestamp. Only parts are money. The lineage is metadata. The allocation request carries the original update timestamp to reject stale drafts. Original Account/date/direction are retained for initial allocation.
- Later part corrections keep IDs and lineage. Shared fields change atomically. Part deletion removes only that movement and updates membership; a sole survivor keeps its ID/lineage provenance but is presented as ordinary. Unsplit retains a surviving ID, replaces membership with that one ordinary movement, and keeps lineage provenance. Empty/one-member lineage metadata is retained to detect incompatible historical Backups. Splitting a normalized/recombined ordinary movement creates a fresh lineage; prior provenance must remain detectable and such historical membership transitions require Overwrite if Merge cannot preserve both states coherently. Tickets 09/10 extend mutations and tests under this contract.
- Backup 5 explicitly exports lineage records and Transaction lineage IDs. Supported versions 1-4 normalize to ordinary rows without fabricated groups. Validate unique identities, references, exact membership, immutable direction, common Account/date, and checked current totals before committing. Overwrite restores a complete validated snapshot atomically.
- Merge remains a union with newer-record reconciliation, no deletion propagation, and rejection of equal-time divergent content. Initial allocation can reconcile with its older ordinary original because the first part retains its identity. Repeated identical imports are idempotent. Different memberships of an already-known lineage (including deletion, normalization, Unsplit, or competing allocations), direction changes, or mixed ordinary/part outcomes are rejected atomically, even when timestamps differ; Overwrite is the supported authoritative restoration path. Independent part-value updates with unchanged membership remain supported if the final shared context is coherent. No group may introduce an extra original countable movement. Cancellation/failure leaves the complete previous snapshot.
- Until tickets 09/10, parts expose navigation and related reads only; ordinary edit/delete entry points reject grouped movements and details omit those mutation controls. No inactive Unsplit control is displayed.

### Review refinements

On a future reallocation, retire the previous lineage to empty membership before creating the fresh lineage; preserve the old metadata. Nonempty lineages, including sole-survivor provenance, cannot coexist with their original as a separate ordinary movement. Empty retired lineages can coexist with the original only when it retains lineage provenance, and its direction must still match. This rejects historical-original resurrection (including after all parts were deleted) and direction changes while allowing authoritative retired-to-fresh snapshots. Regression coverage uses supported public Backup outcomes; tickets 09/10 still own the later mutation UI and ordinary presentation of normalized survivors.

Independent standards and specification reviews covered `git diff 170914045c7dea7bac3d29bceaa7f74760463842` and task-related untracked files. Their findings prompted shared Category/Tag draft filtering, focused Backup tests, monotonic ordinary update timestamps, save-time dismissal guards, and retained-lineage validation. Follow-up reviews found no remaining material findings in those fixes. Focused Android verification additionally exposed and fixed cascading Tag loss from REPLACE writes (Transaction writes now use Upsert) and the partially expanded amount sheet hiding Done.

## Answer

Implemented and verified on 2026-11-30. Ordinary Expense and Income details now open the reference Split editor with shared Account/date, two initial cards, independently classified amounts/Tags/Notes, add/remove, remaining-total validation, and discard. Allocation preserves stable identity and commits atomically. Marked rows and related details show each part and the current combined total; Category totals, Account balances, and Budget restrictions count matching parts exactly once. Grouped records cannot enter ordinary edit/delete paths. Tickets 09/10 own later grouped mutations and Unsplit.

Room migration 9 to 10 preserves existing rows and adds explicit lineage. Backup version 5 exports/restores lineage, accepts supported older versions as ordinary data, and validates membership, references, immutable direction, shared fields, overflow, conflicts, and no-deletion-propagation Merge. The pre-implementation contract and review refinements above define future transitions without adding countable parent money or discarding Budget history.

### Acceptance coverage

| Criteria | Public behavior and evidence |
| --- | --- |
| Identity, exact allocation, persistence/reopen, both directions | `createExactTransactionSplitForBothDirections`, `rejectStaleAllocationAfterSameClockOrdinaryEdit`, `createThreePartsAndRejectInvalidClassificationWithoutPartialChanges` |
| Cancellation, invalid Save, failure and atomic rollback | `cancelOrFailGroupOperationWithoutPartialChanges`, `cancelAllocationDuringCommitWithoutPartialChanges`, `createIncomeAndDiscardAllocationWithoutMutation`, `rollBackFailedOverwriteAndRestoreCompleteOrdinarySnapshot` |
| Related details, marked rows, Notes and safe mutation boundaries | `showSeparatePartsAndRelatedDetails`, both creation UI journeys and repository mutation-rejection assertions |
| Part-aware Category/Tag, Account/monthly/day and Budget outputs | `matchPartsToCategoryFiltersAndBudgets`, `showSeparatePartsAndRelatedDetails`; screenshots of EUR 40/20, EUR 60 total, Category summary and Budget card |
| Upgrade, older Backup compatibility, round trip, idempotent Merge and authoritative Overwrite | `upgradeAndRoundTripTransactionSplitData`, `importVersionFourWithoutFabricatingRelationships`, `reconcileSplitTransitionsWithoutDuplicatingMoney`, complete existing Backup suite |
| Invalid references, changed memberships and historical lineage conflicts | `rejectChangedMembershipAndInvalidReferencesAtomically`, `restoreFreshAllocationWithRetiredLineageProvenance`, `rejectHistoricalOriginalAfterSoleSurvivorOrCompleteDeletion`, `rejectDirectionChangeThroughRetiredLineage` |
| Normal/large-font reference form, wrapping and reachable controls | `showLargeFontExpenseAllocation`, `showLargeFontIncomeAllocation`, `showLargeFontRelatedDetailsAndNotes`; [18 captures and scope](../evidence/08/README.md#visual-and-accessibility-scope) |

### Final verification

- **130/130 Android tests passed**, zero failures, errors, skips, missing tests or duplicates. The entire discovered suite ran across user-authorized AndroidJUnitRunner shards: emulator-5554 (66) and emulator-5556 (64), both Android 10/API 29, x86_64, 1080 x 2160, density 480. [Result, complete test IDs, raw outputs, XML, runner and APK hashes](../evidence/08/full-android-final-2026-11-30/result.json). The [evidence README](../evidence/08/README.md) records the exact two-device adaptation to the usual repository command.
- **15 JVM tests and 15 Python host-runner tests passed**. Android lint, Kotlin formatting and both APK builds passed. Commands: `python -m unittest discover -s scripts -p 'test_*.py'` and `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:ktlintCheck :app:assembleDebug :app:assembleDebugAndroidTest --console=plain`. [Logs and reports](../evidence/08/final-checks/).
- **Both host-driven Overview restart checks passed**: selected and explicitly empty selections, using `python scripts/verify_overview_persistence.py --serial emulator-5554 --skip-build --output-dir .scratch/ui-reference-refresh/evidence/08/host-overview-persistence-final-2026-11-30`. [Result and captures](../evidence/08/host-overview-persistence-final-2026-11-30/result.json).
- Independent standards and specification reviews covered the complete changes against `170914045c7dea7bac3d29bceaa7f74760463842`, including untracked implementation files and follow-up fixes, with no remaining findings.
- Earlier failed checks were preserved, diagnosed and narrowly reproduced before repeats; [failure evidence, fixes and complete reruns](../evidence/08/README.md#failure-evidence-and-diagnosis) remain available. No unsupported pre-existing classification was used.
- Original animation settings and system font scale 1.0 were restored/verified on both devices. Manual TalkBack/Switch Access testing was not performed or claimed. The Expense keypad image captured a window transition; it is labeled accordingly, while the Income image supplies visible large-font shared-keypad evidence. See the [capture limitation](../evidence/08/README.md#final-screenshots-and-device-restoration).

All acceptance criteria and required checks passed against the finished implementation. The implementation map now resolves 08 and makes 09/10 dependency-eligible; this does not authorize implementing them.
