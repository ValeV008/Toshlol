# Ticket 10 verification

[Unsplit with a cancellable recombination draft](../../issues/10-unsplit-with-a-cancellable-recombination-draft.md) was reviewed against `4756906`.

## Host and focused checks

- `python -m unittest discover -s scripts -p 'test_*.py'` passed 15 tests. [Python output](final-checks/python.log)
- `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:ktlintCheck :app:assembleDebug :app:assembleDebugAndroidTest --console=plain` passed. The JVM suite ran 15 tests. Both debug APKs assembled. [Gradle output](final-checks/gradle.log) · [JVM reports](final-checks/jvm/) · [Lint report](final-checks/lint-results-debug.html)
- The Overview host check passed with Cash selected and with an explicitly empty selection after stopping and relaunching the app on `emulator-5556`. [Result and captures](overview-restart/) · [Host output](final-checks/overview.log)
- The final transaction repository class passed all 21 cases on `emulator-5554`. Its cases exercise the revised current total, rollback on failure or cancellation, stale retries, stable identity, Backup Overwrite, idempotent and newer-record Merge, compatible independent allocations, and atomic conflict rejection. [Android instrumentation output](final-checks/repository.log)

## Full Android 10 suite

`python .scratch/ui-reference-refresh/evidence/09/run_suite.py .scratch/ui-reference-refresh/evidence/10/full-android-ticket10` ran the complete connected suite across both requested AVDs. Unfiltered discovery found 146 tests. The two AndroidJUnitRunner shards passed all 146 with zero failures, errors, skipped tests, or duplicates. The test ID union matched discovery exactly.

| AVD | API | Passed |
| --- | --- | ---: |
| `xperia_xz2_compact` (`emulator-5554`) | 29 | 78 |
| `xperia_xz2_compact_2` (`emulator-5556`) | 29 | 68 |

[Suite result, XML, runner logs, device configuration, and APK hashes](full-android-ticket10/) · [Host suite output](final-checks/full-android.log)

## Captures

| Screen | Normal font | 1.6× font |
| --- | --- | --- |
| Part details and Unsplit action | [Normal](screenshots/unsplit-entry.png) | [Large](screenshots/unsplit-entry-large-font.png) |
| Draft with final metadata | [Normal](screenshots/unsplit-final-metadata.png) | [Large](screenshots/unsplit-final-metadata-large-font.png) |
| Discard confirmation | [Normal](screenshots/unsplit-discard.png) | [Large](screenshots/unsplit-discard-large-font.png) |
| Stale split validation | [Normal](screenshots/unsplit-validation.png) | [Large](screenshots/unsplit-validation-large-font.png) |
| Ordinary details and restored Split action | [Normal](screenshots/unsplit-result.png) | [Large](screenshots/unsplit-result-large-font.png) |
| Ordinary details amount and classification | [Normal](screenshots/unsplit-result-amount.png) | [Large](screenshots/unsplit-result-amount-large-font.png) |

Part details place Unsplit below the related rows. The draft uses the existing red Expense and green Income editor treatment with a fixed amount, currency code, Account, and date. Category, Tags, and Aa remain available for the final metadata. The twelve final captures came from the full run and frame the app surface or confirmation dialog. Automated accessibility verification used Compose semantics and actual Activity font scales. Manual TalkBack and Switch Access were outside the agreed verification scope. [Device settings before](device-settings-before.json) · [Device settings after](device-settings-after.json)

## Review and iteration

- The initial build required the installed Microsoft JDK 17 and local Android SDK path. The public repository test then compiled only after the Unsplit operation was added. The UI test reproduced the missing action before part details were wired. [Initial build](iterations/repository-red.log) · [Repository contract reproduction](iterations/repository-contract-red.log) · [UI reproduction and artifacts](iterations/ui-red-failures/)
- First UI runs reached the correct Budget values. Both cards showed EUR 60.00, and the card itself merged its child text in the accessibility tree. The corrected assertion selects the intended Budget card and checks its displayed spending. The next run exposed the shared Tag filter hiding the Income fixture, so the journey clears the filter before switching direction. [Budget failure and semantics](iterations/ui-second-emulator-5556-failures/) · [Income filter failure and semantics](iterations/ui-review-emulator-5556-failures/) · [Focused normal font run](iterations/candidate-emulator-5554.log) · [Focused large font run](iterations/candidate-emulator-5556.log)
- Independent standards and specification reviews flagged a competing re-split lineage, stale draft recovery, the displayed Account after Activity recreation, and accessible editor controls during Save. The fixes carry forward the original payment ID, refresh the draft's underlying ledger and choices after a stale refusal, render the captured Account, and disable actions during Save. The public tests reproduced both the earlier lineage defect and the older Backup conflict before they were fixed. A follow-up compatibility check verifies that independent payments can Merge even when the branches share retired split history. [Lineage regression](iterations/lineage-regression-red.log) · [Legacy conflict regression](iterations/legacy-backup-red.log) · [Final repository verification](final-checks/repository.log)
