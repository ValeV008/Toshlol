# 06: Organize Categories and Tags by direction

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Use Income and Expense views to show where Tags apply, and remove redundant direction labels from both management lists.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 18–24 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] Categories and Tags list labels omit generated direction text while preserving saved names verbatim, including an intentional ` - expense` or ` - income` suffix. Association and Archive information remains visible.
- [ ] The same independent Tag appears in both direction views. Renaming or archiving it in one view is reflected in the other.
- [ ] A Category-associated Tag appears in its Category’s direction. Add Tag offers Categories in the active direction and the Independent option.
- [ ] Archived Tags and their associations remain visible in the applicable views. Existing association, eligibility, and saved-reference rules are preserved.

## Verification

Extend classification persistence and accessibility UI tests to cover both directions, a shared independent Tag, direction-filtered creation, intentional suffixes, and archived associations.
