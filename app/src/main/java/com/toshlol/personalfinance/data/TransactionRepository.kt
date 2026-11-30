package com.toshlol.personalfinance.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction
import java.io.IOException
import java.util.UUID

@Dao
interface TransactionDao {
    @Upsert
    suspend fun save(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM transactions")
    suspend fun clear()

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC")
    suspend fun loadAll(): List<TransactionEntity>

    @Query("SELECT * FROM accounts ORDER BY createdAt, id")
    suspend fun loadAccounts(): List<AccountEntity>

    @Query("SELECT * FROM categories")
    suspend fun loadCategories(): List<CategoryEntity>

    @Query("SELECT * FROM tags")
    suspend fun loadTags(): List<TagEntity>

    @Query("SELECT * FROM transaction_tags")
    suspend fun loadAllTransactionTags(): List<TransactionTagCrossRef>
}

interface TransactionRepository {
    suspend fun loadTransactions(): List<FinanceTransaction>

    suspend fun createSplit(draft: TransactionSplitDraft): List<FinanceTransaction>

    suspend fun loadRelatedParts(id: String): List<FinanceTransaction>

    suspend fun save(draft: TransactionDraft): List<FinanceTransaction>

    suspend fun delete(id: String): List<FinanceTransaction>
}

class RoomTransactionRepository(
    private val database: AppDatabase,
    private val nextIdentifier: () -> String = { UUID.randomUUID().toString() },
    private val currentTime: () -> Long = System::currentTimeMillis,
    private val beforeSplitCommit: suspend () -> Unit = {},
) : TransactionRepository {
    override suspend fun loadTransactions(): List<FinanceTransaction> = load()

    override suspend fun save(draft: TransactionDraft): List<FinanceTransaction> = saveDraft(draft)

    private suspend fun saveDraft(
        draft: TransactionDraft,
        newIdentifier: String? = null,
    ): List<FinanceTransaction> {
        require(draft.amountMinor > 0)
        return executeStorageOperation {
            database.withTransaction {
                val existing: TransactionEntity? =
                    draft.id?.let { identifier: String ->
                        database.transactionDao().loadAll().firstOrNull {
                            it.id ==
                                identifier
                        }
                    }
                require(existing?.splitGroupId == null) { "Use a grouped operation for Transaction split parts." }
                require(existing == null || existing.direction == draft.direction.name) {
                    "A Transaction's direction cannot be changed."
                }
                val account: AccountEntity? = database.transactionDao().loadAccounts().firstOrNull { it.id == draft.accountId }
                require(account != null && !account.archived) { "Choose an active Account." }
                val timestamp: Long = existing?.let { maxOf(currentTime(), Math.addExact(it.updatedAt, 1)) } ?: currentTime()
                val category: CategoryEntity? = draft.categoryId?.let { id -> database.categoryTagDao().loadCategory(id) }
                val transactionId: String = existing?.id ?: newIdentifier ?: nextIdentifier()
                val oldTags: Set<String> =
                    existing
                        ?.let {
                            database
                                .categoryTagDao()
                                .loadTransactionTags(it.id)
                                .map(TransactionTagCrossRef::tagId)
                                .toSet()
                        }.orEmpty()
                require(
                    draft.categoryId == null ||
                        category?.direction == draft.direction.name &&
                        (!category.archived || category.id == existing?.let { it.categoryId }),
                ) {
                    "Choose an active category that matches the transaction direction."
                }
                val categories: List<CategoryEntity> = database.categoryTagDao().loadCategories()
                val tagsById: Map<String, TagEntity> = database.categoryTagDao().loadTags().associateBy(TagEntity::id)
                require(
                    draft.tagIds.all { tagId ->
                        tagsById[tagId] != null && (!tagsById.getValue(tagId).archived || tagId in oldTags)
                    },
                ) {
                    "Choose active tags."
                }
                val compatibleTagIds: Set<String> =
                    draft.tagIds
                        .filter { tagId ->
                            val tag: TagEntity? = tagsById[tagId]
                            tag?.categoryId == null || tag?.categoryId == draft.categoryId
                        }.filter { tagId ->
                            val tag: TagEntity = tagsById.getValue(tagId)
                            tag.categoryId == null ||
                                categories.firstOrNull { it.id == tag.categoryId }?.archived == false ||
                                tagId in oldTags
                        }.toSet()
                database.transactionDao().save(
                    TransactionEntity(
                        id = transactionId,
                        accountId = draft.accountId,
                        amountMinor = draft.amountMinor,
                        direction = draft.direction.name,
                        date = draft.date,
                        categoryId = draft.categoryId,
                        note = draft.note?.trim()?.takeIf(String::isNotEmpty),
                        createdAt = existing?.createdAt ?: timestamp,
                        updatedAt = timestamp,
                    ),
                )
                database.categoryTagDao().clearTransactionTags(transactionId)
                compatibleTagIds.forEach { tagId ->
                    database.categoryTagDao().addTransactionTag(TransactionTagCrossRef(transactionId, tagId))
                }
                loadInsideTransaction()
            }
        }
    }

    override suspend fun delete(id: String): List<FinanceTransaction> =
        executeStorageOperation {
            database.withTransaction {
                val transaction: TransactionEntity? = database.transactionDao().loadAll().firstOrNull { it.id == id }
                val account: AccountEntity? = database.transactionDao().loadAccounts().firstOrNull { it.id == transaction?.accountId }
                require(account == null || !account.archived) { "Archived Account history is read-only." }
                require(transaction?.splitGroupId == null) { "Use a grouped operation for Transaction split parts." }
                database.transactionDao().delete(id)
                loadInsideTransaction()
            }
        }

    override suspend fun loadRelatedParts(id: String): List<FinanceTransaction> {
        val transactions: List<FinanceTransaction> = load()
        val groupId: String = transactions.firstOrNull { it.id == id }?.splitGroupId ?: return emptyList()
        return transactions.filter { it.splitGroupId == groupId }
    }

    override suspend fun createSplit(draft: TransactionSplitDraft): List<FinanceTransaction> =
        executeStorageOperation {
            database.withTransaction {
                val original: TransactionEntity =
                    requireNotNull(
                        database.transactionDao().loadAll().firstOrNull {
                            it.id ==
                                draft.transactionId
                        },
                    )
                require(original.splitGroupId == null) { "A Transaction split part cannot be split again." }
                require(original.updatedAt == draft.expectedUpdatedAt) { "Transaction changed. Reopen it before splitting." }
                require(draft.parts.size >= 2) { "Add at least two positive parts." }
                require(draft.parts.all { (it.amountMinor ?: 0) > 0 }) { "Enter a positive amount for every part." }
                val total: Long = draft.parts.fold(0L) { sum, part -> Math.addExact(sum, requireNotNull(part.amountMinor)) }
                require(total == original.amountMinor) { "Parts must total the original amount exactly." }
                val groupId: String = nextIdentifier()
                val timestamp: Long = maxOf(currentTime(), Math.addExact(original.updatedAt, 1))
                val members: List<String> = draft.parts.mapIndexed { index, part -> saveSplitPart(original, part, index, timestamp) }
                database.transactionSplitDao().save(
                    BackupTransactionSplit(groupId, original.id, original.direction, members, timestamp, timestamp).toEntity(),
                )
                database.transactionDao().loadAll().filter { it.id in members }.forEach { part ->
                    database.transactionDao().save(part.copy(splitGroupId = groupId))
                }
                beforeSplitCommit()
                loadInsideTransaction()
            }
        }

    private suspend fun saveSplitPart(
        original: TransactionEntity,
        part: TransactionSplitPartDraft,
        index: Int,
        timestamp: Long,
    ): String {
        val identifier: String = if (index == 0) original.id else nextIdentifier()
        val saved: FinanceTransaction =
            saveDraft(
                TransactionDraft(
                    if (index == 0) identifier else null,
                    original.accountId,
                    requireNotNull(part.amountMinor),
                    TransactionDirection.valueOf(original.direction),
                    original.date,
                    part.note,
                    part.categoryId,
                    part.tagIds,
                ),
                identifier,
            ).first { it.id == identifier }
        require(saved.tagIds.toSet() == part.tagIds) { "Choose compatible Tags for every part." }
        val entity: TransactionEntity = database.transactionDao().loadAll().first { it.id == saved.id }
        database.transactionDao().save(entity.copy(createdAt = if (index == 0) original.createdAt else timestamp, updatedAt = timestamp))
        return entity.id
    }

    private suspend fun load(): List<FinanceTransaction> = executeStorageOperation { database.withTransaction { loadInsideTransaction() } }

    private suspend fun loadInsideTransaction(): List<FinanceTransaction> {
        val accountNames: Map<String, String> = database.transactionDao().loadAccounts().associate { it.id to it.name }
        val categoriesById: Map<String, CategoryEntity> = database.categoryTagDao().loadCategories().associateBy(CategoryEntity::id)
        val tagsById: Map<String, TagEntity> = database.categoryTagDao().loadTags().associateBy(TagEntity::id)
        val transactionTags: Map<String, List<String>> =
            database
                .transactionDao()
                .loadAllTransactionTags()
                .groupBy(
                    TransactionTagCrossRef::transactionId,
                ).mapValues { entry ->
                    entry.value.map(TransactionTagCrossRef::tagId)
                }
        return database.transactionDao().loadAll().map { entity: TransactionEntity ->
            val tagIds: List<String> = transactionTags[entity.id].orEmpty()
            FinanceTransaction(
                entity.id,
                entity.accountId,
                accountNames[entity.accountId].orEmpty(),
                entity.amountMinor,
                TransactionDirection.valueOf(entity.direction),
                entity.date,
                entity.categoryId,
                entity.categoryId?.let { categoriesById[it]?.name },
                tagIds,
                tagIds.mapNotNull { tagsById[it]?.name },
                entity.note,
                entity.createdAt,
                entity.updatedAt,
                entity.splitGroupId,
            )
        }
    }

    private suspend fun <T> executeStorageOperation(operation: suspend () -> T): T =
        try {
            operation()
        } catch (exception: android.database.sqlite.SQLiteException) {
            throw IOException("Unable to access local finance data.", exception)
        }
}
