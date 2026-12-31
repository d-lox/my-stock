package com.mystock.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.mystock.app.data.db.MyStockDatabase
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pluggable backup contract. Cloud sync is intentionally NotConfigured in v1. */
interface BackupRepository {
    suspend fun exportSnapshotJson(): String
    suspend fun exportInventoryCsv(): String
    suspend fun importSnapshotJson(json: String): BackupImportResult
    suspend fun createLocalBackup(context: Context): String
    fun syncCloud(): CloudSyncResult = CloudSyncResult.NotConfigured
}

class BackupRepositoryImpl(
    private val database: MyStockDatabase
) : BackupRepository {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun exportSnapshotJson(): String {
        val snapshot = BackupSnapshot(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            appId = "com.mystock.app",
            exportedAt = System.currentTimeMillis(),
            businesses = database.stockDao().getBusiness()?.let { listOf(it) } ?: emptyList(),
            locations = database.stockDao().getLocations(businessIdOrEmpty()),
            categories = database.stockDao().getCategories(businessIdOrEmpty()),
            products = database.stockDao().getProducts(businessIdOrEmpty()),
            stockBalances = database.stockDao().getAllBalances(businessIdOrEmpty()),
            stockMovements = database.stockDao().getAllMovements(businessIdOrEmpty()),
            moneyEntries = database.ledgerDao().getAllMoneyEntries(businessIdOrEmpty()),
            dueParties = database.ledgerDao().getAllDueParties(businessIdOrEmpty()),
            shopProfiles = database.ledgerDao().getShopProfile(businessIdOrEmpty())?.let { listOf(it) } ?: emptyList(),
            featureInterests = database.prefsDao().getAllFeatureInterests(),
            appPrefs = database.prefsDao().getAllPrefs()
        )
        return json.encodeToString(BackupSnapshot.serializer(), snapshot)
    }

    override suspend fun exportInventoryCsv(): String {
        val businessId = businessIdOrEmpty()
        val products = database.stockDao().getProducts(businessId).associateBy { it.id }
        val locations = database.stockDao().getLocations(businessId).associateBy { it.id }
        val balances = database.stockDao().getAllBalances(businessId)
        val header = "product,sku,barcode,category,location,rolled_state,sealed_bundles,bundle_name,bundle_multiplier,loose_units,total_units,min_stock_alert"
        val rows = balances.map { balance ->
            val product = products[balance.productId]
            val location = locations[balance.locationId]
            val multiplier = maxOf(1, product?.bundleMultiplier ?: 1)
            val total = balance.sealedBundles * multiplier + balance.looseUnits
            listOf(
                product?.name.orEmpty(),
                product?.sku.orEmpty(),
                product?.barcode.orEmpty(),
                product?.categoryId.orEmpty(),
                location?.name.orEmpty(),
                balance.rolledState,
                balance.sealedBundles.toString(),
                product?.bundleUnitName.orEmpty(),
                multiplier.toString(),
                balance.looseUnits.toString(),
                total.toString(),
                (product?.minStockAlert ?: 0).toString()
            ).joinToString(",") { csvEscape(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    override suspend fun importSnapshotJson(content: String): BackupImportResult {
        val snapshot = runCatching {
            json.decodeFromString(BackupSnapshot.serializer(), content)
        }.getOrElse { return BackupImportResult.Failure(it.message ?: "Invalid JSON") }

        if (snapshot.schemaVersion > BACKUP_SCHEMA_VERSION) {
            return BackupImportResult.Failure("Backup is from a newer MyStock version")
        }
        if (snapshot.businesses.isEmpty()) {
            return BackupImportResult.Failure("Backup contains no business")
        }

        database.withTransaction {
            database.stockDao().run {
                deleteAllMovements()
                deleteAllBalances()
                deleteAllProducts()
                deleteAllCategories()
                deleteAllLocations()
                deleteAllBusinesses()
                snapshot.businesses.forEach { insertBusiness(it) }
                snapshot.locations.forEach { insertLocation(it) }
                // Insert categories with parentId null first to satisfy self-referencing FK ordering.
                snapshot.categories.forEach { insertCategory(it.copy(parentId = null)) }
                snapshot.categories.filter { it.parentId != null }.forEach { insertCategory(it) }
                snapshot.products.forEach { insertProduct(it) }
                snapshot.stockBalances.forEach { insertBalance(it) }
                snapshot.stockMovements.forEach { insertMovement(it) }
            }
            database.ledgerDao().run {
                deleteAllMoneyEntries()
                deleteAllDueParties()
                deleteAllShopProfiles()
                snapshot.moneyEntries.forEach { insertMoneyEntry(it) }
                snapshot.dueParties.forEach { insertDueParty(it) }
                snapshot.shopProfiles.forEach { insertShopProfile(it) }
            }
            database.prefsDao().run {
                deleteAllPrefs()
                deleteAllFeatureInterests()
                snapshot.appPrefs.forEach { putPref(it) }
                snapshot.featureInterests.forEach { putFeatureInterest(it) }
            }
        }
        return BackupImportResult.Success(snapshot.products.size, snapshot.stockMovements.size)
    }

    override suspend fun createLocalBackup(context: Context): String {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date())
        val file = File(dir, "mystock_backup_$stamp.json")
        file.writeText(exportSnapshotJson())
        return file.absolutePath
    }

    private suspend fun businessIdOrEmpty(): String = database.stockDao().getBusiness()?.id.orEmpty()

    private fun csvEscape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value
}
