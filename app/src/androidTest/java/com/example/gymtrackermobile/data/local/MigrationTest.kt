package com.example.gymtrackermobile.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migration3To4KeepsWorkoutsAndSets() {
        helper.createDatabase(DB_NAME, 3).use { db ->
            db.execSQL(
                "INSERT INTO workouts (id, userId, name, createdAt, updatedAt, startedAt, finishedAt) " +
                        "VALUES ('w1', 'u1', 'Peito', 100, 200, NULL, NULL)"
            )
            db.execSQL(
                "INSERT INTO workout_sets " +
                        "(id, workoutId, exerciseId, exerciseName, setNumber, weightKg, reps, createdAt) " +
                        "VALUES ('s1', 'w1', 'e1', 'Supino', 1, 80.0, 10, 100)"
            )
        }

        // Também valida o resultado contra o 4.json
        val db = helper.runMigrationsAndValidate(DB_NAME, 4, true, MIGRATION_3_4)

        db.query("SELECT name, updatedAt, deletedAt, needsSync FROM workouts WHERE id = 'w1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Peito", c.getString(0))
            assertEquals(200L, c.getLong(1))
            assertTrue(c.isNull(2))
            assertEquals(1, c.getInt(3))
        }
        db.query("SELECT COUNT(*) FROM workout_sets WHERE workoutId = 'w1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.close()
    }

    private companion object {
        const val DB_NAME = "migration-test.db"
    }
}
