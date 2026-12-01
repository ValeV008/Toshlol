# Ticket 12 verification

## Devices and checks

Both connected devices were Android 10 / API 29 x86_64 AVDs: `emulator-5554` and `emulator-5556`.

| Check | Result | Evidence |
| --- | --- | --- |
| JVM tests | 15 passed | `app/build/test-results/testDebugUnitTest/` |
| Python host tests | 15 passed | [Output](final-checks/python-host-tests-final.log) |
| Android lint, Kotlin formatting, app and Android-test APK builds | Passed | [Final Gradle run](final-checks/gradle-required-final-pass-3.log) |
| Overview persistence after process restart | Passed on both AVDs | [5554](final-checks/overview-persistence-final-5554/); [5556](final-checks/overview-persistence-final-5556/) |
| Unfiltered Android suite | 148/148 passed; 79 on 5554 and 69 on 5556; zero failures, errors, or skips | [Summary, test IDs, shard logs, and XML](full-android-verified/) |
| Integrated Android 10 journey | Passed on both AVDs | [Focused run](focused/integrated-android-10-both-avds-final.log) |

The final unfiltered run used the repository's two-shard runner:

```powershell
python .scratch/ui-reference-refresh/evidence/09/run_suite.py .scratch/ui-reference-refresh/evidence/12/full-android-verified
```

The runner's discovery set and shard union matched exactly, with no duplicate IDs.

## Screenshots

[Ticket 12 screenshots](screenshots/) include the normal Transfer form, reference entry, positive-amount validation, invalid endpoints, paired activity, Cash history, reserve history, and large-font entry.

## Focused journeys

`recordAndEditTransferThroughFullScreenEntry`, `transferEntryUsesReferenceAccountAndDatePickers`, `transferEntryRemainsUsableAtLargeFontScale`, `operateAdaptedSecondaryFlows`, and `preserveSelectedMonthFinanceAndTransferRules` were exercised during implementation. The full suite reran all tests against the final source.

## Preserved failures and fixes

- The first required Gradle run stopped at ktlint because explicit `Unit` returns were flagged as redundant. The repository's `ktlint:standard:no-unit-return` suppression was applied where the coding rules require explicit return types; the final Gradle run passed.
- The first unfiltered suite found an integrated test using obsolete `Source Account` / `Destination Account` labels. Updating those labels exposed duplicate “Account” wording in the choice semantics; the choice now forms “From Account Cash” / “To Account Reserve”. The integrated test verifies the updated field after the picker closes. Focused runs passed on both AVDs, and the final full suite passed.
- A parallel focused run had one account-creation setup timeout on `emulator-5556`. Its failure artifacts are retained under `baseline-failure`; the same journey passed in isolation and again in the final unfiltered run.
- Native JVM memory-allocation crash logs from early Gradle attempts are retained under `baseline-failure/gradle-native-memory`. Later Gradle runs used both AVDs stopped and constrained JVM settings and passed.

No manual TalkBack or Switch Access run is claimed. Automated in-app accessibility checks use Compose semantics.
