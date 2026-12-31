package com.mystock.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.mystock.app.core.CoreBridge
import com.mystock.app.core.SecurityUtils
import com.mystock.app.data.db.*
import com.mystock.app.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object PrefKeys {
    const val LANGUAGE = "language"
    const val THEME = "theme"
    const val ONBOARDED = "onboarded"
    const val DEAD_STOCK_DAYS = "dead_stock_days"
    const val CURRENCY = "currency_format"
    const val PIN_SALT = "owner_pin_salt"
}

object ShopTypes {
    const val BOOK_STATIONERY = "BOOK_STATIONERY"
    const val KIRANA = "KIRANA"
    const val ELECTRICAL = "ELECTRICAL"
    const val SPORTS = "SPORTS"
    const val CUSTOM = "CUSTOM"
    val ALL = listOf(BOOK_STATIONERY, KIRANA, ELECTRICAL, SPORTS, CUSTOM)
}

object MovementTypes {
    const val OPENING = "OPENING"
    const val PURCHASE = "PURCHASE"
    const val TRANSFER = "TRANSFER"
    const val SALE_ADJ = "SALE_ADJ"
    const val UNROLL_BUNDLE = "UNROLL_BUNDLE"
    const val MANUAL_OVERRIDE = "MANUAL_OVERRIDE"
    const val AUDIT_FIX = "AUDIT_FIX"
}

object RolledStates {
    const val NONE = "NONE"
    const val ROLLED = "ROLLED"
    const val UNROLLED = "UNROLLED"
    val ALL = listOf(NONE, ROLLED, UNROLLED)
}

class StockRepository(
    private val context: Context,
    val database: MyStockDatabase
) {
    private val stockDao get() = database.stockDao()
    private val ledgerDao get() = database.ledgerDao()
    private val prefsDao get() = database.prefsDao()

    val catalogRepository = CatalogRepository(context, database)
    val backupRepository: BackupRepository = BackupRepositoryImpl(database)

    suspend fun getBusiness(): BusinessEntity? = stockDao.getBusiness()
    fun observeBusiness(): Flow<BusinessEntity?> = stockDao.observeBusiness()
    fun observeLocations(businessId: String): Flow<List<LocationEntity>> = stockDao.observeLocations(businessId)
    fun observeCategories(businessId: String): Flow<List<CategoryEntity>> = stockDao.observeCategories(businessId)
    fun observeProducts(businessId: String): Flow<List<ProductEntity>> = stockDao.observeProducts(businessId)
    fun observeBalanceRows(businessId: String): Flow<List<BalanceRow>> = stockDao.observeBalanceRows(businessId)
    fun observeMovements(businessId: String): Flow<List<MovementRow>> = stockDao.observeMovementRows(businessId)
    fun observeMoneyEntries(businessId: String): Flow<List<MoneyEntryEntity>> = ledgerDao.observeMoneyEntries(businessId)
    fun observeDueParties(businessId: String): Flow<List<DuePartyEntity>> = ledgerDao.observeDueParties(businessId)
    fun observeShopProfile(businessId: String): Flow<ShopProfileEntity?> = ledgerDao.observeShopProfile(businessId)
    fun observeFeatureInterests(): Flow<List<FeatureInterestEntity>> = prefsDao.observeFeatureInterests()

    suspend fun getPref(key: String, default: String = ""): String = prefsDao.getPref(key) ?: default
    suspend fun setPref(key: String, value: String) = prefsDao.putPref(AppPrefEntity(key, value))
    suspend fun isOnboarded(): Boolean = getPref(PrefKeys.ONBOARDED) == "true"

    suspend fun verifyOwnerPin(pin: String): Boolean {
        val business = stockDao.getBusiness() ?: return false
        return SecurityUtils.verifyPin(pin, business.pinSalt, business.ownerPinHash)
    }

    suspend fun changeOwnerPin(newPin: String) {
        val business = stockDao.getBusiness() ?: return
        val salt = SecurityUtils.generateSalt()
        stockDao.updateBusiness(
            business.copy(
                pinSalt = salt,
                ownerPinHash = SecurityUtils.hashPin(newPin, salt),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /** Step 1 & 2 of onboarding: owner account. */
    suspend fun createOwnerAccount(phone: String, pin: String) {
        val salt = SecurityUtils.generateSalt()
        val now = System.currentTimeMillis()
        val business = BusinessEntity(
            id = UUID.randomUUID().toString(),
            name = "MyStock",
            shopType = ShopTypes.BOOK_STATIONERY,
            ownerPhone = phone,
            ownerPinHash = SecurityUtils.hashPin(pin, salt),
            pinSalt = salt,
            createdAt = now,
            updatedAt = now
        )
        stockDao.insertBusiness(business)
        setPref(PrefKeys.PIN_SALT, salt)
    }

    suspend fun completeBusinessSetup(
        displayName: String,
        shopType: String,
        customShopTypeLabel: String?,
        importStarterPack: Boolean
    ): String {
        val business = stockDao.getBusiness() ?: error("Owner account missing")
        val updated = business.copy(
            name = displayName,
            shopType = shopType,
            customShopTypeLabel = if (shopType == ShopTypes.CUSTOM) customShopTypeLabel else null,
            updatedAt = System.currentTimeMillis()
        )
        database.withTransaction {
            stockDao.updateBusiness(updated)
            ledgerDao.insertShopProfile(
                ShopProfileEntity(
                    businessId = business.id,
                    displayName = displayName,
                    phone = business.ownerPhone,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (importStarterPack) {
                catalogRepository.importStarterCatalog(business.id, shopType)
            }
        }
        return business.id
    }

    suspend fun saveLocations(locations: List<LocationEntity>) {
        stockDao.deleteAllLocations()
        locations.forEachIndexed { index, location ->
            stockDao.insertLocation(location.copy(sortOrder = index))
        }
    }

    suspend fun finishOnboarding() = setPref(PrefKeys.ONBOARDED, "true")

    fun observeStockSummaries(businessId: String): Flow<List<StockSummary>> =
        combine(
            stockDao.observeProducts(businessId),
            stockDao.observeBalanceRows(businessId),
            stockDao.observeMovementRows(businessId, limit = 1000)
        ) { products, balances, movements ->
            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L
            val outgoingByProduct = movements
                .filter { it.deltaBundles < 0 || it.deltaUnits < 0 }
                .groupBy { it.productId }
            products.map { product ->
                val multiplier = maxOf(1, product.bundleMultiplier)
                val productBalances = balances.filter { it.productId == product.id }
                val byLocation = productBalances.groupBy { it.locationId }.map { (locationId, rows) ->
                    val sealed = rows.sumOf { it.sealedBundles }
                    val loose = rows.sumOf { it.looseUnits }
                    LocationBreakdown(
                        locationId = locationId,
                        locationName = rows.first().locationName,
                        locationType = rows.first().locationType,
                        sealedBundles = sealed,
                        looseUnits = loose,
                        totalUnits = CoreBridge.totalUnits(multiplier, sealed, loose),
                        rolledStates = rows.map { it.rolledState }.distinct()
                    )
                }
                val totalBundles = byLocation.sumOf { it.sealedBundles }
                val totalLoose = byLocation.sumOf { it.looseUnits }
                val totalUnits = CoreBridge.totalUnits(multiplier, totalBundles, totalLoose)
                val outs = outgoingByProduct[product.id].orEmpty()
                val outgoing30d = outs.filter { now - it.createdAt <= 30 * dayMs }
                    .sumOf { kotlin.math.abs(it.deltaBundles) * multiplier + kotlin.math.abs(it.deltaUnits) }
                val lastOutgoing = outs.maxOfOrNull { it.createdAt }
                val daysSince = lastOutgoing?.let { ((now - it) / dayMs).toInt() }
                val deadStockDays = product.deadStockDays.coerceAtLeast(1)

                val tags = mutableSetOf<StockTag>()
                if (totalUnits <= product.minStockAlert) tags += StockTag.LOW
                if (CoreBridge.isFastMover(outgoing30d)) tags += StockTag.FAST
                if (totalUnits > 0 && daysSince != null && CoreBridge.isDeadStock(daysSince, deadStockDays)) {
                    tags += StockTag.DEAD
                }
                val status = when {
                    StockTag.LOW in tags -> StockTag.LOW
                    StockTag.FAST in tags -> StockTag.FAST
                    StockTag.DEAD in tags -> StockTag.DEAD
                    else -> StockTag.HEALTHY
                }
                StockSummary(
                    product = product,
                    byLocation = byLocation,
                    totalUnits = totalUnits,
                    totalBundles = totalBundles,
                    totalLoose = totalLoose,
                    tags = tags,
                    status = status,
                    outgoingUnits30d = outgoing30d,
                    daysSinceLastOutgoing = daysSince
                )
            }
        }

    fun observeLocationOverviews(businessId: String): Flow<List<LocationStockOverview>> =
        combine(
            stockDao.observeLocations(businessId),
            observeStockSummaries(businessId)
        ) { locations, summaries ->
            locations.map { location ->
                val relevant = summaries.filter { summary ->
                    summary.byLocation.any { it.locationId == location.id }
                }
                val breakdowns = relevant.mapNotNull { summary ->
                    summary.byLocation.find { it.locationId == location.id }
                }
                LocationStockOverview(
                    locationId = location.id,
                    name = location.name,
                    type = location.type,
                    isActive = location.isActive,
                    productCount = relevant.size,
                    sealedBundles = breakdowns.sumOf { it.sealedBundles },
                    looseUnits = breakdowns.sumOf { it.looseUnits },
                    totalUnits = breakdowns.sumOf { it.totalUnits },
                    shortageCount = relevant.count { StockTag.LOW in it.tags }
                )
            }
        }

    suspend fun addCategory(businessId: String, name: String) {
        val count = stockDao.getCategories(businessId).size
        stockDao.insertCategory(
            CategoryEntity(
                id = UUID.randomUUID().toString(),
                businessId = businessId,
                name = name.trim(),
                sortOrder = count
            )
        )
    }

    suspend fun buildShortageShareText(businessId: String, label: String): String {
        val low = buildSummariesSnapshot(businessId).filter { StockTag.LOW in it.tags }
        if (low.isEmpty()) return ""
        val lines = mutableListOf(label, "")
        low.forEach { item ->
            val p = item.product
            lines += "• ${p.name} — ${item.totalUnits} ${p.baseUnit}${if (p.bundleMultiplier > 1) " (${item.totalBundles} ${p.bundleUnitName} + ${item.totalLoose} loose)" else ""}"
        }
        return lines.joinToString("\n")
    }

    private suspend fun buildSummariesSnapshot(businessId: String): List<StockSummary> {
        val products = stockDao.getProducts(businessId)
        val balances = stockDao.getAllBalances(businessId)
        val locations = stockDao.getLocations(businessId).associateBy { it.id }
        val movements = stockDao.getAllMovements(businessId)
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val outs = movements.filter { it.deltaBundles < 0 || it.deltaUnits < 0 }.groupBy { it.productId }
        return products.map { product ->
            val multiplier = maxOf(1, product.bundleMultiplier)
            val rows = balances.filter { it.productId == product.id }
            val byLocation = rows.groupBy { it.locationId }.map { (locId, group) ->
                val sealed = group.sumOf { it.sealedBundles }
                val loose = group.sumOf { it.looseUnits }
                LocationBreakdown(
                    locationId = locId,
                    locationName = locations[locId]?.name.orEmpty(),
                    locationType = locations[locId]?.type.orEmpty(),
                    sealedBundles = sealed,
                    looseUnits = loose,
                    totalUnits = CoreBridge.totalUnits(multiplier, sealed, loose),
                    rolledStates = group.map { it.rolledState }.distinct()
                )
            }
            val totalUnits = byLocation.sumOf { it.totalUnits }
            val productOuts = outs[product.id].orEmpty()
            val outgoing30d = productOuts.filter { now - it.createdAt <= 30 * dayMs }
                .sumOf { kotlin.math.abs(it.deltaBundles) * multiplier + kotlin.math.abs(it.deltaUnits) }
            val daysSince = productOuts.maxOfOrNull { it.createdAt }?.let { ((now - it) / dayMs).toInt() }
            val tags = mutableSetOf<StockTag>()
            if (totalUnits <= product.minStockAlert) tags += StockTag.LOW
            if (CoreBridge.isFastMover(outgoing30d)) tags += StockTag.FAST
            if (totalUnits > 0 && daysSince != null && CoreBridge.isDeadStock(daysSince, product.deadStockDays)) {
                tags += StockTag.DEAD
            }
            val status = when {
                StockTag.LOW in tags -> StockTag.LOW
                StockTag.FAST in tags -> StockTag.FAST
                StockTag.DEAD in tags -> StockTag.DEAD
                else -> StockTag.HEALTHY
            }
            StockSummary(
                product = product,
                byLocation = byLocation,
                totalUnits = totalUnits,
                totalBundles = byLocation.sumOf { it.sealedBundles },
                totalLoose = byLocation.sumOf { it.looseUnits },
                tags = tags,
                status = status,
                outgoingUnits30d = outgoing30d,
                daysSinceLastOutgoing = daysSince
            )
        }
    }

    suspend fun addMoneyEntry(
        businessId: String,
        channel: String,
        direction: String,
        amountPaise: Long
    ) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        ledgerDao.insertMoneyEntry(
            MoneyEntryEntity(
                id = UUID.randomUUID().toString(),
                businessId = businessId,
                channel = channel,
                direction = direction,
                amountPaise = amountPaise,
                entryDate = today
            )
        )
    }

    suspend fun addDueParty(businessId: String, name: String, phone: String?, direction: String, balancePaise: Long) {
        ledgerDao.insertDueParty(
            DuePartyEntity(
                id = UUID.randomUUID().toString(),
                businessId = businessId,
                name = name.trim(),
                phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                direction = direction,
                balancePaise = balancePaise
            )
        )
    }

    suspend fun adjustDueParty(party: DuePartyEntity, deltaPaise: Long) {
        ledgerDao.updateDueParty(
            party.copy(balancePaise = (party.balancePaise + deltaPaise).coerceAtLeast(0), updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun toggleFeatureInterest(featureKey: String) {
        val existing = prefsDao.getAllFeatureInterests().find { it.featureKey == featureKey }
        prefsDao.putFeatureInterest(
            FeatureInterestEntity(
                featureKey = featureKey,
                interested = !(existing?.interested ?: false),
                tapCount = (existing?.tapCount ?: 0) + 1,
                updatedAt = System.currentTimeMillis()
            )
        )
    }
}
