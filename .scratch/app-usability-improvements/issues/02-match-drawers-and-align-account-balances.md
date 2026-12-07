# 02: Match the drawers and align Account balances

Status: ready-for-agent

Blocked by: None (can start immediately)

## What to build

Give the navigation and Account drawers a consistent appearance and make Account balances easy to scan alongside their switches.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 3–5 and the applicable [implementation decisions](../spec.md#implementation-decisions) and [testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [ ] The left drawer matches the right drawer’s width, light background, dark text, and top **Close** action. Existing destinations remain accessible.
- [ ] Each active Account row displays its selected month’s signed Closing balance right-aligned near its switch, with no repeated Closing balance label. **All accounts** remains a selection control without an amount.
- [ ] Long Account names can wrap so the balance and switch are readable and reachable at narrow widths and large font sizes.

## Verification

Extend the Overview Account selection and accessibility UI tests. Check a month change, a signed balance, both Close actions, and a long name at large font size.
