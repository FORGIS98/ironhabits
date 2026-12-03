package com.forgis.ironhabits.data.local

import androidx.room.migration.Migration

/**
 * Explicit migrations only: destructive fallback is never enabled, user history must survive
 * every upgrade. When bumping [AppDatabase] version N → N+1:
 * 1. add `val MIGRATION_N_N1 = object : Migration(N, N + 1) { ... }` here,
 * 2. append it to [ALL],
 * 3. commit the new exported schema in `app/schemas/` and add a `MigrationTestHelper` test.
 */
object AppMigrations {
    val ALL: Array<Migration> = emptyArray()
}
