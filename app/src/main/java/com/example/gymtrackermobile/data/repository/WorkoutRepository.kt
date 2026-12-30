package com.example.gymtrackermobile.data.repository

import com.example.gymtrackermobile.data.local.WorkoutDao
import com.example.gymtrackermobile.data.remote.FirestoreRemoteDataSource
import com.example.gymtrackermobile.model.WorkoutEntity
import com.example.gymtrackermobile.model.WorkoutLimits
import com.example.gymtrackermobile.model.WorkoutSetEntity
import com.example.gymtrackermobile.model.UserStats
import com.example.gymtrackermobile.model.WorkoutSummary
import com.example.gymtrackermobile.model.WorkoutWithSets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Vive tanto como a app: o envio continua mesmo que o ecrã feche. */
private val appSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

class WorkoutRepository(
    private val dao: WorkoutDao,
    private val remoteDataSource: FirestoreRemoteDataSource = FirestoreRemoteDataSource(),
    private val syncScope: CoroutineScope = appSyncScope
) {

    fun observeSummaries(userId: String): Flow<List<WorkoutSummary>> =
        dao.observeSummaries(userId)

    fun observeCompletedSummaries(userId: String): Flow<List<WorkoutSummary>> =
        dao.observeCompletedSummaries(userId)

    fun observeUserStats(userId: String): Flow<UserStats> =
        dao.observeUserStats(userId)

    suspend fun getWorkoutWithSets(workoutId: String, userId: String): WorkoutWithSets? =
        dao.observeWorkoutWithSets(workoutId, userId).first()

    suspend fun save(workout: WorkoutEntity, sets: List<WorkoutSetEntity>, currentUserId: String): Result<String> {
        if (workout.userId != currentUserId || currentUserId.isBlank()) {
            return Result.failure(IllegalStateException("Ação não permitida para este utilizador."))
        }
        val id = dao.saveWorkoutWithSets(workout, sets)
        val updated = getWorkoutWithSets(id, currentUserId)
        if (updated != null) {
            pushInBackground(currentUserId, updated)
        }
        return Result.success(id)
    }

    suspend fun start(workoutId: String, userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Sessão inválida."))
        val updatedRows = dao.startWorkout(workoutId, userId, System.currentTimeMillis())
        if (updatedRows > 0) {
            val updated = getWorkoutWithSets(workoutId, userId)
            if (updated != null) {
                pushInBackground(userId, updated)
            }
            return Result.success(Unit)
        }
        return Result.failure(IllegalStateException("Não foi possível iniciar o treino."))
    }

    suspend fun finish(workoutId: String, userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Sessão inválida."))
        val updatedRows = dao.finishWorkout(workoutId, userId, System.currentTimeMillis())
        if (updatedRows > 0) {
            val updated = getWorkoutWithSets(workoutId, userId)
            if (updated != null) {
                pushInBackground(userId, updated)
            }
            return Result.success(Unit)
        }
        return Result.failure(IllegalStateException("Um treino em Rascunho tem de ser iniciado antes de ser concluído."))
    }

    suspend fun delete(workoutId: String, userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Sessão inválida."))
        val now = System.currentTimeMillis()
        dao.markDeleted(workoutId, userId, now)
        syncScope.launch {
            remoteDataSource.markWorkoutDeleted(userId, workoutId, now)
                .onSuccess { dao.markSynced(workoutId, userId, now) }
        }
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
        val newId = dao.saveWorkoutWithSets(
            copy,
            source.sets.map { it.copy(id = java.util.UUID.randomUUID().toString()) }
        )
        val duplicated = getWorkoutWithSets(newId, userId)
        if (duplicated != null) {
            pushInBackground(userId, duplicated)
        }
        return newId
    }

    /**
     * Envia sem bloquear quem chama. Sem rede, o Firestore só responde quando ela voltar;
     * até lá o treino fica com needsSync = true.
     */
    private fun pushInBackground(userId: String, workout: WorkoutWithSets) {
        syncScope.launch {
            remoteDataSource.syncWorkout(userId, workout)
                .onSuccess { dao.markSynced(workout.workout.id, userId, workout.workout.updatedAt) }
        }
    }

    /**
     * Ouve o Firestore em tempo real. Na primeira resposta, aplica primeiro o que é mais
     * recente no servidor e só depois reenvia o que ficou pendente no telemóvel.
     */
    fun startRemoteSync(userId: String, scope: CoroutineScope) {
        if (userId.isBlank()) return
        scope.launch {
            var pendingSent = false
            remoteDataSource.observeRemoteWorkouts(userId).collect { remoteList ->
                remoteList.forEach { applyRemote(userId, it) }
                if (!pendingSent) {
                    pendingSent = true
                    dao.getPendingWithSets(userId).forEach { pushInBackground(userId, it) }
                }
            }
        }
    }

    /** Ganha a versão com o updatedAt mais recente. */
    private suspend fun applyRemote(userId: String, remote: WorkoutWithSets) {
        val local = dao.findIncludingDeleted(remote.workout.id, userId)
        val isNewer = if (local == null) {
            remote.workout.deletedAt == null
        } else {
            remote.workout.updatedAt > local.updatedAt
        }
        if (isNewer) dao.saveFromRemote(remote.workout, remote.sets)
    }
}
