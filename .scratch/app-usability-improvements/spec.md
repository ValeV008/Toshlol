# App Usability Improvements

Status: ready-for-agent

## Problem Statement

Common Toshlol screens are harder to scan than they need to be. Euro amounts sometimes start with `EUR`, the two drawers look different, and each Account balance takes a second line in the right drawer. The Expenses and Incomes headers stack information that can often fit in one row. Budget cards give scope details the user only needs when configuring a Budget.

The user cannot correct an active Account’s type. Archive actions take effect immediately, and repeated direction labels make the Categories and Tags lists harder to read. The Tags list also lacks the Categories list’s direction control. Android Back can background the app from an inner page such as Account history, leaving the user without the expected route back to Accounts and Overview. The user also wants the linked Safe artwork as the launcher icon for their private install.

## Solution

Make amounts, drawers, and monthly headers consistent. Use compact Budget cards in Overview and Budgets, with spending progress and a single remaining or overspent amount. Make Account corrections and Archive actions deliberate, organize Tags by where they can be used, and keep read-only history accessible for Archived Accounts. Give Android Back a consistent path through open controls and detail screens to Overview, where a further press backgrounds the app. Use the linked Safe artwork for the Android launcher.

## User Stories

1. As a Toshlol user, I want displayed euro amounts such as `42.50 €`, `-42.50 €`, and `0.00 €` to use the same format, so that I can scan numbers consistently across the app.
2. As a Toshlol user, I want amount fields to remain numeric and currency selectors to show ISO codes, so that entering money and choosing a currency remain familiar.
3. As a Toshlol user, I want the left drawer to match the right drawer’s width, light background, dark text, and top Close action, so that I can dismiss either drawer predictably and still see part of the underlying screen.
4. As a Toshlol user, I want each Account’s signed Closing balance next to its selection switch, so that I can compare balances while choosing Accounts.
5. As a Toshlol user, I want long Account names and large text to wrap where needed, so that I can still read balances and reach selection controls.
6. As a Toshlol user, I want the Expenses total beside the selected Accounts, so that I can see what my selection spent in the selected month at a glance.
7. As a Toshlol user, I want the Incomes total beside the selected Accounts, so that I can see what my selection earned in the selected month at a glance.
8. As a Toshlol user, I want Budget cards on Overview and Budgets to show the Budget name, limit, and progress, so that I can compare Budgets quickly.
9. As a Toshlol user, I want Budget cards to show what is left or how far I overspent, so that I can understand the result without subtracting amounts myself.
10. As a Toshlol user, I want the selected Budget month visible in the screen header, so that I know which period all the cards represent.
11. As a Toshlol user, I want to see a Budget’s Accounts, Categories, and Tags when I configure it, so that I can verify what contributes to its spending.
12. As a Toshlol user, I want to correct an active Account’s type in its editor, so that I can fix a setup mistake without creating a replacement Account.
13. As a Toshlol user, I want changing an Account’s type to preserve its financial history, balance, and Budget memberships, so that a label correction does not change my finances.
14. As a Toshlol user, I want a simpler Active Account list, so that the list emphasizes management actions.
15. As a Toshlol user, I want an explicit View history action for an Archived Account, so that I can still review its past activity after it leaves the main Account selector.
16. As a Toshlol user, I want to confirm before archiving an Account, Category, or Tag, so that an accidental tap does not remove it from new use.
17. As a Toshlol user, I want Archive confirmations to name the item and explain the effect, so that I know which item I am archiving and what happens to past records.
18. As a Toshlol user, I want direction to come from the Categories and Tags list controls, so that I do not have to read the same direction beside each item.
19. As a Toshlol user, I want saved Category and Tag names displayed as entered, so that intentional suffixes remain recognizable.
20. As a Toshlol user, I want Income and Expense views in Tags, so that I can find Tags according to where I can use them.
21. As a Toshlol user, I want the same independent Tag in both direction views, so that a rename or Archive from either view applies consistently to that Tag.
22. As a Toshlol user, I want a Category-associated Tag to appear in its Category’s direction, so that each tab reflects which Tags are applicable.
23. As a Toshlol user, I want Add Tag to offer Categories from the current direction and an Independent option, so that I can create a scoped or reusable Tag without leaving the tab.
24. As a Toshlol user, I want archived Tags and their Category associations to stay visible in the applicable tabs, so that I can still understand existing classifications.
25. As a Toshlol user, I want Android Back to close the open dialog, drawer, picker, or editor first, so that I stay on the page I was using.
26. As a Toshlol user, I want Android Back from history opened under Accounts → Archived to return to the Archived tab, so that I can resume where I left off.
27. As a Toshlol user, I want Android Back from history opened on Overview to return there, so that I can continue reviewing my summary.
28. As a Toshlol user, I want Android Back from a main page to return directly to Overview, so that the route home works regardless of which page I previously visited.
29. As a Toshlol user, I want Android Back to background the app only from the fully visible Overview, so that it does not unexpectedly leave the app while I am navigating.
30. As a Toshlol user, I want the Safe launcher icon on my private Android install, so that I can recognize the app on my device.

## Implementation Decisions

- Apply the trailing euro symbol, separated by a space, to all read-only euro amounts. Preserve existing number precision, sign, and decimal formatting. Editable amounts remain numeric, currency selectors and other ISO labels retain their codes, and non-euro display follows its existing convention.
- Match the left navigation drawer to the right Account drawer’s width and visual treatment. Keep the existing destinations and put Close at the top. In the right drawer, show the selected month’s signed Closing balance right-aligned near each Account switch and remove the repeated balance label. The All accounts row remains a selection control without an amount.
- On Expenses and Incomes, use the existing total for the selected Accounts and selected month. Put it to the right of the Account names when space permits, with wrapping at narrow widths or large font sizes.
- Use a compact shared Budget card on Overview and Budgets. Pair the name with the limit. Display a bar proportional to spending divided by the limit, capped at full, and one textual status for the amount left or overspent. At the limit the bar is full and the amount left is zero. Above it the bar stays full and the status gives the positive overspent amount. Use the selected month in the header without repeating it on each card. Keep Budget scope details available in the editor and preserve existing Budget matching, recurrence, overlap, and legacy Budget behavior.
- Allow type changes in the active Account editor with the current type selected and the existing four choices. Save by the same Account identity. Transactions, Transfers, Opening balance, Closing balance, and Budget references retain their existing semantics. Preserve the existing archived read-only policy and Backup compatibility.
- Remove the dedicated history action from the Active Accounts list. Keep an explicit View history action under Archived and keep the existing Overview entry point. Archived history stays read-only.
- Ask for confirmation before invoking the existing Archive operation for an Account, Category, or Tag. Name the item, explain that past references remain and new use is prevented, and offer Cancel and Archive. Dismissal behaves like Cancel.
- Use a Direction control for Tags like the Categories control. Filter Category-associated Tags by the direction of their Category, including existing archived records in their applicable lists. Show independent Tags in both directions as the same records. For new Tags, limit the Category options to the active direction and offer Independent. Preserve existing association rules when editing. Remove generated direction adornments from list labels and keep the saved names, association information, and archive indicators.
- Route Android system Back through the active UI layer first. Follow its current Cancel or Close behavior, then return from detail screens to their origin. From an unobstructed main destination, go directly to Overview regardless of drawer navigation history. Allow the Android default background behavior from fully visible Overview. In particular, history from Archived returns to the Archived tab before a second Back goes to Overview. Keep existing in-app navigation actions consistent with these destinations.
- Use the linked Bubbles-style Safe artwork as the Android launcher icon for the private install.

## Testing Decisions

- Use the existing Android instrumentation UI seam with Compose semantics and UiAutomator. Drive the normal user entry points and assert visible behavior, selection, and persistence. Simulate Android Back through the device instead of tapping an app toolbar button. Use public repository or Backup tests only where they directly verify persistence or compatibility and the UI would give weaker evidence.
- Use the existing integrated Android 10 navigation and Backup UI tests as system Back prior art. Cover Accounts → Archived → history → Archived → Overview → background, and Overview → history → Overview. Also verify Back on main destinations, with a drawer and an editor open, and with an Archive confirmation open so the item remains active.
- Use the existing Transaction flow and Account selection tests to verify that an active Account type change persists after reopening with the same balance and history, that Account selection and existing Budget scope are preserved, and that Archived history stays accessible and read-only.
- Use existing classification persistence and accessibility tests to exercise both Tag directions, shared independent Tags, association choices, labels for archived items, and cancellation and confirmation for Archive. Include a literal direction suffix in a saved name alongside ordinary names to verify the distinction.
- Extend the existing ledger, Overview, Backup UI, and Budget UI assertions where affected by euro formatting. Cover signed and zero amounts, amount input, the selected month and Account scope, and examples with non-euro currency. Exercise Budget cards below, at, and above the limit, and verify that scope remains available in the editor and independent of the right drawer’s selection.
- Check the drawers and affected headers and cards at normal and large font sizes. Verify a long Account name and a signed balance can coexist with the switch. Check the launcher icon on an installed Android build.

## Out of Scope

- Google Play publication and store listing work.
- New Budget models, pace markers, non-monthly grouping, and changes to Budget calculations or saved scope.
- A separate direction field for Tags, duplicated independent Tags, and changes to saved classification names or Backup formats.
- A new ledger history feature, changes to financial calculations, or a new deletion or Archive policy.

## Further Notes

- This spec supersedes the earlier requirement to preserve Account type during edits and the earlier Budget card scope presentation. It retains stable identities, existing financial semantics, and read-only archived history.
- Use the Budget visual reference for card hierarchy and the placement of the status and bar. The progress calculation, labels, and repeated month treatment follow the decisions above. [Budget reference](../../UI_pics_new/budget_overview.jpg)
- The original proposals and the selected icon remain available for context. [Improvements](../../improvements.md) · [Icons8 Safe artwork](https://icons8.com/icon/YNEK5aafDt1g/safe)
