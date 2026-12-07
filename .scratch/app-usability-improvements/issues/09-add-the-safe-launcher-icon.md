# 09: Add the Safe launcher icon

Status: resolved

Blocked by: None (can start immediately)

## What to build

Give the private Android install the Bubbles-style Safe launcher icon selected in the spec.

## Parent-spec requirements

- [User story 30](../spec.md#user-stories) and the [launcher icon decision](../spec.md#implementation-decisions) require the linked Bubbles-style Safe artwork as the Android launcher icon.
- The [launcher verification decision](../spec.md#testing-decisions) requires inspecting the installed icon and opening the app from it.

## Observable acceptance criteria

- [x] The installed app shows the selected Safe artwork as its icon in the Android launcher.
- [x] The icon remains recognizable under the launcher’s applicable icon masking. The app still launches normally from the icon.

## Verification

Install the Android build on an AVD, inspect the launcher icon, and open the app from it. Use the asset linked in the parent spec.

## Answer

Added the approved Icons8 Bubbles Safe artwork as the adaptive launcher foreground and legacy fallback icon, and referenced it from the application manifest. On emulator-5554 (Android 10/API 29), the installed icon remained recognizable in the launcher mask and launched the app. Screenshots are in `.scratch/app-usability-improvements/evidence/09/`.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
