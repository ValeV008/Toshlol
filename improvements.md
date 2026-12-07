* use icon https://icons8.com/icon/YNEK5aafDt1g/safe for the app.
* Everywere where amount in euro is shown, use "X €" instead of "EUR X" (e.g. on Overview page the Account section).
* make left pullout menu same UI as right one (not to cover whole screen, use black text, put 'close' item to close the menu).
* in right pullout menu, remove "Closing balance - " repeatable text under accounts. Put balance amount in same line as account name and position to the right, next to the on/off button).
* Overview page: for "budget progress" section show budget bar (see UI_pics_new\budget_overview.jpg). Remove showing budget descrption - accounts, categories and tags.
* Expenses page: move expense amount for this month one line above, on the same line as selected accounts.
* Incomes page: move income amount for this month one line above, on the same line as selected accounts.
* Budgets page: Remove showing budget descrption - accounts, categories and tags. Change UI to be more in line as shown on UI_pics_new\budget_overview.jpg
* Categories & Tags page: add confirmation dialog when archiving category or tag

** Categories subpage: remove " - expense" and " - income" substring from categories names from the shown list.

** Tags subpage: use similar split for income and expense tags as we have in Categories subpage (Direction section with selectable Income/Expense, ...). Also remove " - expense" and " - income" substring from tags names from the shown list.
* Accounts page: 1. I can't edit account type - check if this limitation is written in specs, or if we can implement the functionality to edit account type. 2. Put confirmation dialog on when user clicks to archieve an account. 3. remove "view [account] history"