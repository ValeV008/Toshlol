# 04: Simplify Budget progress cards

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Make Budget progress easy to scan on Overview and Budgets, with scope details available in the Budget editor.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 8–11 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] Cards on Overview and Budgets show the name with the limit, a spending bar, and one textual status for the amount left or overspent. The selected month appears in the header without repeating it on each card.
- [ ] The spending bar reflects spent divided by limit up to 100%. Below the limit the status shows the amount left, at the limit the bar is full with zero left, and above it the bar stays full and shows the positive overspent amount.
- [ ] Account, Category, and Tag descriptions are omitted from the cards and remain available in the Budget editor. Saved scope, matching, recurrence, overlap, and legacy Budget behavior are preserved.
- [ ] Changing the main Account selection does not change progress for a Budget with its own saved scope.

## Verification

Extend the Budget accessibility and Overview UI tests for below-limit, at-limit, and over-limit examples, independent scope, the editor, and readable large text.
