package com.mystock.app.data.model

import com.mystock.app.data.db.ProductEntity

enum class StockTag { LOW, FAST, DEAD, HEALTHY }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class InventoryFilter { ALL, LOW, FAST, DEAD }
enum class MovementFilter { ALL, OPENING, PURCHASE, TRANSFER, SALE_ADJ, UNROLL_BUNDLE, MANUAL_OVERRIDE, AUDIT_FIX }

data class LocationBreakdown(
    val locationId: String,
    val locationName: String,
    val locationType: String,
    val sealedBundles: Int,
    val looseUnits: Int,
    val totalUnits: Int,
    val rolledStates: List<String>
)

data class StockSummary(
    val product: ProductEntity,
    val byLocation: List<LocationBreakdown>,
    val totalUnits: Int,
    val totalBundles: Int,
    val totalLoose: Int,
    val tags: Set<StockTag>,
    val status: StockTag,
    val outgoingUnits30d: Int,
    val daysSinceLastOutgoing: Int?
)

data class LocationStockOverview(
    val locationId: String,
    val name: String,
    val type: String,
    val isActive: Boolean,
    val productCount: Int,
    val sealedBundles: Int,
    val looseUnits: Int,
    val totalUnits: Int,
    val shortageCount: Int
)
