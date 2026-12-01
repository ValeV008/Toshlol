# Ticket 11 verification

[Reference Categories and Tags management](../../issues/11-reference-categories-and-tags-management.md) was reviewed against `52280fa`.

## Layout and coverage

The approved reference adaptation uses the app's blue navigation header, selectable Categories and Tags tabs, flat white forms and rows, and an off-white background. Text identifies a Category's direction and a Tag's association. Management uses the existing forms and stable classification identities. The Accounts destination owns the Account editor.

The API 29 Compose journeys cover both tabs, creation, renaming, cancelling an edit, archiving, validation, and Activity recreation. They assert the selected destination and archived choices in open Transaction pickers. A public Room test closes and reopens the database, then checks the renamed and archived references on an ordinary Transaction and a classified split part. A restricted Budget still counts EUR 17.50 and excludes the unclassified EUR 3.00 part. The existing Backup and system document picker journeys remain in the full suite.

## Host and focused checks

- `python -m unittest discover -s scripts -p 'test_*.py'` passed 15 tests. [Python output](final-checks/python.log)
- `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:ktlintCheck :app:assembleDebug :app:assembleDebugAndroidTest --console=plain` passed. The JVM suite ran 15 tests. Both debug APKs assembled. [Gradle output](final-checks/gradle-finished.log) · [JVM reports](final-checks/jvm/) · [Lint report](final-checks/lint-results-debug.html)
- The Overview host check passed with Cash selected and with an explicitly empty selection after stopping and relaunching the app on `emulator-5556`. [Result and captures](overview-restart-final/) · [Host output](final-checks/overview-final.log)
- The two focused large-font tests passed on `emulator-5554` after the direction controls were made responsive. They assert selected tabs, focusable controls, minimum touch heights, a complete Expense label, access to archived rows, and visible empty and error states. The Compose test override sets content font scale to 2×. [Runner output](final-checks/large-font.log)

## Full Android 10 suite

`python .scratch/ui-reference-refresh/evidence/09/run_suite.py .scratch/ui-reference-refresh/evidence/11/full-android-ticket11-final` ran the complete connected suite across the two requested AVDs. Unfiltered discovery found 147 tests. The two AndroidJUnitRunner shards passed all 147 with zero failures, errors, skipped tests, or duplicates. The test ID union matched discovery exactly.

| AVD | API | Passed |
| --- | --- | ---: |
| `xperia_xz2_compact` (`emulator-5554`) | 29 | 78 |
| `xperia_xz2_compact_2` (`emulator-5556`) | 29 | 69 |

[Suite result, XML, logs, device configuration, and APK hashes](full-android-ticket11-final/) · [Host suite output](final-checks/full-android-final.log) · [Device settings before](device-settings-before.json) · [Device settings after](device-settings-after.json)

## Captures

| Screen | Normal font | 2× content font |
| --- | --- | --- |
| Categories | [Populated](screenshots/categories-populated.png) | [Form and rows](screenshots/categories-large-font.png) |
| Tags | [Populated](screenshots/tags-populated.png) | [Form](screenshots/tags-large-font.png) |
| Empty Categories and required-name validation | [Empty](screenshots/categories-empty.png) · [Validation](screenshots/categories-validation.png) | [Empty and validation](screenshots/categories-empty-validation-large-font.png) |
| Empty Tags | [Empty](screenshots/tags-empty.png) | [Empty](screenshots/tags-empty-large-font.png) |
| Archived entries | | [Categories](screenshots/categories-archived-large-font.png) · [Tags](screenshots/tags-archived-large-font.png) |

Eleven captures frame the management surface on API 29. Automated accessibility verification used Compose semantics. Manual TalkBack and Switch Access were outside the agreed verification scope.

## Reviews and focused failures

- The test-first build ran the new journey against the previous screen. It failed because the Categories tab was missing. [Runner output](iterations/red-ui.log) · [Failure screenshot and semantics](iterations/red-ui-failures/)
- Kotlin formatting reported an overlong association label. The list and choices now share the same direction and archive text. [Formatting output](iterations/first-build.log) · [Passing rebuild](iterations/second-build.log)
- The first UI run tried to change tabs while a classification save still disabled the controls. The isolated test reproduced it. Test navigation now waits for an enabled tab. [Failure screenshot and semantics](iterations/first-5554-failures/) · [Isolated reproduction](iterations/disabled-tab-repro.log)
- Two existing journeys moved from the duplicate Account card to the Accounts destination. The initial test navigation waited for a zero balance, which neither updated Account had. Both failures showed the Accounts destination with the real balances. Test navigation now waits for the Active tab and the journeys still assert their specific balances. [Runner output](iterations/first-emulator-5556.log) · [Failure screenshots and semantics](iterations/first-5556-final-failures/)
- The independent standards and specification reviews flagged duplicate controls and helpers, the drawer's current-section announcement, and incomplete assertions for draft cancellation, reopened archives, and the live Transaction pickers. The changes share the action controls, wait for the classification screen to close, announce one current destination, and exercise those behaviors through their public UI or repository interfaces.
- The first large-font capture showed Expense breaking inside the word. The direction options now use natural widths and move as complete controls when space is limited. The test asserts the rendered Expense label uses one line. [Before capture](iterations/direction-wrap-before.png) · [Focused runner output](final-checks/large-font.log)

## Full-suite iterations

- The first full run exposed an Activity recreation race in the monthly ledger test. The test requested recreation while Android was already recreating the Activity after a font change. Another ledger test asserted the all-account switch before Compose displayed its new state. Its failure capture shows the switch subsequently selected and the ledger repopulated. The two original methods passed in an isolated run on the same APKs. The revised tests wait for the applied Activity font scale and the expected switch state. Both revised methods passed together on API 29. [Initial instrumentation report](full-android-ticket11/TEST-emulator-5556.xml) · [Isolated original methods](iterations/first-full-ledger-repro.log) · [Fixed methods](final-checks/ledger-fixed.log)
- The integrated test opened Android Documents and selected Downloads. The next Back action closed the picker, and Settings reported a canceled export. The test now waits for the Save control in the Documents package and reserves Back for the expressly canceled export and import. The isolated integrated test passed with the revised picker interaction. [Initial instrumentation report](full-android-ticket11/TEST-emulator-5554.xml) · [Initial picker failure](full-android-ticket11/emulator-5554-failures/) · [Fixed integration test](final-checks/picker-fixed.log)
- Kotlin formatting raced the import-order check when both were invoked together after the test fixes. Running the checks after formatting completed passed against the final sources. [Initial check](final-checks/gradle-recheck.log) · [Final Gradle result](final-checks/gradle-verified.log)
- The second full run caught a Category direction press on a disabled radio during Save. Classification input, direction, association, and archive interactions now wait for enabled controls. The rerun also showed that waiting for a switch assertion after a font change could still race the Activity's refresh. The updated ledger journey saves and verifies both Account IDs before changing font, then checks the restored monthly total and switch state at the larger scale. The three affected focused journeys passed. [Direction failure](full-android-ticket11-verified/emulator-5554-failures/) · [Ledger failure](full-android-ticket11-verified/emulator-5556-failures/) · [Focused rerun](final-checks/classification-and-ledger-final.log)
