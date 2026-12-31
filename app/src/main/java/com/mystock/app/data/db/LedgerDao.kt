package com.mystock.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    @Query("SELECT * FROM money_entries WHERE businessId = :businessId ORDER BY createdAt DESC LIMIT :limit")
    fun observeMoneyEntries(businessId: String, limit: Int = 100): Flow<List<MoneyEntryEntity>>

    @Query("SELECT * FROM money_entries WHERE businessId = :businessId AND entryDate = :date")
    suspend fun getEntriesForDate(businessId: String, date: String): List<MoneyEntryEntity>

    @Query("SELECT * FROM money_entries WHERE businessId = :businessId ORDER BY createdAt ASC")
    suspend fun getAllMoneyEntries(businessId: String): List<MoneyEntryEntity>

    @Insert
    suspend fun insertMoneyEntry(entry: MoneyEntryEntity)

    @Query("SELECT * FROM due_parties WHERE businessId = :businessId ORDER BY name ASC")
    fun observeDueParties(businessId: String): Flow<List<DuePartyEntity>>

    @Query("SELECT * FROM due_parties WHERE businessId = :businessId")
    suspend fun getAllDueParties(businessId: String): List<DuePartyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDueParty(party: DuePartyEntity)

    @Update
    suspend fun updateDueParty(party: DuePartyEntity)

    @Query("SELECT * FROM shop_profile WHERE businessId = :businessId LIMIT 1")
    fun observeShopProfile(businessId: String): Flow<ShopProfileEntity?>

    @Query("SELECT * FROM shop_profile WHERE businessId = :businessId LIMIT 1")
    suspend fun getShopProfile(businessId: String): ShopProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShopProfile(profile: ShopProfileEntity)

    @Query("DELETE FROM money_entries")
    suspend fun deleteAllMoneyEntries()

    @Query("DELETE FROM due_parties")
    suspend fun deleteAllDueParties()

    @Query("DELETE FROM shop_profile")
    suspend fun deleteAllShopProfiles()
}
