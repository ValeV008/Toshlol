# 09: Add the Safe launcher icon

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Give the private Android install the Bubbles-style Safe launcher icon selected in the spec.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 30 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] The installed app shows the selected Safe artwork as its icon in the Android launcher.
- [ ] The icon remains recognizable under the launcher’s applicable icon masking. The app still launches normally from the icon.

## Verification

Install the Android build on an AVD, inspect the launcher icon, and open the app from it. Use the asset linked in the parent spec.
