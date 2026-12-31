package com.mystock.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        BusinessEntity::class,
        LocationEntity::class,
        CategoryEntity::class,
        ProductEntity::class,
        StockBalanceEntity::class,
        StockMovementEntity::class,
        MoneyEntryEntity::class,
        DuePartyEntity::class,
        ShopProfileEntity::class,
        FeatureInterestEntity::class,
        AppPrefEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class MyStockDatabase : RoomDatabase() {
    abstract fun stockDao(): StockDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun prefsDao(): PrefsDao

    companion object {
        const val DATABASE_NAME = "mystock.db"

        @Volatile
        private var INSTANCE: MyStockDatabase? = null

        fun getInstance(context: Context): MyStockDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MyStockDatabase::class.java,
                    DATABASE_NAME
                ).addMigrations(*Migrations.ALL).build().also { INSTANCE = it }
            }
    }
}
