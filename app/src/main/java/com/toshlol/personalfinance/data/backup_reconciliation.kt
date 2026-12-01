@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance.data

internal class BackupReconciler {
    fun merge(
        local: FinanceBackup,
        imported: FinanceBackup,
    ): FinanceBackup {
        validateTransactionTransitions(local, imported)
        return FinanceBackup(
            CURRENT_BACKUP_SCHEMA_VERSION,
            local.settings,
            reconcile(local.accounts, imported.accounts),
            reconcile(local.categories, imported.categories),
            reconcile(local.tags, imported.tags),
            reconcile(local.transactions, imported.transactions),
            reconcile(local.transfers, imported.transfers),
            reconcile(local.budgets, imported.budgets),
            reconcile(local.recurringBudgets, imported.recurringBudgets),
            reconcile(local.transactionSplits, imported.transactionSplits),
        )
    }

    private fun validateTransactionTransitions(
        local: FinanceBackup,
        imported: FinanceBackup,
    ): Unit {
        val localTransactions: Map<String, BackupTransaction> = local.transactions.associateBy(BackupTransaction::id)
        imported.transactions.forEach { incoming ->
            val existing: BackupTransaction? = localTransactions[incoming.id]
            if (existing != null && existing.direction != incoming.direction) {
                throw BackupImportRejected("direction_conflict", "A Transaction's direction cannot be changed.")
            }
        }
        val localGroups: Map<String, BackupTransactionSplit> = local.transactionSplits.associateBy(BackupTransactionSplit::id)
        imported.transactionSplits.forEach { incoming ->
            val existing: BackupTransactionSplit? = localGroups[incoming.id]
            if (existing != null &&
                (
                    existing.memberIds.toSet() != incoming.memberIds.toSet() ||
                        existing.originalTransactionId != incoming.originalTransactionId ||
                        existing.direction != incoming.direction
                )
            ) {
                throw BackupImportRejected("split_conflict", "Different Transaction split memberships require Overwrite.")
            }
        }
        rejectRetiredSplitOrigins(local, imported)
    }

    private fun rejectRetiredSplitOrigins(
        local: FinanceBackup,
        imported: FinanceBackup,
    ): Unit {
        val localActive: Set<String> = collectActiveSplitOrigins(local.transactionSplits)
        val importedActive: Set<String> = collectActiveSplitOrigins(imported.transactionSplits)
        val localRetired: Set<String> = local.transactionSplits.map(BackupTransactionSplit::originalTransactionId).toSet() - localActive
        val importedRetired: Set<String> =
            imported.transactionSplits.map(BackupTransactionSplit::originalTransactionId).toSet() - importedActive
        // Earlier backups could lose the link between a retired split and a reallocation of a different member.
        if (localRetired.any { it in importedActive } || importedRetired.any { it in localActive }) {
            throw BackupImportRejected("split_conflict", "A competing allocation of a retired Transaction split requires Overwrite.")
        }
        val sharedRetired: Set<String> = localRetired.intersect(importedRetired)
        if (sharedRetired.isEmpty()) return
        val localPossible: Set<String> = findPossibleLegacyOrigins(local, localActive, imported, importedActive, sharedRetired)
        val importedPossible: Set<String> = findPossibleLegacyOrigins(imported, importedActive, local, localActive, sharedRetired)
        if (localPossible.any { it in importedPossible }) {
            throw BackupImportRejected("split_conflict", "Ambiguous older Transaction split allocations require Overwrite.")
        }
    }

    private fun findPossibleLegacyOrigins(
        backup: FinanceBackup,
        origins: Set<String>,
        other: FinanceBackup,
        otherOrigins: Set<String>,
        sharedRetired: Set<String>,
    ): Set<String> {
        val knownOrigins: Set<String> = otherOrigins + other.transactions.map(BackupTransaction::id)
        val transactions: Map<String, BackupTransaction> = backup.transactions.associateBy(BackupTransaction::id)
        // A nonoriginal member was created at the time of its allocation, and re-splitting kept that timestamp.
        val unmatchedCreationTimes: Set<Long?> = (origins - knownOrigins).map { transactions[it]?.createdAt }.toSet()
        return backup.transactionSplits
            .filter {
                it.originalTransactionId in sharedRetired &&
                    (null in unmatchedCreationTimes || it.createdAt in unmatchedCreationTimes)
            }.map(BackupTransactionSplit::originalTransactionId)
            .toSet()
    }

    private fun collectActiveSplitOrigins(splits: List<BackupTransactionSplit>): Set<String> =
        splits
            .filter { it.memberIds.isNotEmpty() }
            .map(BackupTransactionSplit::originalTransactionId)
            .toSet()

    fun createReport(
        current: FinanceBackup?,
        imported: FinanceBackup,
        mode: BackupImportMode,
    ): BackupImportReport =
        if (mode == BackupImportMode.OVERWRITE) {
            BackupImportReport(
                mapOf(
                    BackupEntityType.ACCOUNT to BackupEntityCounts(inserted = imported.accounts.size),
                    BackupEntityType.CATEGORY to BackupEntityCounts(inserted = imported.categories.size),
                    BackupEntityType.TAG to BackupEntityCounts(inserted = imported.tags.size),
                    BackupEntityType.TRANSACTION to BackupEntityCounts(inserted = imported.transactions.size),
                    BackupEntityType.TRANSFER to BackupEntityCounts(inserted = imported.transfers.size),
                    BackupEntityType.BUDGET to BackupEntityCounts(inserted = imported.recurringBudgets.size),
                    BackupEntityType.LEGACY_BUDGET to BackupEntityCounts(inserted = imported.budgets.size),
                    BackupEntityType.TRANSACTION_SPLIT to BackupEntityCounts(inserted = imported.transactionSplits.size),
                ),
            )
        } else {
            createMergeReport(current, imported)
        }

    private fun createMergeReport(
        current: FinanceBackup?,
        imported: FinanceBackup,
    ): BackupImportReport {
        val previous: FinanceBackup? = current
        return BackupImportReport(
            mapOf(
                BackupEntityType.ACCOUNT to countImported(previous?.accounts.orEmpty(), imported.accounts),
                BackupEntityType.CATEGORY to countImported(previous?.categories.orEmpty(), imported.categories),
                BackupEntityType.TAG to countImported(previous?.tags.orEmpty(), imported.tags),
                BackupEntityType.TRANSACTION to countImported(previous?.transactions.orEmpty(), imported.transactions),
                BackupEntityType.TRANSFER to countImported(previous?.transfers.orEmpty(), imported.transfers),
                BackupEntityType.BUDGET to countImported(previous?.recurringBudgets.orEmpty(), imported.recurringBudgets),
                BackupEntityType.LEGACY_BUDGET to countImported(previous?.budgets.orEmpty(), imported.budgets),
                BackupEntityType.TRANSACTION_SPLIT to countImported(previous?.transactionSplits.orEmpty(), imported.transactionSplits),
            ),
        )
    }

    private fun <T : BackupEntityRecord> reconcile(
        local: List<T>,
        imported: List<T>,
    ): List<T> {
        val records: MutableMap<String, T> = local.associateBy(BackupEntityRecord::id).toMutableMap()
        imported.forEach { incoming ->
            val existing: T? = records[incoming.id]
            if (existing == null || incoming.updatedAt > existing.updatedAt) {
                records[incoming.id] = incoming
            } else if (incoming.updatedAt == existing.updatedAt && !hasSameContent(existing, incoming)) {
                throw BackupImportRejected("timestamp_conflict", "Records with equal update times have different content.")
            }
        }
        return records.values.toList()
    }

    private fun <T : BackupEntityRecord> hasSameContent(
        existing: T,
        incoming: T,
    ): Boolean =
        when {
            existing is BackupTransactionSplit && incoming is BackupTransactionSplit ->
                existing.copy(memberIds = emptyList()) == incoming.copy(memberIds = emptyList()) &&
                    hasSameIds(existing.memberIds, incoming.memberIds)
            existing is BackupBudget && incoming is BackupBudget -> hasSameContent(existing, incoming)
            existing is BackupRecurringBudget && incoming is BackupRecurringBudget -> hasSameContent(existing, incoming)
            else -> existing == incoming
        }

    private fun hasSameContent(
        existing: BackupBudget,
        incoming: BackupBudget,
    ): Boolean =
        existing.copy(accountIds = emptyList()) == incoming.copy(accountIds = emptyList()) &&
            hasSameIds(existing.accountIds, incoming.accountIds)

    private fun hasSameContent(
        existing: BackupRecurringBudget,
        incoming: BackupRecurringBudget,
    ): Boolean =
        existing.copy(accountIds = emptyList(), categoryIds = emptyList(), tagIds = emptyList()) ==
            incoming.copy(accountIds = emptyList(), categoryIds = emptyList(), tagIds = emptyList()) &&
            hasSameIds(existing.accountIds, incoming.accountIds) &&
            hasSameIds(existing.categoryIds, incoming.categoryIds) &&
            hasSameIds(existing.tagIds, incoming.tagIds)

    private fun hasSameIds(
        existingIds: List<String>,
        incomingIds: List<String>,
    ): Boolean = existingIds.sorted() == incomingIds.sorted()

    private fun <T : BackupEntityRecord> countImported(
        local: List<T>,
        imported: List<T>,
    ): BackupEntityCounts {
        val localById: Map<String, T> = local.associateBy(BackupEntityRecord::id)
        val inserted: Int = imported.count { it.id !in localById }
        val updated: Int = imported.count { incoming -> localById[incoming.id]?.let { incoming.updatedAt > it.updatedAt } == true }
        val unchanged: Int = imported.size - inserted - updated
        return BackupEntityCounts(inserted, updated, unchanged)
    }
}
