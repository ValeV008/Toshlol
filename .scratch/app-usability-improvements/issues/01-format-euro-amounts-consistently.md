# 01: Format euro amounts consistently

Status: resolved

Blocked by: None (can start immediately)

## What to build

Display euro amounts in a consistent trailing-symbol format throughout Toshlol.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 1–2 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [x] Read-only euro amounts use a space before a trailing `€`. Verify positive, zero, and negative amounts across summaries, lists, and details.
- [x] Amount inputs remain numeric. Currency selectors and ISO labels retain their codes, and non-euro amounts retain their display convention.
- [x] Existing number precision, sign, and decimal formatting remain consistent across the affected surfaces.

## Verification

Extend Overview, ledger, Budget, and Backup UI assertions for representative displays. Verify signed and zero euro amounts, a non-euro display, and an editable amount through the normal UI.

## Answer

Read-only euro amounts now use a space and trailing euro symbol, including positive, zero, and negative values. Non-euro amounts retain their ISO currency prefix, and amount inputs remain numeric. Overview, ledger, detail, Budget, Backup, and persistence UI expectations were aligned with the display format.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
