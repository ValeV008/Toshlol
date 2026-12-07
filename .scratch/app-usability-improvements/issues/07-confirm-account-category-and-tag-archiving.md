# 07: Confirm Account, Category, and Tag archiving

Status: resolved

Blocked by: None (can start immediately)

## What to build

Let users review an Archive action before it takes effect.

## Parent-spec requirements

[User stories](../spec.md#user-stories) 15–17 and 25; the [Archive implementation decision](../spec.md#implementation-decisions) and [Archive/system Back testing decisions](../spec.md#testing-decisions).

## Observable acceptance criteria

- [x] Archiving an Account, Category, or Tag opens a confirmation that names the item and says that past references remain while new use is prevented. `TransactionFlowTest#reviewEmptyAccountBeforeAndAfterArchiving`, `CategoryTagAccessibilityTest#cancelAndConfirmCategoryAndTagArchive`.
- [x] **Cancel**, Android Back, and other supported dialog dismissal leave the targeted item active and return to the underlying view. The same Account flow exercises Cancel and Android system Back; the classification UI test exercises Cancel for Category and Tag.
- [x] **Archive** applies the existing Archive behavior. Past records, relevant Budget scope, and archived Account history remain accessible under the existing rules. `TransactionFlowTest#verifyCategoryAndTagArchivePreservesClassificationReferences`, `TransactionFlowTest#accountManagementWrapsArchiveActionAndKeepsArchivedHistoryReadOnly`.

## Verification

`TransactionFlowTest` covers Account cancellation, Android system Back, confirmation, and archived history. `CategoryTagAccessibilityTest` and TransactionFlowTest classification journeys cover Category and Tag cancellation and confirmation, existing Transaction/Budget references, and retained archived Account history. Drive system Back with UiAutomator.

## Answer

Accounts, Categories, and Tags now require confirmation before archiving. The dialog names the item and explains its effect on past records and future use; Cancel and Android Back dismiss it, and existing archive behavior runs only after confirmation. UI coverage checks retained history and Transaction/Budget references.
Final integration verification on emulator-5554 (Android 10/API 29): Python host tests passed 15/15; `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:ktlintCheck`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passed. The host-driven Overview persistence check passed for selected and empty account selections; evidence is in `build/overview-persistence/20261207T160631383252Z`. The unfiltered `:app:connectedDebugAndroidTest --console=plain` run passed 157/157 with zero failures, errors, or skips. Reports are under `app/build/reports/androidTests/connected/debug/` and `app/build/outputs/androidTest-results/connected/debug/`.
