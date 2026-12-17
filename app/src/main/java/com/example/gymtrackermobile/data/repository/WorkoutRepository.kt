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
        dao.observeWorkoutWithSets(workoutId, userId).first()

    suspend fun save(workout: WorkoutEntity, sets: List<WorkoutSetEntity>, currentUserId: String): Result<String> {
        if (workout.userId != currentUserId || currentUserId.isBlank()) {
            return Result.failure(IllegalStateException("Ação não permitida para este utilizador."))
        }
        val id = dao.saveWorkoutWithSets(workout, sets)
        return Result.success(id)
    }

    suspend fun start(workoutId: String, userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Sessão inválida."))
        val updatedRows = dao.startWorkout(workoutId, userId, System.currentTimeMillis())
        return if (updatedRows > 0) Result.success(Unit) else Result.failure(IllegalStateException("Não foi possível iniciar o treino."))
    }

    suspend fun finish(workoutId: String, userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Sessão inválida."))
        val updatedRows = dao.finishWorkout(workoutId, userId, System.currentTimeMillis())
        return if (updatedRows > 0) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Um treino em Rascunho tem de ser iniciado antes de ser concluído."))
        }
    }

    suspend fun delete(workoutId: String, userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Sessão inválida."))
        dao.markDeleted(workoutId, userId, System.currentTimeMillis())
        return Result.success(Unit)
    }

    suspend fun duplicate(workoutId: String, userId: String, copySuffix: String): String? {
        val source = getWorkoutWithSets(workoutId, userId) ?: return null
        val now = System.currentTimeMillis()
        val copy = WorkoutEntity(
            userId = userId,
            name = "${source.workout.name} $copySuffix".take(WorkoutLimits.MAX_NAME_LENGTH),
            createdAt = now,
            updatedAt = now
        )
        return dao.saveWorkoutWithSets(
            copy,
            source.sets.map { it.copy(id = java.util.UUID.randomUUID().toString()) }
        )
    }
}
