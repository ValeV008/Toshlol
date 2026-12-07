# 05: Allow active Account type changes

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Let users correct an active Account’s type from its existing editor while keeping the same Account.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 12–13 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] The editor starts with the current type selected and accepts any of the four existing types for an active Account.
- [ ] The changed type persists after reopening. The Account retains its identity, Opening balance, Closing balance, Transactions, Transfers, and Budget memberships.
- [ ] Archived Accounts keep their existing read-only behavior, and supported Backups still preserve the Account type.

## Verification

Extend the Account management journey in TransactionFlowTest to change a populated Account’s type and reopen the app. Use the existing Backup compatibility tests if needed to verify the updated type through a round trip.
