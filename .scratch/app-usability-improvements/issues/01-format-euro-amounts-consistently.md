# 01: Format euro amounts consistently

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Display euro amounts in a consistent trailing-symbol format throughout Toshlol.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 1–2 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] Read-only euro amounts use a space before a trailing `€`. Verify positive, zero, and negative amounts across summaries, lists, and details.
- [ ] Amount inputs remain numeric. Currency selectors and ISO labels retain their codes, and non-euro amounts retain their display convention.
- [ ] Existing number precision, sign, and decimal formatting remain consistent across the affected surfaces.

## Verification

Extend Overview, ledger, Budget, and Backup UI assertions for representative displays. Verify signed and zero euro amounts, a non-euro display, and an editable amount through the normal UI.
