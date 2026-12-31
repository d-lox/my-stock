package com.mystock.app.data.repository

import com.mystock.app.data.db.*
import kotlinx.serialization.Serializable

const val BACKUP_SCHEMA_VERSION = 1

@Serializable
data class BackupSnapshot(
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val appId: String = "com.mystock.app",
    val exportedAt: Long = System.currentTimeMillis(),
    val businesses: List<BusinessEntity> = emptyList(),
    val locations: List<LocationEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val stockBalances: List<StockBalanceEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val moneyEntries: List<MoneyEntryEntity> = emptyList(),
    val dueParties: List<DuePartyEntity> = emptyList(),
    val shopProfiles: List<ShopProfileEntity> = emptyList(),
    val featureInterests: List<FeatureInterestEntity> = emptyList(),
    val appPrefs: List<AppPrefEntity> = emptyList()
)

sealed interface BackupImportResult {
    data class Success(val productCount: Int, val movementCount: Int) : BackupImportResult
    data class Failure(val reason: String) : BackupImportResult
}

sealed interface CloudSyncResult {
    data object NotConfigured : CloudSyncResult
}
