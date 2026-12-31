package com.mystock.app.data.db

import kotlinx.serialization.Serializable

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Serializable
@Entity(
    tableName = "businesses",
    indices = [Index(value = ["name"])]
)
data class BusinessEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shopType: String,
    val customShopTypeLabel: String? = null,
    val iconKey: String = "boxes",
    val ownerPhone: String? = null,
    val ownerPinHash: String = "",
    val pinSalt: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "locations",
    foreignKeys = [ForeignKey(
        entity = BusinessEntity::class,
        parentColumns = ["id"],
        childColumns = ["businessId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["businessId"]), Index(value = ["businessId", "sortOrder"])]
)
data class LocationEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val name: String,
    val type: String, // SHOP | GODOWN
    val sortOrder: Int = 0,
    val isActive: Boolean = true
)

@Serializable
@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(entity = BusinessEntity::class, parentColumns = ["id"], childColumns = ["businessId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["parentId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index(value = ["businessId"]), Index(value = ["parentId"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val name: String,
    val parentId: String? = null,
    val sortOrder: Int = 0
)

@Serializable
@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(entity = BusinessEntity::class, parentColumns = ["id"], childColumns = ["businessId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [
        Index(value = ["businessId"]),
        Index(value = ["categoryId"]),
        Index(value = ["sku"]),
        Index(value = ["barcode"]),
        Index(value = ["qrPayload"]),
        Index(value = ["name"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val categoryId: String? = null,
    val sku: String? = null,
    val barcode: String? = null,
    val qrPayload: String? = null,
    val name: String,
    val photoUri: String? = null,
    val baseUnit: String = "piece",
    val bundleUnitName: String = "bundle",
    val bundleMultiplier: Int = 1,
    val minStockAlert: Int = 0,
    val deadStockDays: Int = 60,
    val isStarterItem: Boolean = false,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "stock_balances",
    foreignKeys = [
        ForeignKey(entity = ProductEntity::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [
        Index(value = ["productId"]),
        Index(value = ["locationId"]),
        Index(value = ["productId", "locationId", "rolledState"], unique = true)
    ]
)
data class StockBalanceEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val locationId: String,
    val sealedBundles: Int = 0,
    val looseUnits: Int = 0,
    val rolledState: String = "NONE", // NONE | ROLLED | UNROLLED
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(entity = BusinessEntity::class, parentColumns = ["id"], childColumns = ["businessId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ProductEntity::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["businessId"]),
        Index(value = ["productId", "createdAt"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val productId: String,
    val fromLocationId: String? = null,
    val toLocationId: String? = null,
    val movementType: String, // OPENING | PURCHASE | TRANSFER | SALE_ADJ | UNROLL_BUNDLE | MANUAL_OVERRIDE | AUDIT_FIX
    val deltaBundles: Int = 0,
    val deltaUnits: Int = 0,
    val actorLabel: String = "Owner",
    val note: String? = null,
    val pinVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "money_entries",
    foreignKeys = [ForeignKey(
        entity = BusinessEntity::class,
        parentColumns = ["id"],
        childColumns = ["businessId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["businessId"]), Index(value = ["entryDate"])]
)
data class MoneyEntryEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val channel: String, // CASH | ONLINE_UPI
    val direction: String, // IN | OUT
    val amountPaise: Long,
    val note: String? = null,
    val entryDate: String, // YYYY-MM-DD
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "due_parties",
    foreignKeys = [ForeignKey(
        entity = BusinessEntity::class,
        parentColumns = ["id"],
        childColumns = ["businessId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["businessId"])]
)
data class DuePartyEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val name: String,
    val phone: String? = null,
    val direction: String, // RECEIVABLE | PAYABLE
    val balancePaise: Long = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "shop_profile",
    foreignKeys = [ForeignKey(
        entity = BusinessEntity::class,
        parentColumns = ["id"],
        childColumns = ["businessId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ShopProfileEntity(
    @PrimaryKey val businessId: String,
    val displayName: String,
    val tagline: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val address: String? = null,
    val logoUri: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "feature_interest")
data class FeatureInterestEntity(
    @PrimaryKey val featureKey: String,
    val interested: Boolean = false,
    val tapCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "app_prefs")
data class AppPrefEntity(
    @PrimaryKey val key: String,
    val value: String
)
