# 02: Match the drawers and align Account balances

Status: resolved

Blocked by: None (can start immediately)

## What to build

Give the navigation and Account drawers a consistent appearance and make Account balances easy to scan alongside their switches.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 3–5 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [x] The left drawer matches the right drawer’s width, light background, dark text, and top **Close** action. Existing destinations remain accessible.
- [x] Each active Account row displays its selected month’s signed Closing balance right-aligned near its switch, with no repeated Closing balance label. **All accounts** remains a selection control without an amount.
- [x] Long Account names can wrap so the balance and switch are readable and reachable at narrow widths and large font sizes.

## Verification

Extend the Overview Account selection and accessibility UI tests. Check a month change, a signed balance, both Close actions, and a long name at large font size.

## Answer

The navigation drawer now matches the Account drawer's width and light/dark colors and includes a top Close action. Active Account rows show their selected-month signed closing balance beside the selection control; names wrap, and All accounts remains amount-free. Tests cover drawer actions, changing months, empty and selected states, and large-font Accounts navigation.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
