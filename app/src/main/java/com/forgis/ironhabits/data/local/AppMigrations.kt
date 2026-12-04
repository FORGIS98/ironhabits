package com.forgis.ironhabits.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit migrations only: destructive fallback is never enabled, user history must survive
 * every upgrade. When bumping [AppDatabase] version N → N+1:
 * 1. add `val MIGRATION_N_N1 = object : Migration(N, N + 1) { ... }` here,
 * 2. append it to [ALL],
 * 3. commit the new exported schema in `app/schemas/` and add a `MigrationTestHelper` test.
 */
object AppMigrations {

    /** Every-N-days routines gain "times per interval"; existing ones keep meaning "once". */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE routines ADD COLUMN timesPerInterval INTEGER NOT NULL DEFAULT 1")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
