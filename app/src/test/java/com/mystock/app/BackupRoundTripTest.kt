package com.mystock.app

import com.mystock.app.data.db.*
import com.mystock.app.data.repository.BACKUP_SCHEMA_VERSION
import com.mystock.app.data.repository.BackupSnapshot
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class BackupRoundTripTest {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun snapshotSerializesAndRestoresExactly() {
        val snapshot = BackupSnapshot(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            appId = "com.mystock.app",
            exportedAt = 1767196800000L,
            businesses = listOf(
                BusinessEntity(
                    id = "b1", name = "Aditya Pustak Kendra", shopType = "BOOK_STATIONERY",
                    ownerPhone = "9876543210", ownerPinHash = "hash", pinSalt = "salt"
                )
            ),
            locations = listOf(LocationEntity("l1", "b1", "Shop 1", "SHOP", 0),
                LocationEntity("l2", "b1", "Main Godown", "GODOWN", 1)),
            categories = listOf(CategoryEntity("c1", "b1", "Copies", null, 0)),
            products = listOf(ProductEntity("p1", "b1", "c1", "SKU-1", "9788176252271", null,
                "A4 Copy 200 Pages", null, "copy", "ream", 50, 100, 60, true, true, 1000L)),
            stockBalances = listOf(StockBalanceEntity("s1", "p1", "l1", 2, 15, "NONE", 1000L)),
            stockMovements = listOf(StockMovementEntity("m1", "b1", "p1", null, "l1", "OPENING", 2, 15)),
            moneyEntries = listOf(MoneyEntryEntity("e1", "b1", "CASH", "IN", 150050, "Sale", "2026-01-01")),
            dueParties = listOf(DuePartyEntity("d1", "b1", "Ramesh", null, "RECEIVABLE", 50000)),
            shopProfiles = listOf(ShopProfileEntity("b1", "Aditya Pustak Kendra")),
            featureInterests = listOf(FeatureInterestEntity("sms_otp", true, 3)),
            appPrefs = listOf(AppPrefEntity("language", "hi"), AppPrefEntity("onboarded", "true"))
        )

        val encoded = json.encodeToString(BackupSnapshot.serializer(), snapshot)
        assertTrue(encoded.contains("\"schemaVersion\": 1"))
        assertTrue(encoded.contains("\"appId\": \"com.mystock.app\""))

        val decoded = json.decodeFromString(BackupSnapshot.serializer(), encoded)
        assertEquals(snapshot, decoded)
        assertEquals(115, decoded.stockBalances.first().sealedBundles * decoded.products.first().bundleMultiplier +
            decoded.stockBalances.first().looseUnits)
        assertEquals(150050L, decoded.moneyEntries.first().amountPaise)
    }
}
