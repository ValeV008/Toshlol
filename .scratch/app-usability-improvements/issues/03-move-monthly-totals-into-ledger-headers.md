# 03: Move monthly totals into the ledger headers

Status: resolved

Blocked by: None (can start immediately)

## What to build

Place the Expenses and Incomes totals beside the selected Accounts for easier comparison at a glance.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 5–7 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [x] On Expenses and Incomes, the selected Accounts and the corresponding total share one row when space permits, with the amount to the right.
- [x] The total reflects the selected month and Accounts, including an earlier month and an empty Account selection.
- [x] On a narrow screen or with large text, labels wrap and the total and account-drawer action remain readable and reachable.

## Verification

Extend the monthly ledger UI tests for both directions and different months and Account selections. Check the header at normal and large font sizes.

## Answer

Expenses and Incomes now show the selected Account names and monthly total together in the ledger header. The total follows the selected month and account set, and large text can wrap the header without obscuring its controls. UI coverage checks both directions, month changes, empty selection, and large font.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
