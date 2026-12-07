# 07: Confirm Account, Category, and Tag archiving

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Let users review an Archive action before it takes effect.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 16–17, 25 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] Archiving an Account, Category, or Tag opens a confirmation that names the item and says that past references remain while new use is prevented.
- [ ] **Cancel**, Android Back, and other supported dialog dismissal leave the targeted item active and return to the underlying view.
- [ ] **Archive** applies the existing Archive behavior. Past records, relevant Budget scope, and archived Account history remain accessible under the existing rules.

## Verification

Extend TransactionFlowTest and classification UI tests to cancel and confirm Archive on all three item types. Use the Android system Back button to verify dismissal leaves an item active.
