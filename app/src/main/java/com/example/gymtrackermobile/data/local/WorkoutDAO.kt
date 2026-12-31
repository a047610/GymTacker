package com.example.gymtrackermobile.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.gymtrackermobile.model.UserStats
import com.example.gymtrackermobile.model.WorkoutEntity
import com.example.gymtrackermobile.model.WorkoutSetEntity
import com.example.gymtrackermobile.model.WorkoutSummary
import com.example.gymtrackermobile.model.WorkoutWithSets
import kotlinx.coroutines.flow.Flow

private const val SUMMARY_SELECT =
    "SELECT w.id AS id, " +
            "w.name AS name, " +
            "w.createdAt AS createdAt, " +
            "w.updatedAt AS updatedAt, " +
            "w.startedAt AS startedAt, " +
            "w.finishedAt AS finishedAt, " +
            "COALESCE(SUM(s.weightKg * s.reps), 0.0) AS totalVolume, " +
            "COUNT(s.id) AS setCount, " +
            "COUNT(DISTINCT s.exerciseId) AS exerciseCount " +
            "FROM workouts w " +
            "LEFT JOIN workout_sets s ON s.workoutId = w.id "

@Dao
abstract class WorkoutDao {

    // ---------- Treinos ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertWorkout(workout: WorkoutEntity)

    @Update
    abstract suspend fun updateWorkout(workout: WorkoutEntity)

    @Query("UPDATE workouts SET deletedAt = :deletedAt, updatedAt = :deletedAt, needsSync = 1 WHERE id = :workoutId AND userId = :userId")
    abstract suspend fun markDeleted(workoutId: String, userId: String, deletedAt: Long)

    /** Só marca como enviado se o treino não mudou entretanto (mesmo updatedAt). */
    @Query("UPDATE workouts SET needsSync = 0 WHERE id = :workoutId AND userId = :userId AND updatedAt = :updatedAt")
    abstract suspend fun markSynced(workoutId: String, userId: String, updatedAt: Long)

    @Query("DELETE FROM workouts WHERE userId = :userId")
    abstract suspend fun deleteAllForUser(userId: String)

    /** Volta a pôr os treinos por enviar, se apagar a conta falhar a meio. */
    @Query("UPDATE workouts SET needsSync = 1 WHERE userId = :userId AND deletedAt IS NULL")
    abstract suspend fun markAllForResend(userId: String)

    @Query("UPDATE workouts SET startedAt = :startedAt, updatedAt = :startedAt, needsSync = 1 WHERE id = :workoutId AND userId = :userId AND startedAt IS NULL")
    abstract suspend fun startWorkout(workoutId: String, userId: String, startedAt: Long): Int

    @Query("UPDATE workouts SET finishedAt = :finishedAt, updatedAt = :finishedAt, needsSync = 1 WHERE id = :workoutId AND userId = :userId AND startedAt IS NOT NULL")
    abstract suspend fun finishWorkout(workoutId: String, userId: String, finishedAt: Long): Int

    @Query("SELECT * FROM workouts WHERE id = :workoutId AND userId = :userId AND deletedAt IS NULL")
    abstract suspend fun getWorkoutById(workoutId: String, userId: String): WorkoutEntity?

    /** Também devolve treinos apagados. A sync precisa disto para não os trazer de volta. */
    @Query("SELECT * FROM workouts WHERE id = :workoutId AND userId = :userId")
    abstract suspend fun findIncludingDeleted(workoutId: String, userId: String): WorkoutEntity?

    // ---------- Series ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSet(set: WorkoutSetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Update
    abstract suspend fun updateSet(set: WorkoutSetEntity)

    @Delete
    abstract suspend fun deleteSet(set: WorkoutSetEntity)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId")
    abstract suspend fun deleteSetsForWorkout(workoutId: String)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId AND exerciseId = :exerciseId")
    abstract suspend fun deleteSetsForExercise(workoutId: String, exerciseId: String)

    // ---------- Leitura com series ----------

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :workoutId AND userId = :userId AND deletedAt IS NULL")
    abstract fun observeWorkoutWithSets(workoutId: String, userId: String): Flow<WorkoutWithSets?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE userId = :userId AND deletedAt IS NULL ORDER BY updatedAt DESC")
    abstract suspend fun getAllWithSets(userId: String): List<WorkoutWithSets>

    /** Treinos por enviar, incluindo os apagados. */
    @Transaction
    @Query("SELECT * FROM workouts WHERE userId = :userId AND needsSync = 1")
    abstract suspend fun getPendingWithSets(userId: String): List<WorkoutWithSets>

    // ---------- Listas e metricas ----------

    @Query(SUMMARY_SELECT + "WHERE w.userId = :userId AND w.deletedAt IS NULL GROUP BY w.id ORDER BY w.updatedAt DESC")
    abstract fun observeSummaries(userId: String): Flow<List<WorkoutSummary>>

    @Query(
        SUMMARY_SELECT +
                "WHERE w.userId = :userId AND w.finishedAt IS NOT NULL AND w.deletedAt IS NULL " +
                "GROUP BY w.id ORDER BY w.finishedAt DESC"
    )
    abstract fun observeCompletedSummaries(userId: String): Flow<List<WorkoutSummary>>

    @Query(
        SUMMARY_SELECT +
                "WHERE w.userId = :userId AND w.finishedAt IS NOT NULL AND w.deletedAt IS NULL " +
                "GROUP BY w.id ORDER BY w.finishedAt DESC LIMIT 1"
    )
    abstract fun observeLastCompletedSummary(userId: String): Flow<WorkoutSummary?>

    @Query(
        "SELECT COUNT(DISTINCT w.id) AS completedWorkouts, " +
                "COALESCE(SUM(s.weightKg * s.reps), 0.0) AS totalVolume " +
                "FROM workouts w " +
                "LEFT JOIN workout_sets s ON s.workoutId = w.id " +
                "WHERE w.userId = :userId AND w.finishedAt IS NOT NULL AND w.deletedAt IS NULL"
    )
    abstract fun observeUserStats(userId: String): Flow<UserStats>

    @Query("SELECT COALESCE(SUM(weightKg * reps), 0.0) FROM workout_sets WHERE workoutId = :workoutId")
    abstract fun observeWorkoutVolume(workoutId: String): Flow<Double>

    // ---------- Guardar tudo de uma vez ----------

    /** Mudança feita na app: fica por enviar. */
    @Transaction
    open suspend fun saveWorkoutWithSets(
        workout: WorkoutEntity,
        sets: List<WorkoutSetEntity>
    ): String = replaceWorkoutWithSets(workout.copy(needsSync = true), sets)

    /** Dados vindos do Firestore: já estão no servidor, não ficam por enviar. */
    @Transaction
    open suspend fun saveFromRemote(
        workout: WorkoutEntity,
        sets: List<WorkoutSetEntity>
    ): String = replaceWorkoutWithSets(workout.copy(needsSync = false), sets)

    private suspend fun replaceWorkoutWithSets(
        workout: WorkoutEntity,
        sets: List<WorkoutSetEntity>
    ): String {
        insertWorkout(workout)
        deleteSetsForWorkout(workout.id)
        if (sets.isNotEmpty()) {
            insertSets(sets.map { set ->
                set.copy(
                    workoutId = workout.id,
                    id = if (set.id.isBlank()) java.util.UUID.randomUUID().toString() else set.id
                )
            })
        }
        return workout.id
    }
}

