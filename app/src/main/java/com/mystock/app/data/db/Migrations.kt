package com.mystock.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit migrations only. Production code NEVER calls fallbackToDestructiveMigration().
 * MIGRATION_1_2 is prepared for the next schema evolution and registered so future
 * upgrades always run through a deterministic, data-preserving path.
 */
object Migrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Placeholder data-preserving migration: schema v1 is already complete.
            // Future releases add columns/tables here with explicit SQL statements.
            db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_movements_productId_createdAt ON stock_movements(productId, createdAt)")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
