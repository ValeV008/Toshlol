@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "transaction_splits")
data class TransactionSplitEntity(
    @PrimaryKey val id: String,
    val originalTransactionId: String,
    val direction: String,
    val memberIds: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Dao
interface TransactionSplitDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(split: TransactionSplitEntity): Unit

    @Query("SELECT * FROM transaction_splits WHERE id = :id")
    suspend fun load(id: String): TransactionSplitEntity?

    @Query("SELECT * FROM transaction_splits ORDER BY id")
    suspend fun loadAll(): List<TransactionSplitEntity>

    @Query("DELETE FROM transaction_splits")
    suspend fun clear(): Unit
}

data class TransactionSplitPartDraft(
    val amountMinor: Long?,
    val categoryId: String? = null,
    val tagIds: Set<String> = emptySet(),
    val note: String? = null,
)

data class TransactionSplitDraft(
    val transactionId: String,
    val expectedUpdatedAt: Long,
    val parts: List<TransactionSplitPartDraft>,
)

data class TransactionUnsplitDraft(
    val partId: String,
    val expectedGroupId: String,
    val expectedPartVersions: Map<String, Long>,
    val expectedContext: TransactionUnsplitContext,
    val categoryId: String? = null,
    val tagIds: Set<String> = emptySet(),
    val note: String? = null,
)

data class TransactionUnsplitContext(
    val accountId: String,
    val date: Long,
    val direction: TransactionDirection,
    val amountMinor: Long,
)

class SplitTotalOverflowException : IllegalArgumentException("Split total is too large.")

class StaleTransactionSplitException : IllegalArgumentException("Split changed. Reopen it before continuing.")

internal fun <Part> sumSplitAmounts(
    parts: List<Part>,
    getAmountMinor: (Part) -> Long,
): Long = parts.fold(0L) { total, part -> Math.addExact(total, getAmountMinor(part)) }

@Serializable
data class BackupTransactionSplit(
    override val id: String,
    val originalTransactionId: String,
    val direction: String,
    val memberIds: List<String>,
    val createdAt: Long,
    override val updatedAt: Long,
) : BackupEntityRecord

internal fun TransactionSplitEntity.toBackup(): BackupTransactionSplit =
    BackupTransactionSplit(id, originalTransactionId, direction, Json.decodeFromString(memberIds), createdAt, updatedAt)

internal fun BackupTransactionSplit.toEntity(): TransactionSplitEntity =
    TransactionSplitEntity(id, originalTransactionId, direction, Json.encodeToString(memberIds.sorted()), createdAt, updatedAt)
