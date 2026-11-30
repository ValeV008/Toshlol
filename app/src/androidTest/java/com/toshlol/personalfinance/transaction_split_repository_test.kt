@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.AppDatabase
import com.toshlol.personalfinance.data.BackupImportMode
import com.toshlol.personalfinance.data.BackupImportOutcome
import com.toshlol.personalfinance.data.CategoryDraft
import com.toshlol.personalfinance.data.FinanceBackup
import com.toshlol.personalfinance.data.FinanceBackupCodec
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.RecurringBudgetDraft
import com.toshlol.personalfinance.data.RoomBackupExporter
import com.toshlol.personalfinance.data.RoomBackupImporter
import com.toshlol.personalfinance.data.RoomRecurringBudgetRepository
import com.toshlol.personalfinance.data.RoomTransactionRepository
import com.toshlol.personalfinance.data.TagDraft
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.TransactionDraft
import com.toshlol.personalfinance.data.TransactionSplitDraft
import com.toshlol.personalfinance.data.TransactionSplitPartDraft
import com.toshlol.personalfinance.data.projectMonthlyOverview
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TransactionSplitRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun createExactTransactionSplitForBothDirections(): Unit =
        runTest {
            val database: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
            try {
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
                val account: Account = fixtures.createFirstAccount()
                TransactionDirection.entries.forEach { direction: TransactionDirection ->
                    val original: FinanceTransaction =
                        fixtures.transactions
                            .save(
                                TransactionDraft(
                                    accountId = account.id,
                                    amountMinor = 6000,
                                    direction = direction,
                                    date = 20000,
                                    note = "Original",
                                ),
                            ).first { it.direction == direction }
                    fixtures.transactions.createSplit(
                        TransactionSplitDraft(
                            original.id,
                            original.updatedAt,
                            listOf(
                                TransactionSplitPartDraft(4000, note = "First"),
                                TransactionSplitPartDraft(2000, note = "Second"),
                            ),
                        ),
                    )
                    val actualParts: List<FinanceTransaction> =
                        fixtures.transactions.loadTransactions().filter {
                            it.direction == direction
                        }
                    assertEquals(listOf(2000L, 4000L), actualParts.map { it.amountMinor }.sorted())
                    assertEquals(6000L, actualParts.sumOf { it.amountMinor })
                    assertEquals(setOf("First", "Second"), actualParts.map { it.note }.toSet())
                    assertNotNull(actualParts.first().splitGroupId)
                    assertEquals(1, actualParts.map { it.splitGroupId }.distinct().size)
                    assertEquals(2, fixtures.transactions.loadRelatedParts(original.id).size)
                }
            } finally {
                database.close()
            }
        }

    @get:Rule
    val migrationHelper: MigrationTestHelper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            AppDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )

    @Test
    fun cancelOrFailGroupOperationWithoutPartialChanges(): Unit =
        runTest {
            val database: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
            try {
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
                val account: Account = fixtures.createFirstAccount()
                val original: FinanceTransaction =
                    fixtures.transactions
                        .save(
                            TransactionDraft(
                                accountId = account.id,
                                amountMinor = 6000,
                                direction = TransactionDirection.EXPENSE,
                                date = 20000,
                                note = "Keep me",
                            ),
                        ).single()
                val baseline: FinanceBackup = exportSnapshot(database)
                val invalidAmounts: List<List<Long?>> =
                    listOf(
                        listOf(null, 6000),
                        listOf(0, 6000),
                        listOf(-1, 6001),
                        listOf(4000, 1000),
                        listOf(6000),
                        listOf(Long.MAX_VALUE, 1),
                    )
                invalidAmounts.forEach { amounts ->
                    try {
                        fixtures.transactions.createSplit(
                            TransactionSplitDraft(original.id, original.updatedAt, amounts.map { TransactionSplitPartDraft(it) }),
                        )
                        fail("Invalid split committed")
                    } catch (_: IllegalArgumentException) {
                        assertEquals(baseline, exportSnapshot(database))
                    } catch (_: ArithmeticException) {
                        assertEquals(baseline, exportSnapshot(database))
                    }
                }
                val failingRepository: RoomTransactionRepository =
                    RoomTransactionRepository(database, beforeSplitCommit = { throw IOException("Injected commit failure") })
                try {
                    failingRepository.createSplit(createDraft(original))
                    fail("Storage failure committed")
                } catch (_: IOException) {
                    assertEquals(baseline, exportSnapshot(database))
                }
                val staleDraft: TransactionSplitDraft = createDraft(original).copy(expectedUpdatedAt = original.updatedAt - 1)
                try {
                    fixtures.transactions.createSplit(staleDraft)
                    fail("Stale draft committed")
                } catch (_: IllegalArgumentException) {
                    assertEquals(baseline, exportSnapshot(database))
                }
                fixtures.transactions.createSplit(createDraft(original))
                val splitSnapshot: FinanceBackup = exportSnapshot(database)
                val part: FinanceTransaction = fixtures.transactions.loadTransactions().first()
                try {
                    fixtures.transactions.delete(part.id)
                    fail("Ordinary delete accepted a part")
                } catch (_: IllegalArgumentException) {
                    assertEquals(splitSnapshot, exportSnapshot(database))
                }
                try {
                    fixtures.transactions.save(TransactionDraft(part.id, part.accountId, 1000, part.direction, part.date, "Unsafe edit"))
                    fail("Ordinary edit accepted a part")
                } catch (_: IllegalArgumentException) {
                    assertEquals(splitSnapshot, exportSnapshot(database))
                }
            } finally {
                database.close()
            }
        }

    @Test
    fun matchPartsToCategoryFiltersAndBudgets(): Unit =
        runTest {
            val database: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
            try {
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
                val account: Account = fixtures.createFirstAccount()
                val month: YearMonth = YearMonth.now()
                val foodId: String =
                    fixtures.organization
                        .saveCategory(
                            CategoryDraft(name = "Groceries", direction = TransactionDirection.EXPENSE),
                        ).categories
                        .single()
                        .id
                val homeId: String =
                    fixtures.organization
                        .saveCategory(
                            CategoryDraft(name = "Household", direction = TransactionDirection.EXPENSE),
                        ).categories
                        .first {
                            it.name ==
                                "Household"
                        }.id
                val tagOne: String =
                    fixtures.organization
                        .saveTag(TagDraft(name = "Home"))
                        .tags
                        .single()
                        .id
                val tagTwo: String =
                    fixtures.organization
                        .saveTag(TagDraft(name = "Weekend"))
                        .tags
                        .first { it.name == "Weekend" }
                        .id
                val original: FinanceTransaction =
                    fixtures.transactions
                        .save(
                            TransactionDraft(
                                accountId = account.id,
                                amountMinor = 6000,
                                direction = TransactionDirection.EXPENSE,
                                date = LocalDate.now().toEpochDay(),
                                note = null,
                            ),
                        ).single()
                val balanceBefore: Long =
                    fixtures.accounts
                        .loadSetup()
                        .accounts
                        .single()
                        .balanceMinor
                fixtures.transactions.createSplit(
                    TransactionSplitDraft(
                        original.id,
                        original.updatedAt,
                        listOf(
                            TransactionSplitPartDraft(4000, foodId, setOf(tagOne, tagTwo), "Food note"),
                            TransactionSplitPartDraft(2000, homeId, note = "Home note"),
                        ),
                    ),
                )
                val transactions: List<FinanceTransaction> = fixtures.transactions.loadTransactions()
                assertEquals(setOf(tagOne, tagTwo), transactions.first { it.categoryId == foodId }.tagIds.toSet())
                assertEquals(
                    balanceBefore,
                    fixtures.accounts
                        .loadSetup()
                        .accounts
                        .single()
                        .balanceMinor,
                )
                val summary: com.toshlol.personalfinance.data.MonthlyOverview =
                    projectMonthlyOverview(month, fixtures.accounts.loadSetup().accounts, transactions, emptyList(), setOf(account.id))
                assertEquals(6000L, summary.expenseMinor)
                assertEquals(4000L, summary.transactions.filter { it.categoryId == foodId }.sumOf { it.amountMinor })
                assertEquals(2000L, summary.transactions.filter { it.categoryId == homeId }.sumOf { it.amountMinor })
                val budgets: RoomRecurringBudgetRepository = RoomRecurringBudgetRepository(database)
                budgets.save(RecurringBudgetDraft(id = null, name = "All", limitMinor = 10000, accountIds = setOf(account.id)), month)
                budgets.save(
                    RecurringBudgetDraft(
                        id = null,
                        name = "Food",
                        limitMinor = 10000,
                        accountIds = setOf(account.id),
                        categoryIds = setOf(foodId),
                        tagIds = setOf(tagOne, tagTwo),
                    ),
                    month,
                )
                budgets.save(
                    RecurringBudgetDraft(
                        id = null,
                        name = "Home",
                        limitMinor = 10000,
                        accountIds = setOf(account.id),
                        categoryIds = setOf(homeId),
                    ),
                    month,
                )
                assertEquals(
                    mapOf("All" to 6000L, "Food" to 4000L, "Home" to 2000L),
                    budgets.load(month).associate {
                        it.name to
                            it.totals.spentMinor
                    },
                )
            } finally {
                database.close()
            }
        }

    @Test
    fun upgradeAndRoundTripTransactionSplitData(): Unit =
        runTest {
            val name: String = "split-migration-${UUID.randomUUID()}.db"
            try {
                migrationHelper.createDatabase(name, 9).use { database ->
                    database.execSQL("INSERT INTO app_settings VALUES (1, 'EUR')")
                    database.execSQL("INSERT INTO accounts VALUES ('cash', 'Cash', 'CASH', 1, 1, 0, 0, 0)")
                    database.execSQL("INSERT INTO transactions VALUES ('original', 'cash', 6000, 'EXPENSE', 20000, NULL, NULL, 1, 2)")
                }
                migrationHelper.runMigrationsAndValidate(name, 10, true, AppDatabase.MIGRATION_9_10).close()
                var database: AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
                val original: FinanceTransaction = RoomTransactionRepository(database).loadTransactions().single()
                assertEquals("original", original.id)
                assertEquals(null, original.splitGroupId)
                RoomTransactionRepository(database).createSplit(createDraft(original))
                val expected: FinanceBackup = exportSnapshot(database)
                database.close()
                database = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
                try {
                    assertEquals(expected, exportSnapshot(database))
                    assertEquals(2, RoomTransactionRepository(database).loadRelatedParts(original.id).size)
                    val restored: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
                    try {
                        val bytes: ByteArray = FinanceBackupCodec.encode(expected).toByteArray()
                        val importer: RoomBackupImporter = RoomBackupImporter(restored)
                        assertTrue(importer.import(bytes, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                        assertEquals(expected, exportSnapshot(restored))
                        assertTrue(importer.import(bytes) is BackupImportOutcome.Success)
                        assertEquals(expected, exportSnapshot(restored))
                    } finally {
                        restored.close()
                    }
                } finally {
                    database.close()
                }
            } finally {
                context.deleteDatabase(name)
            }
        }

    @Test
    fun reconcileSplitTransitionsWithoutDuplicatingMoney(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                assertTrue(importBackup(fixture.remote, fixture.split) is BackupImportOutcome.Success)
                assertEquals(6000L, RoomTransactionRepository(fixture.remote).loadTransactions().sumOf { it.amountMinor })
                assertTrue(importBackup(fixture.remote, fixture.ordinary) is BackupImportOutcome.Success)
                assertEquals(fixture.split, exportSnapshot(fixture.remote))
                val reordered: FinanceBackup =
                    fixture.split.copy(
                        transactionSplits =
                            fixture.split.transactionSplits.map {
                                it.copy(memberIds = it.memberIds.reversed())
                            },
                    )
                assertTrue(importBackup(fixture.remote, reordered) is BackupImportOutcome.Success)
                val newer: FinanceBackup =
                    fixture.split.copy(
                        transactions =
                            fixture.split.transactions.map {
                                it.copy(
                                    note = "Newer",
                                    amountMinor = if (it.amountMinor == 4000L) 4500L else it.amountMinor,
                                    updatedAt =
                                        it.updatedAt + 1,
                                )
                            },
                    )
                assertTrue(importBackup(fixture.remote, newer) is BackupImportOutcome.Success)
                assertEquals(newer, exportSnapshot(fixture.remote))
                assertEquals(
                    6500L,
                    RoomTransactionRepository(
                        fixture.remote,
                    ).loadRelatedParts(
                        fixture.ordinary.transactions
                            .single()
                            .id,
                    ).sumOf {
                        it.amountMinor
                    },
                )
            }
        }

    @Test
    fun rejectChangedMembershipAndInvalidReferencesAtomically(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val firstId: String =
                    fixture.split.transactions
                        .first()
                        .id
                val partial: FinanceBackup =
                    fixture.split.copy(
                        transactions = fixture.split.transactions.filter { it.id == firstId },
                        transactionSplits =
                            fixture.split.transactionSplits.map {
                                it.copy(
                                    memberIds = listOf(firstId),
                                    updatedAt = it.updatedAt + 1,
                                )
                            },
                    )
                assertTrue(importBackup(fixture.remote, partial) is BackupImportOutcome.Failure)
                assertEquals(fixture.split, exportSnapshot(fixture.remote))
                val invalid: FinanceBackup =
                    fixture.split.copy(
                        transactions = fixture.split.transactions.map { it.copy(accountId = "missing") },
                    )
                assertTrue(importBackup(fixture.remote, invalid, BackupImportMode.OVERWRITE) is BackupImportOutcome.Failure)
                assertEquals(fixture.split, exportSnapshot(fixture.remote))
                val divergent: FinanceBackup =
                    fixture.split.copy(
                        transactions = fixture.split.transactions.map { it.copy(note = "Conflicting") },
                    )
                assertTrue(importBackup(fixture.remote, divergent) is BackupImportOutcome.Failure)
                assertEquals(fixture.split, exportSnapshot(fixture.remote))
            }
        }

    @Test
    fun rollBackFailedOverwriteAndRestoreCompleteOrdinarySnapshot(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val failing: RoomBackupImporter =
                    RoomBackupImporter(fixture.remote, beforeCommit = { throw IOException("Injected failure") })
                assertTrue(
                    failing.import(
                        FinanceBackupCodec.encode(fixture.ordinary).toByteArray(),
                        BackupImportMode.OVERWRITE,
                    ) is BackupImportOutcome.Failure,
                )
                assertEquals(fixture.split, exportSnapshot(fixture.remote))
                assertTrue(importBackup(fixture.remote, fixture.ordinary, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                assertEquals(fixture.ordinary, exportSnapshot(fixture.remote))
            }
        }

    @Test
    fun restoreFreshAllocationWithRetiredLineageProvenance(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val originalGroup: com.toshlol.personalfinance.data.BackupTransactionSplit = fixture.split.transactionSplits.single()
                val reallocated: FinanceBackup =
                    fixture.split.copy(
                        transactions =
                            fixture.split.transactions.map {
                                it.copy(
                                    splitGroupId = "new-lineage",
                                    updatedAt = it.updatedAt + 2,
                                )
                            },
                        transactionSplits =
                            listOf(
                                originalGroup.copy(memberIds = emptyList(), updatedAt = originalGroup.updatedAt + 1),
                                originalGroup.copy(
                                    id = "new-lineage",
                                    createdAt = originalGroup.createdAt + 2,
                                    updatedAt = originalGroup.updatedAt + 2,
                                ),
                            ).sortedBy { it.id },
                    )
                assertTrue(importBackup(fixture.remote, reallocated, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                assertEquals(reallocated, exportSnapshot(fixture.remote))
                assertTrue(importBackup(fixture.remote, reallocated) is BackupImportOutcome.Success)
                assertTrue(importBackup(fixture.remote, fixture.split) is BackupImportOutcome.Failure)
                assertEquals(reallocated, exportSnapshot(fixture.remote))
            }
        }

    @Test
    fun rejectHistoricalOriginalAfterSoleSurvivorOrCompleteDeletion(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val survivorId: String =
                    fixture.split.transactions
                        .first {
                            it.id !=
                                fixture.ordinary.transactions
                                    .single()
                                    .id
                        }.id
                val survivor: FinanceBackup =
                    fixture.split.copy(
                        transactions = fixture.split.transactions.filter { it.id == survivorId },
                        transactionSplits =
                            fixture.split.transactionSplits.map {
                                it.copy(
                                    memberIds = listOf(survivorId),
                                    updatedAt =
                                        it.updatedAt + 1,
                                )
                            },
                    )
                assertTrue(importBackup(fixture.remote, survivor, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                assertTrue(importBackup(fixture.remote, fixture.ordinary) is BackupImportOutcome.Failure)
                assertEquals(survivor, exportSnapshot(fixture.remote))
                val deleted: FinanceBackup =
                    survivor.copy(
                        transactions = emptyList(),
                        transactionSplits =
                            survivor.transactionSplits.map {
                                it.copy(
                                    memberIds = emptyList(),
                                    updatedAt =
                                        it.updatedAt + 1,
                                )
                            },
                    )
                assertTrue(importBackup(fixture.remote, deleted, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                assertTrue(importBackup(fixture.remote, fixture.ordinary) is BackupImportOutcome.Failure)
                assertEquals(deleted, exportSnapshot(fixture.remote))
            }
        }

    @Test
    fun rejectDirectionChangeThroughRetiredLineage(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val retired: FinanceBackup =
                    fixture.split.copy(
                        transactions = emptyList(),
                        transactionSplits =
                            fixture.split.transactionSplits.map {
                                it.copy(
                                    memberIds = emptyList(),
                                    updatedAt =
                                        it.updatedAt + 1,
                                )
                            },
                    )
                assertTrue(importBackup(fixture.remote, retired, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                val incompatible: FinanceBackup =
                    fixture.split.copy(
                        transactions =
                            fixture.split.transactions.map {
                                it.copy(
                                    direction = "INCOME",
                                    splitGroupId = "income-lineage",
                                    updatedAt =
                                        it.updatedAt + 2,
                                )
                            },
                        transactionSplits =
                            fixture.split.transactionSplits.map {
                                it.copy(
                                    id = "income-lineage",
                                    direction = "INCOME",
                                    updatedAt =
                                        it.updatedAt + 2,
                                )
                            },
                    )
                assertTrue(importBackup(fixture.remote, incompatible) is BackupImportOutcome.Failure)
                assertEquals(retired, exportSnapshot(fixture.remote))
            }
        }

    @Test
    fun importVersionFourWithoutFabricatingRelationships(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val legacy: String =
                    FinanceBackupCodec
                        .encode(fixture.ordinary)
                        .replace("\"schemaVersion\":5", "\"schemaVersion\":4")
                        .replace(",\"transactionSplits\":[]", "")
                        .replace(",\"splitGroupId\":null", "")
                assertTrue(
                    RoomBackupImporter(
                        fixture.remote,
                    ).import(legacy.toByteArray(), BackupImportMode.OVERWRITE) is BackupImportOutcome.Success,
                )
                assertEquals(fixture.ordinary, exportSnapshot(fixture.remote))
                assertEquals(null, RoomTransactionRepository(fixture.remote).loadTransactions().single().splitGroupId)
            }
        }

    @Test
    fun rejectStaleAllocationAfterSameClockOrdinaryEdit(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                assertTrue(importBackup(fixture.remote, fixture.ordinary, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                val original: FinanceTransaction = RoomTransactionRepository(fixture.remote).loadTransactions().single()
                val repository: RoomTransactionRepository = RoomTransactionRepository(fixture.remote, currentTime = { original.updatedAt })
                val edited: FinanceTransaction =
                    repository
                        .save(
                            TransactionDraft(
                                original.id,
                                original.accountId,
                                original.amountMinor,
                                original.direction,
                                original.date,
                                "New note",
                            ),
                        ).single()
                assertTrue(edited.updatedAt > original.updatedAt)
                try {
                    repository.createSplit(createDraft(original))
                    fail("Stale allocation accepted")
                } catch (_: IllegalArgumentException) {
                    assertEquals(listOf(edited), repository.loadTransactions())
                }
            }
        }

    @Test
    fun cancelAllocationDuringCommitWithoutPartialChanges(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                assertTrue(importBackup(fixture.remote, fixture.ordinary, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                val entered: CompletableDeferred<Unit> = CompletableDeferred()
                val repository: RoomTransactionRepository =
                    RoomTransactionRepository(fixture.remote, beforeSplitCommit = {
                        entered.complete(Unit)
                        awaitCancellation()
                    })
                val original: FinanceTransaction = repository.loadTransactions().single()
                val operation: kotlinx.coroutines.Job = launch { repository.createSplit(createDraft(original)) }
                entered.await()
                operation.cancelAndJoin()
                assertEquals(fixture.ordinary, exportSnapshot(fixture.remote))
            }
        }

    @Test
    fun createThreePartsAndRejectInvalidClassificationWithoutPartialChanges(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                assertTrue(importBackup(fixture.remote, fixture.ordinary, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                val repository: RoomTransactionRepository = RoomTransactionRepository(fixture.remote)
                val original: FinanceTransaction = repository.loadTransactions().single()
                try {
                    repository.createSplit(
                        createDraft(
                            original,
                        ).copy(parts = listOf(TransactionSplitPartDraft(4000), TransactionSplitPartDraft(2000, tagIds = setOf("missing")))),
                    )
                    fail("Invalid second part committed")
                } catch (_: IllegalArgumentException) {
                    assertEquals(fixture.ordinary, exportSnapshot(fixture.remote))
                }
                repository.createSplit(
                    createDraft(
                        original,
                    ).copy(
                        parts = listOf(TransactionSplitPartDraft(1000), TransactionSplitPartDraft(2000), TransactionSplitPartDraft(3000)),
                    ),
                )
                assertEquals(3, repository.loadRelatedParts(original.id).size)
                assertEquals(6000L, repository.loadTransactions().sumOf { it.amountMinor })
            }
        }

    private data class SplitBackupFixture(
        val remote: AppDatabase,
        val ordinary: FinanceBackup,
        val split: FinanceBackup,
    )

    private suspend fun withSplitBackupFixture(block: suspend (SplitBackupFixture) -> Unit): Unit {
        val local: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val remote: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val fixtures: FinanceTestFixtures = FinanceTestFixtures(local)
            val account: Account = fixtures.createFirstAccount()
            val original: FinanceTransaction =
                fixtures.transactions
                    .save(
                        TransactionDraft(
                            accountId = account.id,
                            amountMinor = 6000,
                            direction = TransactionDirection.EXPENSE,
                            date = 20000,
                            note = null,
                        ),
                    ).single()
            val ordinary: FinanceBackup = exportSnapshot(local)
            assertTrue(importBackup(remote, ordinary) is BackupImportOutcome.Success)
            fixtures.transactions.createSplit(createDraft(original))
            val split: FinanceBackup = exportSnapshot(local)
            assertTrue(importBackup(remote, split) is BackupImportOutcome.Success)
            block(SplitBackupFixture(remote, ordinary, split))
        } finally {
            local.close()
            remote.close()
        }
    }

    private fun createDraft(original: FinanceTransaction): TransactionSplitDraft =
        TransactionSplitDraft(
            original.id,
            original.updatedAt,
            listOf(TransactionSplitPartDraft(4000, note = "First"), TransactionSplitPartDraft(2000, note = "Second")),
        )

    private suspend fun importBackup(
        database: AppDatabase,
        backup: FinanceBackup,
        mode: BackupImportMode = BackupImportMode.MERGE,
    ): BackupImportOutcome = RoomBackupImporter(database).import(FinanceBackupCodec.encode(backup).toByteArray(), mode)

    private suspend fun exportSnapshot(database: AppDatabase): FinanceBackup {
        var contents: String = ""
        RoomBackupExporter(database, { _, value -> contents = value }).exportTo(Uri.parse("content://test/split.json"))
        return FinanceBackupCodec.decode(contents)
    }
}
