package com.mystock.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.mystock.app.core.CoreBridge
import kotlinx.coroutines.flow.Flow

data class BalanceRow(
    val id: String,
    val productId: String,
    val locationId: String,
    val sealedBundles: Int,
    val looseUnits: Int,
    val rolledState: String,
    val updatedAt: Long,
    val productName: String,
    val bundleMultiplier: Int,
    val baseUnit: String,
    val bundleUnitName: String,
    val minStockAlert: Int,
    val deadStockDays: Int,
    val photoUri: String?,
    val locationName: String,
    val locationType: String
)

data class MovementRow(
    val id: String,
    val businessId: String,
    val productId: String,
    val fromLocationId: String?,
    val toLocationId: String?,
    val movementType: String,
    val deltaBundles: Int,
    val deltaUnits: Int,
    val actorLabel: String,
    val note: String?,
    val pinVerified: Boolean,
    val createdAt: Long,
    val productName: String,
    val fromLocationName: String?,
    val toLocationName: String?
)

@Dao
interface StockDao {

    // --- Businesses ---
    @Query("SELECT * FROM businesses LIMIT 1")
    fun observeBusiness(): Flow<BusinessEntity?>

    @Query("SELECT * FROM businesses LIMIT 1")
    suspend fun getBusiness(): BusinessEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBusiness(business: BusinessEntity)

    @Update
    suspend fun updateBusiness(business: BusinessEntity)

    @Query("DELETE FROM stock_movements")
    suspend fun deleteAllMovements()

    @Query("DELETE FROM stock_balances")
    suspend fun deleteAllBalances()

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    @Query("DELETE FROM locations")
    suspend fun deleteAllLocations()

    @Query("DELETE FROM businesses")
    suspend fun deleteAllBusinesses()

    // --- Locations ---
    @Query("SELECT * FROM locations WHERE businessId = :businessId ORDER BY sortOrder ASC, name ASC")
    fun observeLocations(businessId: String): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE businessId = :businessId ORDER BY sortOrder ASC")
    suspend fun getLocations(businessId: String): List<LocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: LocationEntity)

    @Update
    suspend fun updateLocation(location: LocationEntity)

    @Delete
    suspend fun deleteLocation(location: LocationEntity)

    // --- Categories ---
    @Query("SELECT * FROM categories WHERE businessId = :businessId ORDER BY sortOrder ASC, name ASC")
    fun observeCategories(businessId: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE businessId = :businessId")
    suspend fun getCategories(businessId: String): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    // --- Products ---
    @Query("SELECT * FROM products WHERE businessId = :businessId AND isActive = 1 ORDER BY name ASC")
    fun observeProducts(businessId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE businessId = :businessId")
    suspend fun getProducts(businessId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProduct(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE (barcode = :code OR qrPayload = :code OR sku = :code) AND isActive = 1 LIMIT 1")
    suspend fun findProductByCode(code: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET barcode = :code, updatedAt = :now WHERE id = :productId")
    suspend fun bindBarcode(productId: String, code: String, now: Long)

    // --- Stock balances ---
    @Query("""
        SELECT sb.*, p.name AS productName, p.bundleMultiplier, p.baseUnit, p.bundleUnitName,
               p.minStockAlert, p.deadStockDays, p.photoUri,
               l.name AS locationName, l.type AS locationType
        FROM stock_balances sb
        JOIN products p ON p.id = sb.productId
        JOIN locations l ON l.id = sb.locationId
        WHERE p.businessId = :businessId
        ORDER BY p.name ASC, l.sortOrder ASC, sb.rolledState ASC
    """)
    fun observeBalanceRows(businessId: String): Flow<List<BalanceRow>>

    @Query("SELECT * FROM stock_balances WHERE productId = :productId AND locationId = :locationId AND rolledState = :rolledState LIMIT 1")
    suspend fun getBalance(productId: String, locationId: String, rolledState: String): StockBalanceEntity?

    @Query("SELECT * FROM stock_balances WHERE productId = :productId")
    suspend fun getBalancesForProduct(productId: String): List<StockBalanceEntity>

    @Query("SELECT * FROM stock_balances sb JOIN products p ON p.id = sb.productId WHERE p.businessId = :businessId")
    suspend fun getAllBalances(businessId: String): List<StockBalanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBalance(balance: StockBalanceEntity)

    @Update
    suspend fun updateBalance(balance: StockBalanceEntity)

    @Query("DELETE FROM stock_balances WHERE id = :id")
    suspend fun deleteBalanceById(id: String)

    // --- Movements ---
    @Query("""
        SELECT m.*, p.name AS productName,
               fl.name AS fromLocationName, tl.name AS toLocationName
        FROM stock_movements m
        JOIN products p ON p.id = m.productId
        LEFT JOIN locations fl ON fl.id = m.fromLocationId
        LEFT JOIN locations tl ON tl.id = m.toLocationId
        WHERE m.businessId = :businessId
        ORDER BY m.createdAt DESC
        LIMIT :limit
    """)
    fun observeMovementRows(businessId: String, limit: Int = 300): Flow<List<MovementRow>>

    @Query("SELECT * FROM stock_movements WHERE businessId = :businessId ORDER BY createdAt ASC")
    suspend fun getAllMovements(businessId: String): List<StockMovementEntity>

    @Insert
    suspend fun insertMovement(movement: StockMovementEntity)

    @Query("SELECT COALESCE(SUM(ABS(m.deltaUnits) + ABS(m.deltaBundles) * p.bundleMultiplier), 0) FROM stock_movements m JOIN products p ON p.id = m.productId WHERE m.productId = :productId AND m.createdAt >= :since AND (m.deltaBundles < 0 OR m.deltaUnits < 0)")
    suspend fun outgoingUnitsSince(productId: String, since: Long): Int

    @Query("SELECT MAX(createdAt) FROM stock_movements WHERE productId = :productId AND (deltaBundles < 0 OR deltaUnits < 0)")
    suspend fun lastOutgoingAt(productId: String): Long?

    // --- Atomic transactions ---

    @Transaction
    suspend fun createProductWithOpeningStock(
        product: ProductEntity,
        locationId: String,
        sealedBundles: Int,
        looseUnits: Int,
        rolledState: String,
        actorLabel: String = "Owner"
    ) {
        val now = System.currentTimeMillis()
        insertProduct(product.copy(updatedAt = now))
        val safeSealed = maxOf(0, sealedBundles)
        val safeLoose = maxOf(0, looseUnits)
        val balance = StockBalanceEntity(
            id = java.util.UUID.randomUUID().toString(),
            productId = product.id,
            locationId = locationId,
            sealedBundles = safeSealed,
            looseUnits = safeLoose,
            rolledState = rolledState,
            updatedAt = now
        )
        insertBalance(balance)
        insertMovement(
            StockMovementEntity(
                id = java.util.UUID.randomUUID().toString(),
                businessId = product.businessId,
                productId = product.id,
                toLocationId = locationId,
                movementType = "OPENING",
                deltaBundles = safeSealed,
                deltaUnits = safeLoose,
                actorLabel = actorLabel,
                note = null,
                pinVerified = false,
                createdAt = now
            )
        )
    }

    /**
     * Atomic Godown -> Shop / Shop -> Shop transfer with non-negative validation
     * unless [pinVerified] override is active.
     */
    @Transaction
    suspend fun transferStock(
        productId: String,
        fromLocationId: String,
        toLocationId: String,
        deltaBundles: Int,
        deltaUnits: Int,
        rolledState: String,
        actorLabel: String = "Owner",
        note: String? = null,
        pinVerified: Boolean = false
    ): Boolean {
        if (fromLocationId == toLocationId) return false
        val product = getProduct(productId) ?: return false
        val multiplier = maxOf(1, product.bundleMultiplier)
        val source = getBalance(productId, fromLocationId, rolledState) ?: return false
        val absBundles = kotlin.math.abs(deltaBundles)
        val absUnits = kotlin.math.abs(deltaUnits)
        val code = CoreBridge.validateTransfer(
            source.sealedBundles, source.looseUnits, multiplier, absBundles, absUnits, pinVerified
        )
        if (code != com.mystock.app.core.CoreBridge.TRANSFER_OK) return false

        val requestedTotal = CoreBridge.totalUnits(multiplier, absBundles, absUnits)
        val sourceTotal = CoreBridge.totalUnits(multiplier, source.sealedBundles, source.looseUnits)
        val now = System.currentTimeMillis()
        val (newSourceBundles, newSourceLoose) = CoreBridge.decomposeUnits(
            maxOf(0, sourceTotal - requestedTotal), multiplier
        )
        updateBalance(
            source.copy(sealedBundles = newSourceBundles, looseUnits = newSourceLoose, updatedAt = now)
        )

        val destination = getBalance(productId, toLocationId, rolledState)
        val destTotal = if (destination == null) 0 else
            CoreBridge.totalUnits(multiplier, destination.sealedBundles, destination.looseUnits)
        val (newDestBundles, newDestLoose) = CoreBridge.decomposeUnits(destTotal + requestedTotal, multiplier)
        if (destination == null) {
            insertBalance(
                StockBalanceEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    productId = productId,
                    locationId = toLocationId,
                    sealedBundles = newDestBundles,
                    looseUnits = newDestLoose,
                    rolledState = rolledState,
                    updatedAt = now
                )
            )
        } else {
            updateBalance(
                destination.copy(sealedBundles = newDestBundles, looseUnits = newDestLoose, updatedAt = now)
            )
        }

        insertMovement(
            StockMovementEntity(
                id = java.util.UUID.randomUUID().toString(),
                businessId = product.businessId,
                productId = productId,
                fromLocationId = fromLocationId,
                toLocationId = toLocationId,
                movementType = "TRANSFER",
                deltaBundles = -absBundles,
                deltaUnits = -absUnits,
                actorLabel = actorLabel,
                note = note,
                pinVerified = pinVerified,
                createdAt = now
            )
        )
        return true
    }

    /** Atomically subtract sealed bundles and add N * multiplier loose units. */
    @Transaction
    suspend fun unrollBundle(
        productId: String,
        locationId: String,
        bundles: Int,
        actorLabel: String = "Owner",
        note: String? = null,
        pinVerified: Boolean = false
    ): Boolean {
        if (bundles <= 0) return false
        val product = getProduct(productId) ?: return false
        val multiplier = maxOf(1, product.bundleMultiplier)
        val current = getBalance(productId, locationId, "NONE")
            ?: getBalance(productId, locationId, "ROLLED")
            ?: getBalance(productId, locationId, "UNROLLED")
            ?: return false
        if (current.sealedBundles < bundles && !pinVerified) return false

        val now = System.currentTimeMillis()
        val remainingSealed = maxOf(0, current.sealedBundles - bundles)
        val addedLoose = bundles * multiplier
        val newState = if (current.rolledState == "ROLLED") "UNROLLED" else current.rolledState

        if (newState == current.rolledState) {
            updateBalance(
                current.copy(
                    sealedBundles = remainingSealed,
                    looseUnits = current.looseUnits + addedLoose,
                    updatedAt = now
                )
            )
        } else {
            val merged = getBalance(productId, locationId, newState)
            deleteBalanceById(current.id)
            if (merged == null) {
                insertBalance(
                    current.copy(
                        id = java.util.UUID.randomUUID().toString(),
                        sealedBundles = remainingSealed,
                        looseUnits = current.looseUnits + addedLoose,
                        rolledState = newState,
                        updatedAt = now
                    )
                )
            } else {
                updateBalance(
                    merged.copy(
                        sealedBundles = merged.sealedBundles + remainingSealed,
                        looseUnits = merged.looseUnits + current.looseUnits + addedLoose,
                        updatedAt = now
                    )
                )
            }
        }

        insertMovement(
            StockMovementEntity(
                id = java.util.UUID.randomUUID().toString(),
                businessId = product.businessId,
                productId = productId,
                toLocationId = locationId,
                movementType = "UNROLL_BUNDLE",
                deltaBundles = -bundles,
                deltaUnits = addedLoose,
                actorLabel = actorLabel,
                note = note,
                pinVerified = pinVerified,
                createdAt = now
            )
        )
        return true
    }

    /** General stock adjustment (purchase, sale, manual override, zero-out). */
    @Transaction
    suspend fun adjustStock(
        productId: String,
        locationId: String,
        deltaBundles: Int,
        deltaUnits: Int,
        rolledState: String = "NONE",
        movementType: String = "SALE_ADJ",
        actorLabel: String = "Owner",
        note: String? = null,
        pinVerified: Boolean = false,
        zeroOut: Boolean = false
    ): Boolean {
        val product = getProduct(productId) ?: return false
        val multiplier = maxOf(1, product.bundleMultiplier)
        val existing = getBalance(productId, locationId, rolledState)
        val now = System.currentTimeMillis()
        val currentTotal = if (existing == null) 0 else
            CoreBridge.totalUnits(multiplier, existing.sealedBundles, existing.looseUnits)

        if (zeroOut) {
            if (!pinVerified) return false
            if (existing != null) {
                updateBalance(existing.copy(sealedBundles = 0, looseUnits = 0, updatedAt = now))
            }
            insertMovement(
                StockMovementEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    businessId = product.businessId,
                    productId = productId,
                    fromLocationId = locationId,
                    movementType = "MANUAL_OVERRIDE",
                    deltaBundles = -(existing?.sealedBundles ?: 0),
                    deltaUnits = -(existing?.looseUnits ?: 0),
                    actorLabel = actorLabel,
                    note = note ?: "Zero out",
                    pinVerified = true,
                    createdAt = now
                )
            )
            return true
        }

        if (deltaBundles == 0 && deltaUnits == 0) return false
        val signedTotal = deltaBundles * multiplier + deltaUnits
        if (signedTotal < 0) {
            val requested = -signedTotal
            val code = CoreBridge.validateTransfer(0, currentTotal, 1, 0, requested, pinVerified)
            if (code != com.mystock.app.core.CoreBridge.TRANSFER_OK) return false
        }
        val nextTotal = maxOf(0, currentTotal + signedTotal)
        val (nextBundles, nextLoose) = CoreBridge.decomposeUnits(nextTotal, multiplier)
        if (existing == null) {
            insertBalance(
                StockBalanceEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    productId = productId,
                    locationId = locationId,
                    sealedBundles = nextBundles,
                    looseUnits = nextLoose,
                    rolledState = rolledState,
                    updatedAt = now
                )
            )
        } else {
            updateBalance(
                existing.copy(sealedBundles = nextBundles, looseUnits = nextLoose, updatedAt = now)
            )
        }
        insertMovement(
            StockMovementEntity(
                id = java.util.UUID.randomUUID().toString(),
                businessId = product.businessId,
                productId = productId,
                fromLocationId = if (signedTotal < 0) locationId else null,
                toLocationId = if (signedTotal > 0) locationId else null,
                movementType = if (pinVerified) "MANUAL_OVERRIDE" else movementType,
                deltaBundles = deltaBundles,
                deltaUnits = deltaUnits,
                actorLabel = actorLabel,
                note = note,
                pinVerified = pinVerified,
                createdAt = now
            )
        )
        return true
    }

    /** Soft delete keeps the immutable movement trail intact. */
    @Transaction
    suspend fun deleteProductSafely(product: ProductEntity, actorLabel: String = "Owner"): Boolean {
        val now = System.currentTimeMillis()
        insertMovement(
            StockMovementEntity(
                id = java.util.UUID.randomUUID().toString(),
                businessId = product.businessId,
                productId = product.id,
                movementType = "AUDIT_FIX",
                actorLabel = actorLabel,
                note = "Product deactivated from catalog",
                pinVerified = true,
                createdAt = now
            )
        )
        updateProduct(product.copy(isActive = false, updatedAt = now))
        return true
    }
}
