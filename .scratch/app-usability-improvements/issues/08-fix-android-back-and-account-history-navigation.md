# 08: Fix Android Back and Account history navigation

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Make the Android triangle button return through open controls and pages to Overview before backgrounding Toshlol.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 14–15, 25–29 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] The Active Accounts list has no dedicated history action. Archived Accounts have an explicit **View history** action and read-only history. The existing Overview Account history entry point remains available.
- [ ] Android Back dismisses the active dialog, drawer, picker, or editor using its existing Cancel or Close behavior, and returns from detail screens to the screen that opened them.
- [ ] From history under Accounts → Archived, consecutive Back presses return to the Archived tab, then Overview, then background the app. History opened on Overview returns directly to Overview.
- [ ] Back from every other main destination goes directly to Overview regardless of the previous drawer destination. Only a fully visible Overview permits Android Back to background the app.

## Verification

Extend the integrated Android navigation journeys and Account history UI tests. Use UiAutomator’s system Back action for the Archived and Overview routes, main destinations, and representative open drawers, pickers, and editors.
