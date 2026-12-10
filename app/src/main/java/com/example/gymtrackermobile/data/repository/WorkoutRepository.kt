package com.example.gymtrackermobile.data.repository

import com.example.gymtrackermobile.data.local.WorkoutDao
import com.example.gymtrackermobile.model.WorkoutEntity
import com.example.gymtrackermobile.model.WorkoutLimits
import com.example.gymtrackermobile.model.WorkoutSetEntity
import com.example.gymtrackermobile.model.WorkoutSummary
import com.example.gymtrackermobile.model.WorkoutWithSets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class WorkoutRepository(private val dao: WorkoutDao) {

    fun observeSummaries(userId: String): Flow<List<WorkoutSummary>> =
        dao.observeSummaries(userId)

    suspend fun getWorkoutWithSets(workoutId: String, userId: String): WorkoutWithSets? =
        dao.observeWorkoutWithSets(workoutId).first()
            ?.takeIf { it.workout.userId == userId }

    suspend fun save(workout: WorkoutEntity, sets: List<WorkoutSetEntity>): String =
        dao.saveWorkoutWithSets(workout, sets)

    suspend fun start(workoutId: String) =
        dao.startWorkout(workoutId, System.currentTimeMillis())

    suspend fun finish(workoutId: String) =
        dao.finishWorkout(workoutId, System.currentTimeMillis())

    suspend fun delete(workoutId: String, userId: String) =
        dao.deleteWorkout(workoutId, userId)

    suspend fun duplicate(workoutId: String, userId: String, copySuffix: String): String? {
        val source = getWorkoutWithSets(workoutId, userId) ?: return null
        val now = System.currentTimeMillis()
        val copy = WorkoutEntity(
            userId = userId,
            name = "${source.workout.name} $copySuffix".take(WorkoutLimits.MAX_NAME_LENGTH),
            createdAt = now,
            updatedAt = now
        )
        return dao.saveWorkoutWithSets(copy, source.sets.map { it.copy(id = 0) })
    }
}