@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.AppDatabase
import com.toshlol.personalfinance.data.CategoryDraft
import com.toshlol.personalfinance.data.CategoryTagSnapshot
import com.toshlol.personalfinance.data.FinanceCategory
import com.toshlol.personalfinance.data.FinanceTag
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.RecurringBudgetDraft
import com.toshlol.personalfinance.data.RecurringBudgetProgress
import com.toshlol.personalfinance.data.RoomCategoryTagRepository
import com.toshlol.personalfinance.data.RoomRecurringBudgetRepository
import com.toshlol.personalfinance.data.RoomTransactionRepository
import com.toshlol.personalfinance.data.TagDraft
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.TransactionDraft
import com.toshlol.personalfinance.data.TransactionSplitDraft
import com.toshlol.personalfinance.data.TransactionSplitPartDraft
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class CategoryTagPersistenceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun independentTagRenameAndArchivePreserveOneIdentity(): Unit =
        runBlocking {
            val databaseName: String = "independent-tag-${System.nanoTime()}.db"
            context.deleteDatabase(databaseName)
            val database: AppDatabase = openDatabase(databaseName)
            try {
                val repository: RoomCategoryTagRepository = RoomCategoryTagRepository(database)
                repository.saveCategory(CategoryDraft(name = "Expense", direction = TransactionDirection.EXPENSE))
                repository.saveCategory(CategoryDraft(name = "Income", direction = TransactionDirection.INCOME))
                val independentTag: FinanceTag = repository.saveTag(TagDraft(name = "Reusable", categoryId = null)).tags.single()
                repository.saveTag(TagDraft(independentTag.id, "Reusable - income", categoryId = null))
                repository.archiveTag(independentTag.id)
                val persistedSnapshot: CategoryTagSnapshot = repository.load()
                val archivedTag: FinanceTag = persistedSnapshot.tags.single()
                assertEquals(independentTag.id, archivedTag.id)
                assertEquals("Reusable - income", archivedTag.name)
                assertNull(archivedTag.categoryId)
                assertTrue(archivedTag.archived)
                assertEquals(
                    setOf(TransactionDirection.EXPENSE, TransactionDirection.INCOME),
                    persistedSnapshot.categories.map(FinanceCategory::direction).toSet(),
                )
            } finally {
                database.close()
                context.deleteDatabase(databaseName)
            }
        }

    @Test
    fun classificationNamesArchivesAndBudgetReferencesPersistAfterDatabaseReopen(): Unit =
        runBlocking {
            val databaseName: String = "classification-persistence-${System.nanoTime()}.db"
            context.deleteDatabase(databaseName)
            val expected: PersistentClassificationState = createClassificationsAndReferences(databaseName)
            try {
                assertPersistedClassificationState(databaseName, expected)
            } finally {
                context.deleteDatabase(databaseName)
            }
        }

    private fun assertPersistedClassificationState(
        databaseName: String,
        expected: PersistentClassificationState,
    ): Unit {
        runBlocking {
            val reopenedDatabase: AppDatabase = openDatabase(databaseName)
            try {
                val snapshot: CategoryTagSnapshot = RoomCategoryTagRepository(reopenedDatabase).load()
                assertPersistedClassificationLabels(snapshot, expected)
                assertPersistedTransactionReferences(reopenedDatabase, expected)
                assertPersistedBudgetReferences(reopenedDatabase, expected)
            } finally {
                reopenedDatabase.close()
            }
        }
    }

    private fun assertPersistedClassificationLabels(
        snapshot: CategoryTagSnapshot,
        expected: PersistentClassificationState,
    ): Unit {
        val archivedCategory: FinanceCategory = snapshot.categories.single()
        val archivedTag: FinanceTag = snapshot.tags.single()
        assertEquals(expected.categoryId, archivedCategory.id)
        assertEquals("Groceries", archivedCategory.name)
        assertTrue(archivedCategory.archived)
        assertEquals(expected.tagId, archivedTag.id)
        assertEquals("Dinner", archivedTag.name)
        assertTrue(archivedTag.archived)
    }

    private suspend fun assertPersistedTransactionReferences(
        database: AppDatabase,
        expected: PersistentClassificationState,
    ): Unit {
        val repository: RoomTransactionRepository = RoomTransactionRepository(database)
        val transactions: List<FinanceTransaction> = repository.loadTransactions()
        val transaction: FinanceTransaction = transactions.single { entry: FinanceTransaction -> entry.id == expected.transactionId }
        assertEquals(1_250L, transaction.amountMinor)
        assertEquals(expected.categoryId, transaction.categoryId)
        assertEquals(listOf(expected.tagId), transaction.tagIds)
        val classifiedPart: FinanceTransaction = transactions.single { entry: FinanceTransaction -> entry.id == expected.classifiedPartId }
        assertEquals("Groceries", classifiedPart.categoryName)
        assertEquals(listOf("Dinner"), classifiedPart.tagNames)
        assertEquals(expected.categoryId, classifiedPart.categoryId)
        assertEquals(listOf(expected.tagId), classifiedPart.tagIds)
        val related: List<FinanceTransaction> = repository.loadRelatedParts(classifiedPart.id)
        assertEquals(2, related.size)
        assertEquals(800L, related.sumOf(FinanceTransaction::amountMinor))
    }

    private suspend fun assertPersistedBudgetReferences(
        database: AppDatabase,
        expected: PersistentClassificationState,
    ): Unit {
        val budget: RecurringBudgetProgress = RoomRecurringBudgetRepository(database).load(expected.month).single()
        assertEquals(setOf(expected.categoryId), budget.restrictions.categoryIds)
        assertEquals(setOf(expected.tagId), budget.restrictions.tagIds)
        assertEquals(1_750L, budget.totals.spentMinor)
    }

    private suspend fun createClassificationsAndReferences(databaseName: String): PersistentClassificationState {
        val database: AppDatabase = openDatabase(databaseName)
        try {
            val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
            val account: Account = fixtures.createFirstAccount("Cash")
            val organization: RoomCategoryTagRepository = fixtures.organization
            val expected: PersistentClassificationState = createClassificationRecords(fixtures, account, organization)
            saveClassificationBudget(database, account, expected)
            renameAndArchiveClassifications(organization, expected)
            return expected
        } finally {
            database.close()
        }
    }

    private suspend fun createClassificationRecords(
        fixtures: FinanceTestFixtures,
        account: Account,
        organization: RoomCategoryTagRepository,
    ): PersistentClassificationState {
        val category: FinanceCategory =
            organization.saveCategory(CategoryDraft(name = "Food", direction = TransactionDirection.EXPENSE)).categories.single()
        val tag: FinanceTag = organization.saveTag(TagDraft(name = "Lunch", categoryId = category.id)).tags.single()
        val transaction: FinanceTransaction =
            fixtures.transactions
                .save(
                    TransactionDraft(
                        accountId = account.id,
                        amountMinor = 1_250L,
                        direction = TransactionDirection.EXPENSE,
                        date = LocalDate.now().toEpochDay(),
                        note = null,
                        categoryId = category.id,
                        tagIds = setOf(tag.id),
                    ),
                ).single()
        val partId: String = createClassifiedSplit(fixtures, transaction, category.id, tag.id)
        return PersistentClassificationState(category.id, tag.id, transaction.id, partId, YearMonth.from(LocalDate.now()))
    }

    private suspend fun createClassifiedSplit(
        fixtures: FinanceTestFixtures,
        transaction: FinanceTransaction,
        categoryId: String,
        tagId: String,
    ): String {
        val original: FinanceTransaction =
            fixtures.transactions
                .save(TransactionDraft(null, transaction.accountId, 800, transaction.direction, transaction.date, null))
                .single { entry: FinanceTransaction -> entry.id != transaction.id }
        val parts: List<FinanceTransaction> =
            fixtures.transactions.createSplit(
                TransactionSplitDraft(
                    original.id,
                    original.updatedAt,
                    listOf(TransactionSplitPartDraft(500, categoryId, setOf(tagId)), TransactionSplitPartDraft(300)),
                ),
            )
        return parts.single { entry: FinanceTransaction -> entry.splitGroupId != null && entry.categoryId == categoryId }.id
    }

    private suspend fun saveClassificationBudget(
        database: AppDatabase,
        account: Account,
        expected: PersistentClassificationState,
    ): Unit {
        RoomRecurringBudgetRepository(database).save(
            RecurringBudgetDraft(null, "Food limit", 5_000L, setOf(account.id), setOf(expected.categoryId), setOf(expected.tagId)),
            expected.month,
        )
    }

    private suspend fun renameAndArchiveClassifications(
        organization: RoomCategoryTagRepository,
        expected: PersistentClassificationState,
    ): Unit {
        organization.saveCategory(CategoryDraft(expected.categoryId, "Groceries", TransactionDirection.EXPENSE))
        organization.saveTag(TagDraft(expected.tagId, "Dinner", expected.categoryId))
        organization.archiveCategory(expected.categoryId)
        organization.archiveTag(expected.tagId)
    }

    private fun openDatabase(databaseName: String): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, databaseName).build()

    private data class PersistentClassificationState(
        val categoryId: String,
        val tagId: String,
        val transactionId: String,
        val classifiedPartId: String,
        val month: YearMonth,
    )
}
