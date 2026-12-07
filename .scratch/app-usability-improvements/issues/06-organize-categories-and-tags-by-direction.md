# 06: Organize Categories and Tags by direction

Status: resolved

Blocked by: None (can start immediately)

## What to build

Use Income and Expense views to show where Tags apply, and remove redundant direction labels from both management lists.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 18–24 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [x] Categories and Tags list labels omit generated direction text while preserving saved names verbatim, including an intentional ` - expense` or ` - income` suffix. Association and Archive information remains visible.
- [x] The same independent Tag appears in both direction views. Renaming or archiving it in one view is reflected in the other.
- [x] A Category-associated Tag appears in its Category’s direction. Add Tag offers Categories in the active direction and the Independent option.
- [x] Archived Tags and their associations remain visible in the applicable views. Existing association, eligibility, and saved-reference rules are preserved.

## Verification

Extend classification persistence and accessibility UI tests to cover both directions, a shared independent Tag, direction-filtered creation, intentional suffixes, and archived associations.

## Answer

Category and Tag organization now follows transaction direction without modifying saved names. Independent Tags remain shared across directions; Category-associated Tags follow their Category, and archived associations remain visible. Tests cover direction-filtered choices, intentional name suffixes, rename/archive propagation, and persistence.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
