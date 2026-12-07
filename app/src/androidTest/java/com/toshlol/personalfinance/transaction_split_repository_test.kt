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
import com.toshlol.personalfinance.data.AccountType
import com.toshlol.personalfinance.data.AppDatabase
import com.toshlol.personalfinance.data.BackupImportMode
import com.toshlol.personalfinance.data.BackupImportOutcome
import com.toshlol.personalfinance.data.CategoryDraft
import com.toshlol.personalfinance.data.FinanceBackup
import com.toshlol.personalfinance.data.FinanceBackupCodec
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.MonthlyOverview
import com.toshlol.personalfinance.data.RecurringBudgetDraft
import com.toshlol.personalfinance.data.RoomAccountRepository
import com.toshlol.personalfinance.data.RoomBackupExporter
import com.toshlol.personalfinance.data.RoomBackupImporter
import com.toshlol.personalfinance.data.RoomRecurringBudgetRepository
import com.toshlol.personalfinance.data.RoomTransactionRepository
import com.toshlol.personalfinance.data.TagDraft
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.TransactionDraft
import com.toshlol.personalfinance.data.TransactionSplitDraft
import com.toshlol.personalfinance.data.TransactionSplitPartDraft
import com.toshlol.personalfinance.data.TransactionUnsplitContext
import com.toshlol.personalfinance.data.TransactionUnsplitDraft
import com.toshlol.personalfinance.data.projectMonthlyOverview
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
                verifyUnsplitRollback(database, fixtures.transactions, part, splitSnapshot)
            } finally {
                database.close()
            }
        }

    private suspend fun verifyUnsplitRollback(
        database: AppDatabase,
        repository: RoomTransactionRepository,
        part: FinanceTransaction,
        baseline: FinanceBackup,
    ): Unit =
        kotlinx.coroutines.coroutineScope {
            val draft: TransactionUnsplitDraft = createUnsplitDraft(part, repository.loadRelatedParts(part.id))
            val invalidDrafts: List<TransactionUnsplitDraft> =
                listOf(
                    draft.copy(categoryId = "missing-category"),
                    draft.copy(tagIds = setOf("missing-tag")),
                    draft.copy(expectedPartVersions = draft.expectedPartVersions - part.id),
                    draft.copy(expectedContext = draft.expectedContext.copy(direction = TransactionDirection.INCOME)),
                )
            invalidDrafts.forEach { invalid ->
                try {
                    repository.unsplit(invalid)
                    fail("Invalid Unsplit committed")
                } catch (_: IllegalArgumentException) {
                    assertEquals(baseline, exportSnapshot(database))
                }
            }
            val failing: RoomTransactionRepository =
                RoomTransactionRepository(database, beforeSplitCommit = { throw IOException("Injected Unsplit failure") })
            try {
                failing.unsplit(draft)
                fail("Unsplit committed after a storage failure")
            } catch (_: IOException) {
                assertEquals(baseline, exportSnapshot(database))
            }
            val enteredCommit: CompletableDeferred<Unit> = CompletableDeferred()
            val cancellable: RoomTransactionRepository =
                RoomTransactionRepository(database, beforeSplitCommit = {
                    enteredCommit.complete(Unit)
                    awaitCancellation()
                })
            val operation: kotlinx.coroutines.Job = launch { cancellable.unsplit(draft) }
            enteredCommit.await()
            operation.cancelAndJoin()
            assertEquals(baseline, exportSnapshot(database))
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

    @Test
    fun editPartAndRecalculateCurrentTotal(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(fixture.remote)
                val before: List<FinanceTransaction> = fixtures.transactions.loadTransactions()
                val first: FinanceTransaction = before.first { it.note == "First" }
                val second: FinanceTransaction = before.first { it.note == "Second" }
                val account: Account =
                    fixtures.accounts
                        .loadSetup()
                        .accounts
                        .single { it.id == first.accountId }
                fixtures.accounts.saveAccount(
                    account.id,
                    account.name,
                    account.type,
                    openingBalanceMinor = 0,
                    openingBalanceDate = first.date,
                )
                val categoryId: String =
                    fixtures.organization
                        .saveCategory(CategoryDraft(name = "Food", direction = first.direction))
                        .categories
                        .single()
                        .id
                val tagId: String =
                    fixtures.organization
                        .saveTag(TagDraft(name = "Lunch", categoryId = categoryId))
                        .tags
                        .single()
                        .id
                val correction: TransactionDraft =
                    toEditDraft(first).copy(amountMinor = 4500, note = "Corrected", categoryId = categoryId, tagIds = setOf(tagId))
                fixtures.transactions.editSplitPart(correction, first.updatedAt)
                val reopened: List<FinanceTransaction> = RoomTransactionRepository(fixture.remote).loadRelatedParts(first.id)
                assertEquals(6500L, reopened.sumOf(FinanceTransaction::amountMinor))
                assertEquals(second, reopened.first { it.id == second.id })
                val corrected: FinanceTransaction = reopened.first { it.id == first.id }
                assertEquals(4500L, corrected.amountMinor)
                assertEquals("Corrected", corrected.note)
                assertEquals("Food", corrected.categoryName)
                assertEquals(listOf("Lunch"), corrected.tagNames)
                assertEquals(
                    -6500L,
                    fixtures.accounts
                        .loadSetup()
                        .accounts
                        .single()
                        .balanceMinor,
                )
                val month: YearMonth = YearMonth.from(LocalDate.ofEpochDay(first.date))
                val budgets: RoomRecurringBudgetRepository = RoomRecurringBudgetRepository(fixture.remote)
                budgets.save(
                    RecurringBudgetDraft(
                        id = null,
                        name = "Lunch",
                        limitMinor = 10000,
                        accountIds = setOf(first.accountId),
                        categoryIds = setOf(categoryId),
                        tagIds = setOf(tagId),
                    ),
                    month,
                )
                assertEquals(
                    4500L,
                    budgets
                        .load(month)
                        .single()
                        .totals.spentMinor,
                )
                val snapshot: FinanceBackup = exportSnapshot(fixture.remote)
                listOf(
                    correction.copy(direction = TransactionDirection.INCOME) to corrected.updatedAt,
                    correction.copy(amountMinor = Long.MAX_VALUE) to corrected.updatedAt,
                    correction to first.updatedAt,
                ).forEach { (invalid, version) ->
                    expectRejectedEdit(fixtures.transactions, invalid, version)
                    assertEquals(snapshot, exportSnapshot(fixture.remote))
                }
            }
        }

    @Test
    fun changeSharedAccountOrDateAtomically(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(fixture.remote)
                val accountRepository: RoomAccountRepository = RoomAccountRepository(fixture.remote)
                val destination: Account = accountRepository.createAccount("Savings", AccountType.BANK, 0, 0)
                val archived: Account = accountRepository.createAccount("Archived", AccountType.BANK, 0, 0)
                fixtures.accounts.archiveAccount(archived.id)
                val part: FinanceTransaction = fixtures.transactions.loadTransactions().first()
                val month: YearMonth = YearMonth.from(LocalDate.ofEpochDay(part.date))
                val nextMonth: YearMonth = month.plusMonths(1)
                val move: TransactionDraft = toEditDraft(part).copy(accountId = destination.id, date = nextMonth.atDay(1).toEpochDay())
                val baseline: FinanceBackup = exportSnapshot(fixture.remote)
                listOf(move.copy(accountId = archived.id), move.copy(accountId = "missing"), move.copy(date = Long.MAX_VALUE)).forEach {
                    expectRejectedEdit(fixtures.transactions, it, part.updatedAt)
                    assertEquals(baseline, exportSnapshot(fixture.remote))
                }
                val failing: RoomTransactionRepository =
                    RoomTransactionRepository(fixture.remote, beforeSplitCommit = { throw IOException("Injected shared edit failure") })
                try {
                    failing.editSplitPart(move, part.updatedAt)
                    fail("Failed edit committed")
                } catch (_: IOException) {
                    assertEquals(baseline, exportSnapshot(fixture.remote))
                }
                fixtures.transactions.editSplitPart(move, part.updatedAt)
                val reopened: List<FinanceTransaction> = RoomTransactionRepository(fixture.remote).loadRelatedParts(part.id)
                assertEquals(baseline.transactions.map { it.id }.toSet(), reopened.map { it.id }.toSet())
                assertEquals(setOf(destination.id), reopened.map { it.accountId }.toSet())
                assertEquals(setOf(move.date), reopened.map { it.date }.toSet())
                assertEquals(setOf("First", "Second"), reopened.map { it.note }.toSet())
                val accounts: List<Account> = fixtures.accounts.loadSetup().accounts
                val selection: Set<String> = setOf(part.accountId, destination.id)
                assertEquals(0L, accounts.first { it.id == part.accountId }.balanceMinor)
                assertEquals(-6000L, accounts.first { it.id == destination.id }.balanceMinor)
                assertEquals(0L, projectMonthlyOverview(month, accounts, reopened, emptyList(), selection).expenseMinor)
                assertEquals(6000L, projectMonthlyOverview(nextMonth, accounts, reopened, emptyList(), selection).expenseMinor)
                fixtures.accounts.archiveAccount(destination.id)
                val archivedSnapshot: FinanceBackup = exportSnapshot(fixture.remote)
                val archivedPart: FinanceTransaction = reopened.first { it.id == part.id }
                expectRejectedEdit(
                    fixtures.transactions,
                    toEditDraft(archivedPart).copy(accountId = part.accountId),
                    archivedPart.updatedAt,
                )
                try {
                    fixtures.transactions.deleteSplitPart(archivedPart.id, archivedPart.updatedAt)
                    fail("Archived history was deleted")
                } catch (_: IllegalArgumentException) {
                    assertEquals(archivedSnapshot, exportSnapshot(fixture.remote))
                }
            }
        }

    @Test
    fun deletePartAndNormalizeSoleSurvivor(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val repository: RoomTransactionRepository = RoomTransactionRepository(fixture.remote)
                val parts: List<FinanceTransaction> = repository.loadTransactions()
                val deleted: FinanceTransaction = parts.first { it.note == "Second" }
                val expected: FinanceTransaction = parts.first { it.note == "First" }.copy(splitGroupId = null)
                val failing: RoomTransactionRepository =
                    RoomTransactionRepository(fixture.remote, beforeSplitCommit = { throw IOException("Injected delete failure") })
                try {
                    failing.deleteSplitPart(deleted.id, deleted.updatedAt)
                    fail("Failed deletion committed")
                } catch (_: IOException) {
                    assertEquals(fixture.split, exportSnapshot(fixture.remote))
                }
                repository.deleteSplitPart(deleted.id, deleted.updatedAt)
                val reopened: RoomTransactionRepository = RoomTransactionRepository(fixture.remote)
                assertEquals(expected, reopened.loadTransactions().single())
                assertTrue(reopened.loadRelatedParts(expected.id).isEmpty())
                val survivorSnapshot: FinanceBackup = exportSnapshot(fixture.remote)
                try {
                    reopened.save(toEditDraft(expected).copy(date = Long.MAX_VALUE))
                    fail("Invalid survivor date committed")
                } catch (_: IllegalArgumentException) {
                    assertEquals(survivorSnapshot, exportSnapshot(fixture.remote))
                }
                val edited: FinanceTransaction = reopened.save(toEditDraft(expected).copy(note = "Ordinary")).single()
                assertNull(edited.splitGroupId)
                reopened.createSplit(
                    TransactionSplitDraft(
                        edited.id,
                        edited.updatedAt,
                        listOf(TransactionSplitPartDraft(1000), TransactionSplitPartDraft(3000)),
                    ),
                )
                assertEquals(setOf(1000L, 3000L), reopened.loadRelatedParts(expected.id).map { it.amountMinor }.toSet())
                assertEquals(2, exportSnapshot(fixture.remote).transactionSplits.size)
            }
        }

    @Test
    fun recombineEditedPartsIntoOneOrdinaryTransaction(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val repository: RoomTransactionRepository = RoomTransactionRepository(fixture.remote)
                val first: FinanceTransaction = repository.loadTransactions().first { it.note == "First" }
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(fixture.remote)
                val account: Account =
                    fixtures.accounts
                        .loadSetup()
                        .accounts
                        .single { it.id == first.accountId }
                fixtures.accounts.saveAccount(
                    account.id,
                    account.name,
                    account.type,
                    openingBalanceMinor = 0,
                    openingBalanceDate = first.date,
                )
                repository.editSplitPart(toEditDraft(first).copy(amountMinor = 4500), first.updatedAt)
                val related: List<FinanceTransaction> = repository.loadRelatedParts(first.id)
                val opened: FinanceTransaction = related.first { it.note == "Second" }
                val draft: TransactionUnsplitDraft = createUnsplitDraft(opened, related).copy(note = "Final note")
                val result: FinanceTransaction = repository.unsplit(draft).single()
                assertEquals(opened.id, result.id)
                assertEquals(opened.createdAt, result.createdAt)
                assertTrue(result.updatedAt > related.maxOf(FinanceTransaction::updatedAt))
                assertEquals(6500L, result.amountMinor)
                assertEquals(opened.direction, result.direction)
                assertEquals(opened.accountId, result.accountId)
                assertEquals(opened.date, result.date)
                assertEquals("Final note", result.note)
                assertNull(result.splitGroupId)
                assertEquals(emptyList<FinanceTransaction>(), repository.loadRelatedParts(opened.id))
                assertEquals(listOf(result), RoomTransactionRepository(fixture.remote).loadTransactions())
                val accounts: List<Account> = fixtures.accounts.loadSetup().accounts
                assertEquals(-6500L, accounts.single().balanceMinor)
                val month: YearMonth = YearMonth.from(LocalDate.ofEpochDay(result.date))
                val overview: MonthlyOverview =
                    projectMonthlyOverview(month, accounts, listOf(result), emptyList(), setOf(result.accountId))
                assertEquals(6500L, overview.expenseMinor)
                try {
                    repository.unsplit(draft)
                    fail("Unsplit replay committed")
                } catch (_: IllegalArgumentException) {
                    assertEquals(listOf(result), repository.loadTransactions())
                }
            }
        }

    @Test
    fun reconcileSplitTransitionsWithoutViolatingMergePolicy(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val repository: RoomTransactionRepository = RoomTransactionRepository(fixture.remote)
                val first: FinanceTransaction = repository.loadTransactions().first { it.note == "First" }
                repository.editSplitPart(toEditDraft(first).copy(amountMinor = 4500), first.updatedAt)
                val newDate: Long = first.date + 3
                val corrected: FinanceTransaction = repository.loadRelatedParts(first.id).first { it.id == first.id }
                repository.editSplitPart(toEditDraft(corrected).copy(date = newDate), corrected.updatedAt)
                val edited: FinanceBackup = exportSnapshot(fixture.remote)
                assertTrue(importBackup(fixture.remote, fixture.split, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                repeat(2) { assertTrue(importBackup(fixture.remote, edited) is BackupImportOutcome.Success) }
                assertEquals(edited, exportSnapshot(fixture.remote))
                assertEquals(6500L, repository.loadRelatedParts(first.id).sumOf { it.amountMinor })
                val moved: FinanceTransaction = repository.loadRelatedParts(first.id).first { it.id == first.id }
                repository.deleteSplitPart(moved.id, moved.updatedAt)
                val survivor: FinanceBackup = exportSnapshot(fixture.remote)
                assertTrue(importBackup(fixture.remote, edited) is BackupImportOutcome.Failure)
                assertEquals(survivor, exportSnapshot(fixture.remote))
                assertTrue(importBackup(fixture.remote, edited, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                assertTrue(importBackup(fixture.remote, survivor) is BackupImportOutcome.Failure)
                assertEquals(edited, exportSnapshot(fixture.remote))
                val failing: RoomBackupImporter =
                    RoomBackupImporter(fixture.remote, beforeCommit = { throw IOException("Injected restore failure") })
                assertTrue(
                    failing.import(
                        FinanceBackupCodec.encode(survivor).toByteArray(),
                        BackupImportMode.OVERWRITE,
                    ) is BackupImportOutcome.Failure,
                )
                assertEquals(edited, exportSnapshot(fixture.remote))
                assertTrue(importBackup(fixture.remote, survivor, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                repeat(2) { assertTrue(importBackup(fixture.remote, survivor) is BackupImportOutcome.Success) }
                assertEquals(survivor, exportSnapshot(fixture.remote))
                val restored: FinanceTransaction = repository.loadTransactions().single()
                assertEquals(2000L, restored.amountMinor)
                assertEquals(newDate, restored.date)
                assertNull(restored.splitGroupId)
                verifyUnsplitBackupTransitions(fixture, edited)
            }
        }

    private suspend fun verifyUnsplitBackupTransitions(
        fixture: SplitBackupFixture,
        edited: FinanceBackup,
    ): Unit {
        val database: AppDatabase = fixture.remote
        val repository: RoomTransactionRepository = RoomTransactionRepository(database)
        assertTrue(importBackup(database, edited, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
        val parts: List<FinanceTransaction> = repository.loadTransactions()
        val originalId: String =
            fixture.ordinary.transactions
                .single()
                .id
        val draft: TransactionUnsplitDraft = createUnsplitDraft(parts.first { it.id == originalId }, parts).copy(note = "Recombined")
        val result: FinanceTransaction = repository.unsplit(draft).single()
        val recombined: FinanceBackup = exportSnapshot(database)
        assertEquals(6500L, result.amountMinor)
        assertEquals("Recombined", result.note)
        assertTrue(importBackup(database, edited) is BackupImportOutcome.Failure)
        assertEquals(recombined, exportSnapshot(database))
        assertTrue(importBackup(database, edited, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
        assertTrue(importBackup(database, recombined) is BackupImportOutcome.Failure)
        assertEquals(edited, exportSnapshot(database))
        assertTrue(importBackup(database, recombined, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
        repeat(2) { assertTrue(importBackup(database, recombined) is BackupImportOutcome.Success) }
        assertEquals(recombined, exportSnapshot(database))
        assertEquals(listOf(result), RoomTransactionRepository(database).loadTransactions())
        assertTrue(importBackup(database, fixture.ordinary, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
        assertTrue(importBackup(database, recombined) is BackupImportOutcome.Success)
        assertEquals(listOf(result), repository.loadTransactions())
    }

    @Test
    fun rejectCompetingAllocationsAfterResplittingRecombinedTransaction(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val database: AppDatabase = fixture.remote
                val repository: RoomTransactionRepository = RoomTransactionRepository(database)
                val parts: List<FinanceTransaction> = repository.loadTransactions()
                val opened: FinanceTransaction = parts.first { it.note == "Second" }
                val result: FinanceTransaction = repository.unsplit(createUnsplitDraft(opened, parts)).single()
                repository.createSplit(createDraft(result))
                val resplit: FinanceBackup = exportSnapshot(database)
                assertTrue(importBackup(database, fixture.ordinary, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                repository.createSplit(createDraft(repository.loadTransactions().single()))
                val competing: FinanceBackup = exportSnapshot(database)
                val legacyResplit: FinanceBackup = emulateLegacyReallocation(resplit, result.id)
                listOf(resplit, legacyResplit).forEach { snapshot ->
                    assertTrue(importBackup(database, competing, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                    assertTrue(importBackup(database, snapshot) is BackupImportOutcome.Failure)
                    assertEquals(competing, exportSnapshot(database))
                    assertTrue(importBackup(database, snapshot, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                    assertTrue(importBackup(database, competing) is BackupImportOutcome.Failure)
                    assertTrue(importBackup(database, snapshot) is BackupImportOutcome.Success)
                    assertEquals(snapshot, exportSnapshot(database))
                    assertEquals(6000L, repository.loadTransactions().sumOf(FinanceTransaction::amountMinor))
                }
            }
        }

    @Test
    fun rejectAmbiguousLegacyReallocationsOfDifferentSurvivors(): Unit =
        runTest {
            withSplitBackupFixture { fixture ->
                val database: AppDatabase = fixture.remote
                val repository: RoomTransactionRepository = RoomTransactionRepository(database)
                assertTrue(importBackup(database, fixture.ordinary, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                val original: FinanceTransaction = repository.loadTransactions().single()
                repository.createSplit(
                    TransactionSplitDraft(
                        original.id,
                        original.updatedAt,
                        listOf(TransactionSplitPartDraft(3000), TransactionSplitPartDraft(2000), TransactionSplitPartDraft(1000)),
                    ),
                )
                val shared: FinanceBackup = exportSnapshot(database)
                val branches: List<FinanceBackup> =
                    listOf(1000L, 2000L).map { amount ->
                        createLegacyBranch(database, repository, shared, amount)
                    }
                branches.forEach { local ->
                    val competing: FinanceBackup = branches.first { it != local }
                    assertTrue(importBackup(database, local, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                    assertTrue(importBackup(database, local) is BackupImportOutcome.Success)
                    assertTrue(importBackup(database, competing) is BackupImportOutcome.Failure)
                    assertEquals(local, exportSnapshot(database))
                }
                verifyUnrelatedAllocationsMerge(database, repository)
                verifyNewSplitPaymentsMerge(database, repository, branches.last())
            }
        }

    private suspend fun verifyUnrelatedAllocationsMerge(
        database: AppDatabase,
        repository: RoomTransactionRepository,
    ): Unit {
        val part: FinanceTransaction = repository.loadTransactions().first()
        val additions: List<String> = listOf("Different payment", "Another payment")
        additions.forEach { note ->
            repository.save(
                TransactionDraft(accountId = part.accountId, amountMinor = 6000, direction = part.direction, date = part.date, note = note),
            )
        }
        val shared: FinanceBackup = exportSnapshot(database)
        val independent: List<FinanceBackup> =
            additions.map { note ->
                assertTrue(importBackup(database, shared, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                repository.createSplit(createDraft(repository.loadTransactions().first { it.note == note }))
                exportSnapshot(database)
            }
        assertTrue(importBackup(database, independent.first()) is BackupImportOutcome.Success)
        assertEquals(14000L, repository.loadTransactions().sumOf(FinanceTransaction::amountMinor))
    }

    private suspend fun verifyNewSplitPaymentsMerge(
        database: AppDatabase,
        repository: RoomTransactionRepository,
        shared: FinanceBackup,
    ): Unit {
        val nextTime: Long = shared.transactions.maxOf { it.updatedAt } + 1000
        val laterRepository: RoomTransactionRepository = RoomTransactionRepository(database, currentTime = { nextTime })
        val independent: List<FinanceBackup> =
            listOf("New payment A", "New payment B").map { note ->
                assertTrue(importBackup(database, shared, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
                val part: FinanceTransaction = repository.loadTransactions().first()
                val transaction: FinanceTransaction =
                    laterRepository
                        .save(
                            TransactionDraft(
                                accountId = part.accountId,
                                amountMinor = 6000,
                                direction = part.direction,
                                date = part.date,
                                note = note,
                            ),
                        ).first { it.note == note }
                laterRepository.createSplit(createDraft(transaction))
                exportSnapshot(database)
            }
        assertTrue(importBackup(database, independent.first()) is BackupImportOutcome.Success)
        assertEquals(14000L, repository.loadTransactions().sumOf(FinanceTransaction::amountMinor))
    }

    private suspend fun createLegacyBranch(
        database: AppDatabase,
        repository: RoomTransactionRepository,
        shared: FinanceBackup,
        keptAmount: Long,
    ): FinanceBackup {
        assertTrue(importBackup(database, shared, BackupImportMode.OVERWRITE) is BackupImportOutcome.Success)
        repository.loadTransactions().filter { it.amountMinor != keptAmount }.forEach { repository.deleteSplitPart(it.id, it.updatedAt) }
        val survivor: FinanceTransaction = repository.loadTransactions().single()
        repository.createSplit(
            TransactionSplitDraft(
                survivor.id,
                survivor.updatedAt,
                listOf(TransactionSplitPartDraft(500), TransactionSplitPartDraft(keptAmount - 500)),
            ),
        )
        return emulateLegacyReallocation(exportSnapshot(database), survivor.id)
    }

    private fun emulateLegacyReallocation(
        snapshot: FinanceBackup,
        successorId: String,
    ): FinanceBackup =
        snapshot.copy(
            transactionSplits =
                snapshot.transactionSplits.map { group ->
                    if (group.memberIds.isEmpty()) group else group.copy(originalTransactionId = successorId)
                },
        )

    private suspend fun expectRejectedEdit(
        repository: RoomTransactionRepository,
        draft: TransactionDraft,
        version: Long,
    ): Unit {
        try {
            repository.editSplitPart(draft, version)
            fail("Invalid edit committed")
        } catch (_: IllegalArgumentException) {
            return
        }
    }

    private fun toEditDraft(part: FinanceTransaction): TransactionDraft =
        TransactionDraft(
            part.id,
            part.accountId,
            part.amountMinor,
            part.direction,
            part.date,
            part.note,
            part.categoryId,
            part.tagIds.toSet(),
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

    private fun createUnsplitDraft(
        opened: FinanceTransaction,
        parts: List<FinanceTransaction>,
    ): TransactionUnsplitDraft =
        TransactionUnsplitDraft(
            opened.id,
            requireNotNull(opened.splitGroupId),
            parts.associate { it.id to it.updatedAt },
            TransactionUnsplitContext(opened.accountId, opened.date, opened.direction, parts.sumOf(FinanceTransaction::amountMinor)),
        )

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
