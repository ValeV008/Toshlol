# 03: Move monthly totals into the ledger headers

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Place the Expenses and Incomes totals beside the selected Accounts for easier comparison at a glance.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 5–7 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] On Expenses and Incomes, the selected Accounts and the corresponding total share one row when space permits, with the amount to the right.
- [ ] The total reflects the selected month and Accounts, including an earlier month and an empty Account selection.
- [ ] On a narrow screen or with large text, labels wrap and the total and account-drawer action remain readable and reachable.

## Verification

Extend the monthly ledger UI tests for both directions and different months and Account selections. Check the header at normal and large font sizes.
