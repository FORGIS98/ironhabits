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

    /**
     * Impulses switch from the EMA score in `[-1, 1]` to the exponential-step score in
     * `[-47.27, 21.27]`, and habits gain a manual score reset. The old snapshots are on another
     * scale and cannot be converted, so the table is recreated empty (also renaming `emaScore` to
     * `score`): the idempotent rollover rebuilds every snapshot from the tap history on next start.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE impulse_habits ADD COLUMN scoreResetAt INTEGER")
            db.execSQL("ALTER TABLE impulse_habits ADD COLUMN scoreResetOn INTEGER")
            db.execSQL("DROP TABLE impulse_daily_snapshots")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `impulse_daily_snapshots` (`habitId` INTEGER NOT NULL, " +
                    "`logicalDate` INTEGER NOT NULL, `posCount` INTEGER NOT NULL, `negCount` INTEGER NOT NULL, " +
                    "`score` REAL NOT NULL, PRIMARY KEY(`habitId`, `logicalDate`), FOREIGN KEY(`habitId`) " +
                    "REFERENCES `impulse_habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
