# 05: Allow active Account type changes

Status: resolved

Blocked by: None (can start immediately)

## What to build

Let users correct an active Accountâ€™s type from its existing editor while keeping the same Account.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 12â€“13 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [x] The editor starts with the current type selected and accepts any of the four existing types for an active Account.
- [x] The changed type persists after reopening. The Account retains its identity, Opening balance, Closing balance, Transactions, Transfers, and Budget memberships.
- [x] Archived Accounts keep their existing read-only behavior, and supported Backups still preserve the Account type.

## Verification

Extend the Account management journey in TransactionFlowTest to change a populated Accountâ€™s type and reopen the app. Use the existing Backup compatibility tests if needed to verify the updated type through a round trip.

## Answer

Active Accounts can now change among the existing Account types. The editor initializes the current type and saves the change to the same Account identity. Repository and UI coverage confirms balances, transactions, transfers, and Budget membership remain attached; archived Accounts remain read-only.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
