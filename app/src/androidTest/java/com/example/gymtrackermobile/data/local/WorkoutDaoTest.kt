package com.example.gymtrackermobile.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.gymtrackermobile.model.UserFavoriteEntity
import com.example.gymtrackermobile.model.WorkoutEntity
import com.example.gymtrackermobile.model.WorkoutSetEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: WorkoutDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        dao = db.workoutDao()
    }

    @After
    fun tearDown() = db.close()

    private fun workout(id: String, userId: String = "u1") =
        WorkoutEntity(id = id, userId = userId, name = "Treino $id", createdAt = 100L)

    private fun set(id: String, workoutId: String, weight: Double, reps: Int) = WorkoutSetEntity(
        id = id,
        workoutId = workoutId,
        exerciseId = "e1",
        exerciseName = "Supino",
        setNumber = 1,
        weightKg = weight,
        reps = reps,
        createdAt = 100L
    )

    @Test
    fun usersOnlySeeTheirOwnWorkouts() = runBlocking {
        dao.saveWorkoutWithSets(workout("a", "u1"), emptyList())
        dao.saveWorkoutWithSets(workout("b", "u2"), emptyList())

        assertEquals(listOf("a"), dao.observeSummaries("u1").first().map { it.id })
        assertEquals(listOf("b"), dao.observeSummaries("u2").first().map { it.id })
    }

    @Test
    fun summaryAddsUpVolume() = runBlocking {
        dao.saveWorkoutWithSets(
            workout("a"),
            listOf(set("s1", "a", 80.0, 10), set("s2", "a", 60.0, 12))
        )

        val summary = dao.observeSummaries("u1").first().single()
        assertEquals(1520.0, summary.totalVolume, 0.001)
        assertEquals(2, summary.setCount)
    }

    @Test
    fun deletedWorkoutIsHiddenButStillPending() = runBlocking {
        dao.saveWorkoutWithSets(workout("a"), emptyList())
        dao.markDeleted("a", "u1", 200L)

        assertTrue(dao.observeSummaries("u1").first().isEmpty())
        assertNotNull(dao.findIncludingDeleted("a", "u1")?.deletedAt)
        assertEquals(1, dao.getPendingWithSets("u1").size)
    }

    @Test
    fun markSyncedIgnoresWorkoutChangedMeanwhile() = runBlocking {
        dao.saveWorkoutWithSets(workout("a"), emptyList())
        dao.startWorkout("a", "u1", 200L)

        // Resposta do envio antigo (updatedAt = 100): ainda falta enviar a mudança de 200
        dao.markSynced("a", "u1", 100L)
        assertEquals(1, dao.getPendingWithSets("u1").size)

        dao.markSynced("a", "u1", 200L)
        assertTrue(dao.getPendingWithSets("u1").isEmpty())
    }

    @Test
    fun workoutFromRemoteIsNotPending() = runBlocking {
        dao.saveFromRemote(workout("a"), listOf(set("s1", "a", 80.0, 10)))

        assertEquals(1, dao.observeSummaries("u1").first().size)
        assertTrue(dao.getPendingWithSets("u1").isEmpty())
    }

    @Test
    fun deletingOneUserKeepsTheOther() = runBlocking {
        listOf("u1" to "a", "u2" to "b").forEach { (user, id) ->
            dao.saveWorkoutWithSets(workout(id, user), listOf(set("s-$id", id, 80.0, 10)))
            db.userFavoriteDao().addFavorite(UserFavoriteEntity(user, "e1"))
        }
        // Os treinos marcados como apagados também têm de sair
        dao.saveWorkoutWithSets(workout("c", "u1"), emptyList())
        dao.markDeleted("c", "u1", 200L)

        RoomUserData(db).deleteAllUserData("u1")

        assertTrue(dao.observeSummaries("u1").first().isEmpty())
        assertEquals(null, dao.findIncludingDeleted("c", "u1"))
        assertEquals(0.0, dao.observeWorkoutVolume("a").first(), 0.001)
        assertTrue(db.userFavoriteDao().getFavoriteExerciseIds("u1").isEmpty())

        assertEquals(800.0, dao.observeSummaries("u2").first().single().totalVolume, 0.001)
        assertEquals(listOf("e1"), db.userFavoriteDao().getFavoriteExerciseIds("u2"))
    }

    @Test
    fun markAllForResendOnlyTouchesThatUser() = runBlocking {
        dao.saveFromRemote(workout("a", "u1"), emptyList())
        dao.saveFromRemote(workout("b", "u2"), emptyList())

        dao.markAllForResend("u1")

        assertEquals(1, dao.getPendingWithSets("u1").size)
        assertTrue(dao.getPendingWithSets("u2").isEmpty())
    }
}
