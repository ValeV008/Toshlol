# 08: Fix Android Back and Account history navigation

Status: resolved

Blocked by: None (can start immediately)

## What to build

Make the Android triangle button return through open controls and pages to Overview before backgrounding Toshlol.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 14–15, 25–29 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [x] The Active Accounts list has no dedicated history action. Archived Accounts have an explicit **View history** action and read-only history. The existing Overview Account history entry point remains available.
- [x] Android Back dismisses the active dialog, drawer, picker, or editor using its existing Cancel or Close behavior, and returns from detail screens to the screen that opened them.
- [x] From history under Accounts → Archived, consecutive Back presses return to the Archived tab, then Overview, then background the app. History opened on Overview returns directly to Overview.
- [x] Back from every other main destination goes directly to Overview regardless of the previous drawer destination. Only a fully visible Overview permits Android Back to background the app.

## Verification

Extend the integrated Android navigation journeys and Account history UI tests. Use UiAutomator’s system Back action for the Archived and Overview routes, main destinations, and representative open drawers, pickers, and editors.

## Answer

Android Back now dismisses overlays and editors, returns from details and history to their source, and sends other main destinations to Overview. Accounts-origin history returns to the Archived tab before Overview; Overview-origin history returns directly to Overview. The integrated Android 10 journey verifies these routes and that only a fully visible Overview backgrounds the app.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
