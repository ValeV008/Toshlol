package com.toshlol.personalfinance.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction
import java.io.IOException
import java.time.LocalDate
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

    suspend fun unsplit(draft: TransactionUnsplitDraft): List<FinanceTransaction>

    suspend fun editSplitPart(
        draft: TransactionDraft,
        expectedUpdatedAt: Long,
    ): List<FinanceTransaction>

    suspend fun deleteSplitPart(
        id: String,
        expectedUpdatedAt: Long,
    ): List<FinanceTransaction>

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
        expectedPartUpdatedAt: Long? = null,
    ): List<FinanceTransaction> {
        require(draft.amountMinor > 0)
        require(draft.date in LocalDate.MIN.toEpochDay()..LocalDate.MAX.toEpochDay()) { "Choose a valid date." }
        return executeStorageOperation {
            database.withTransaction {
                val existing: TransactionEntity? =
                    draft.id?.let { identifier: String ->
                        database.transactionDao().loadAll().firstOrNull {
                            it.id ==
                                identifier
                        }
                    }
                val lineage: BackupTransactionSplit? = existing?.let { loadLineage(it) }
                requireMutationTarget(existing, lineage, expectedPartUpdatedAt)
                require(existing == null || existing.direction == draft.direction.name) {
                    "A Transaction's direction cannot be changed."
                }
                val account: AccountEntity? = database.transactionDao().loadAccounts().firstOrNull { it.id == draft.accountId }
                require(account != null && !account.archived) { "Choose an active Account." }
                existing?.let { requireActiveSource(it) }
                val transactionId: String = existing?.id ?: newIdentifier ?: nextIdentifier()
                val compatibleTagIds: Set<String> = loadCompatibleTags(draft, existing)
                val timestamp: Long =
                    if (expectedPartUpdatedAt != null) {
                        updateSplitContext(requireNotNull(existing), requireNotNull(lineage), draft)
                    } else {
                        existing?.let { nextTimestamp(it.updatedAt) } ?: currentTime()
                    }
                saveWithTags(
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
                        splitGroupId = existing?.splitGroupId,
                    ),
                    compatibleTagIds,
                )
                if (expectedPartUpdatedAt != null) beforeSplitCommit()
                loadInsideTransaction()
            }
        }
    }

    private suspend fun loadCompatibleTags(
        draft: TransactionDraft,
        existing: TransactionEntity?,
    ): Set<String> {
        val category: CategoryEntity? = draft.categoryId?.let { id -> database.categoryTagDao().loadCategory(id) }
        require(
            draft.categoryId == null ||
                category?.direction == draft.direction.name &&
                (!category.archived || category.id == existing?.categoryId),
        ) { "Choose an active category that matches the transaction direction." }
        val oldTags: Set<String> =
            existing
                ?.let {
                    database
                        .categoryTagDao()
                        .loadTransactionTags(it.id)
                        .map(TransactionTagCrossRef::tagId)
                        .toSet()
                }.orEmpty()
        val categories: List<CategoryEntity> = database.categoryTagDao().loadCategories()
        val tagsById: Map<String, TagEntity> = database.categoryTagDao().loadTags().associateBy(TagEntity::id)
        return draft.tagIds
            .filter { tagId ->
                val tag: TagEntity? = tagsById[tagId]
                require(tag != null && (!tag.archived || tagId in oldTags)) { "Choose active tags." }
                tag.categoryId == null ||
                    tag.categoryId == draft.categoryId &&
                    (categories.firstOrNull { it.id == tag.categoryId }?.archived == false || tagId in oldTags)
            }.toSet()
    }

    private suspend fun saveWithTags(
        transaction: TransactionEntity,
        tagIds: Set<String>,
    ) {
        database.transactionDao().save(transaction)
        database.categoryTagDao().clearTransactionTags(transaction.id)
        tagIds.forEach { tagId -> database.categoryTagDao().addTransactionTag(TransactionTagCrossRef(transaction.id, tagId)) }
    }

    private fun requireMutationTarget(
        transaction: TransactionEntity?,
        lineage: BackupTransactionSplit?,
        expectedPartUpdatedAt: Long?,
    ) {
        val isPart: Boolean = (lineage?.memberIds?.size ?: 0) > 1
        if (expectedPartUpdatedAt == null) {
            require(!isPart) { "Use a grouped operation for Transaction split parts." }
        } else {
            require(isPart && transaction?.updatedAt == expectedPartUpdatedAt) { "Split part changed. Reopen it before continuing." }
        }
    }

    override suspend fun editSplitPart(
        draft: TransactionDraft,
        expectedUpdatedAt: Long,
    ): List<FinanceTransaction> = saveDraft(draft, expectedPartUpdatedAt = expectedUpdatedAt)

    private suspend fun updateSplitContext(
        part: TransactionEntity,
        lineage: BackupTransactionSplit,
        draft: TransactionDraft,
    ): Long {
        val members: List<TransactionEntity> = database.transactionDao().loadAll().filter { it.id in lineage.memberIds }
        val siblings: List<TransactionEntity> = members.filter { it.id != part.id }
        if (draft.amountMinor > Long.MAX_VALUE - siblings.sumOf(TransactionEntity::amountMinor)) throw SplitTotalOverflowException()
        if (part.accountId == draft.accountId && part.date == draft.date) return nextTimestamp(part.updatedAt)
        val timestamp: Long = nextTimestamp(members.maxOf(TransactionEntity::updatedAt))
        siblings.forEach { member ->
            database.transactionDao().save(member.copy(accountId = draft.accountId, date = draft.date, updatedAt = timestamp))
        }
        return timestamp
    }

    override suspend fun delete(id: String): List<FinanceTransaction> = deleteTransaction(id, null)

    override suspend fun deleteSplitPart(
        id: String,
        expectedUpdatedAt: Long,
    ): List<FinanceTransaction> = deleteTransaction(id, expectedUpdatedAt)

    private suspend fun deleteTransaction(
        id: String,
        expectedPartUpdatedAt: Long?,
    ): List<FinanceTransaction> =
        executeStorageOperation {
            database.withTransaction {
                val transaction: TransactionEntity? = database.transactionDao().loadAll().firstOrNull { it.id == id }
                transaction?.let { requireActiveSource(it) }
                val lineage: BackupTransactionSplit? = transaction?.let { loadLineage(it) }
                requireMutationTarget(transaction, lineage, expectedPartUpdatedAt)
                database.transactionDao().delete(id)
                if (lineage != null) {
                    val remaining: List<String> = lineage.memberIds - id
                    database.transactionSplitDao().save(
                        lineage.copy(memberIds = remaining, updatedAt = nextTimestamp(lineage.updatedAt)).toEntity(),
                    )
                    beforeSplitCommit()
                }
                loadInsideTransaction()
            }
        }

    private suspend fun requireActiveSource(transaction: TransactionEntity) {
        val account: AccountEntity = database.transactionDao().loadAccounts().first { it.id == transaction.accountId }
        require(!account.archived) { "Archived Account history is read-only." }
    }

    private suspend fun loadLineage(transaction: TransactionEntity): BackupTransactionSplit? =
        transaction.splitGroupId?.let { id ->
            requireNotNull(database.transactionSplitDao().load(id)).toBackup()
        }

    private fun nextTimestamp(previous: Long): Long {
        require(previous < Long.MAX_VALUE) { "Transaction version is out of range." }
        return maxOf(currentTime(), previous + 1)
    }

    override suspend fun loadRelatedParts(id: String): List<FinanceTransaction> {
        val transactions: List<FinanceTransaction> = load()
        val groupId: String = transactions.firstOrNull { it.id == id }?.splitGroupId ?: return emptyList()
        return transactions.filter { it.splitGroupId == groupId }
    }

    override suspend fun unsplit(draft: TransactionUnsplitDraft): List<FinanceTransaction> =
        executeStorageOperation {
            database.withTransaction {
                val transactions: List<TransactionEntity> = database.transactionDao().loadAll()
                val opened: TransactionEntity =
                    transactions.firstOrNull { it.id == draft.partId } ?: throw StaleTransactionSplitException()
                val lineage: BackupTransactionSplit =
                    loadLineage(opened)?.takeIf { it.id == draft.expectedGroupId && it.memberIds.size >= 2 }
                        ?: throw StaleTransactionSplitException()
                val parts: List<TransactionEntity> = transactions.filter { it.id in lineage.memberIds }
                val total: Long = sumSplitAmounts(parts, TransactionEntity::amountMinor)
                val context: TransactionUnsplitContext =
                    TransactionUnsplitContext(opened.accountId, opened.date, TransactionDirection.valueOf(opened.direction), total)
                if (parts.associate { it.id to it.updatedAt } != draft.expectedPartVersions || context != draft.expectedContext) {
                    throw StaleTransactionSplitException()
                }
                requireActiveSource(opened)
                commitUnsplit(draft, opened, parts, lineage)
                beforeSplitCommit()
                loadInsideTransaction()
            }
        }

    private suspend fun commitUnsplit(
        draft: TransactionUnsplitDraft,
        opened: TransactionEntity,
        parts: List<TransactionEntity>,
        lineage: BackupTransactionSplit,
    ) {
        val context: TransactionUnsplitContext = draft.expectedContext
        val replacement: TransactionDraft =
            TransactionDraft(
                opened.id,
                context.accountId,
                context.amountMinor,
                context.direction,
                context.date,
                draft.note,
                draft.categoryId,
                draft.tagIds,
            )
        val tagIds: Set<String> = loadCompatibleTags(replacement, existing = null)
        require(tagIds == draft.tagIds) { "Choose Tags that match the selected Category." }
        val timestamp: Long = nextTimestamp(maxOf(lineage.updatedAt, parts.maxOf(TransactionEntity::updatedAt)))
        saveWithTags(
            opened.copy(
                amountMinor = context.amountMinor,
                categoryId = draft.categoryId,
                note = draft.note?.trim()?.takeIf(String::isNotEmpty),
                updatedAt = timestamp,
            ),
            tagIds,
        )
        (lineage.memberIds - opened.id).forEach { database.transactionDao().delete(it) }
        // Keep the sole member's lineage so a Backup cannot silently restore the consumed parts.
        database.transactionSplitDao().save(lineage.copy(memberIds = listOf(opened.id), updatedAt = timestamp).toEntity())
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
                val previousLineage: BackupTransactionSplit? = loadLineage(original)
                require((previousLineage?.memberIds?.size ?: 0) <= 1) { "A Transaction split part cannot be split again." }
                require(original.updatedAt == draft.expectedUpdatedAt) { "Transaction changed. Reopen it before splitting." }
                require(draft.parts.size >= 2) { "Add at least two positive parts." }
                require(draft.parts.all { (it.amountMinor ?: 0) > 0 }) { "Enter a positive amount for every part." }
                val total: Long = sumSplitAmounts(draft.parts) { requireNotNull(it.amountMinor) }
                require(total == original.amountMinor) { "Parts must total the original amount exactly." }
                val groupId: String = nextIdentifier()
                val timestamp: Long = nextTimestamp(original.updatedAt)
                val members: List<String> = draft.parts.mapIndexed { index, part -> saveSplitPart(original, part, index, timestamp) }
                if (previousLineage != null) {
                    database.transactionSplitDao().save(
                        previousLineage.copy(memberIds = emptyList(), updatedAt = nextTimestamp(previousLineage.updatedAt)).toEntity(),
                    )
                }
                // The next allocation represents the same payment even if a different member now carries its amount.
                val originalId: String = previousLineage?.originalTransactionId ?: original.id
                database.transactionSplitDao().save(
                    BackupTransactionSplit(groupId, originalId, original.direction, members, timestamp, timestamp).toEntity(),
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
        val entities: List<TransactionEntity> = database.transactionDao().loadAll()
        // A sole survivor keeps its Backup lineage but appears as an ordinary Transaction.
        val activeGroupIds: Set<String> =
            entities
                .groupingBy(TransactionEntity::splitGroupId)
                .eachCount()
                .filterValues { it > 1 }
                .keys
                .filterNotNull()
                .toSet()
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
        return entities.map { entity: TransactionEntity ->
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
                entity.splitGroupId?.takeIf { it in activeGroupIds },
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
