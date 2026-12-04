package com.forgis.ironhabits.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppMigrationsTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun migrate1To2_existingIntervalRoutinesBecomeOncePerInterval() {
        helper.createDatabase(DB, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO routines (id, name, measureType, targetValue, recurrenceType, weekDaysMask,
                    intervalDays, startDate, createdAt, sortOrder, archived)
                VALUES (1, 'Aspirar', 'BOOLEAN', 1.0, 'EVERY_N_DAYS', 127, 3, 20394, 0, 0, 0)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(DB, 2, true, AppMigrations.MIGRATION_1_2).use { db ->
            db.query("SELECT intervalDays, timesPerInterval FROM routines WHERE id = 1").use { c ->
                c.moveToFirst()
                assertEquals(3, c.getInt(0))
                assertEquals(1, c.getInt(1))
            }
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
