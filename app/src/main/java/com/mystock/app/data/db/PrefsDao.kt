package com.mystock.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PrefsDao {
    @Query("SELECT value FROM app_prefs WHERE key = :key LIMIT 1")
    suspend fun getPref(key: String): String?

    @Query("SELECT * FROM app_prefs")
    suspend fun getAllPrefs(): List<AppPrefEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPref(pref: AppPrefEntity)

    @Query("SELECT * FROM feature_interest ORDER BY featureKey ASC")
    fun observeFeatureInterests(): Flow<List<FeatureInterestEntity>>

    @Query("SELECT * FROM feature_interest")
    suspend fun getAllFeatureInterests(): List<FeatureInterestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putFeatureInterest(interest: FeatureInterestEntity)

    @Query("DELETE FROM app_prefs")
    suspend fun deleteAllPrefs()

    @Query("DELETE FROM feature_interest")
    suspend fun deleteAllFeatureInterests()
}
