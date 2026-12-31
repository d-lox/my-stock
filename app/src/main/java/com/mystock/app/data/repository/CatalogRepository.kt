package com.mystock.app.data.repository

import android.content.Context
import com.mystock.app.data.db.CategoryEntity
import com.mystock.app.data.db.MyStockDatabase
import com.mystock.app.data.db.ProductEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class StarterCatalog(
    val shopType: String,
    val categories: List<StarterCategory>
)

@Serializable
data class StarterCategory(
    val name: String,
    val items: List<StarterItem>
)

@Serializable
data class StarterItem(
    val name: String,
    val baseUnit: String = "piece",
    val bundleUnitName: String = "bundle",
    val bundleMultiplier: Int = 1,
    val minStockAlert: Int = 0,
    val rolledState: String = "NONE"
)

class CatalogRepository(
    private val context: Context,
    private val database: MyStockDatabase
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun loadCatalog(shopType: String): StarterCatalog? {
        val fileName = "catalogs/${shopType.lowercase()}.json"
        return runCatching {
            context.assets.open(fileName).use { stream ->
                json.decodeFromString(StarterCatalog.serializer(), stream.bufferedReader().readText())
            }
        }.getOrNull()
    }

    suspend fun importStarterCatalog(businessId: String, shopType: String): Int {
        val catalog = loadCatalog(shopType) ?: return 0
        val existingCategories = database.stockDao().getCategories(businessId).associateBy { it.name }
        var imported = 0
        for (category in catalog.categories) {
            val categoryEntity = existingCategories[category.name] ?: CategoryEntity(
                id = UUID.randomUUID().toString(),
                businessId = businessId,
                name = category.name,
                sortOrder = imported
            ).also { database.stockDao().insertCategory(it) }

            for (item in category.items) {
                val product = ProductEntity(
                    id = UUID.randomUUID().toString(),
                    businessId = businessId,
                    categoryId = categoryEntity.id,
                    name = item.name,
                    baseUnit = item.baseUnit,
                    bundleUnitName = item.bundleUnitName,
                    bundleMultiplier = maxOf(1, item.bundleMultiplier),
                    minStockAlert = maxOf(0, item.minStockAlert),
                    deadStockDays = 60,
                    isStarterItem = true,
                    isActive = true
                )
                database.stockDao().insertProduct(product)
                imported++
            }
        }
        return imported
    }
}
