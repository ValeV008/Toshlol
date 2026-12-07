# 04: Simplify Budget progress cards

Status: resolved

Blocked by: None (can start immediately)

## What to build

Make Budget progress easy to scan on Overview and Budgets, with scope details available in the Budget editor.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 8–11 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [x] Cards on Overview and Budgets show the name with the limit, a spending bar, and one textual status for the amount left or overspent. The selected month appears in the header without repeating it on each card.
- [x] The spending bar reflects spent divided by limit up to 100%. Below the limit the status shows the amount left, at the limit the bar is full with zero left, and above it the bar stays full and shows the positive overspent amount.
- [x] Account, Category, and Tag descriptions are omitted from the cards and remain available in the Budget editor. Saved scope, matching, recurrence, overlap, and legacy Budget behavior are preserved.
- [x] Changing the main Account selection does not change progress for a Budget with its own saved scope.

## Verification

Extend the Budget accessibility and Overview UI tests for below-limit, at-limit, and over-limit examples, independent scope, the editor, and readable large text.

## Answer

Budget cards now show the name, limit, one capped spending bar, and a single Remaining or Overspent amount. Account, Category, and Tag scope details remain in the editor. UI coverage verifies below-limit, at-limit, over-limit, large-text, and editor states, and confirms that changing Overview account selection does not change progress for a Budget with its own scope.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
