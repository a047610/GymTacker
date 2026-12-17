package com.example.gymtrackermobile.data.remote

import com.example.gymtrackermobile.model.WorkoutEntity
import com.example.gymtrackermobile.model.WorkoutSetEntity
import com.example.gymtrackermobile.model.WorkoutWithSets
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestoreSettings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreRemoteDataSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    init {
        runCatching {
            val settings = firestoreSettings {
                isPersistenceEnabled = true
            }
            firestore.firestoreSettings = settings
        }
    }

    suspend fun syncWorkout(userId: String, workoutWithSets: WorkoutWithSets): Result<Unit> = runCatching {
        if (userId.isBlank()) return Result.success(Unit)
        val workout = workoutWithSets.workout
        val docRef = firestore.collection("users")
            .document(userId)
            .collection("workouts")
            .document(workout.id)

        val setsData = workoutWithSets.sets.map { set ->
            mapOf(
                "id" to set.id,
                "workoutId" to set.workoutId,
                "exerciseId" to set.exerciseId,
                "exerciseName" to set.exerciseName,
                "setNumber" to set.setNumber,
                "weightKg" to set.weightKg,
                "reps" to set.reps,
                "createdAt" to set.createdAt
            )
        }

        val data = mapOf(
            "id" to workout.id,
            "userId" to workout.userId,
            "name" to workout.name,
            "createdAt" to workout.createdAt,
            "updatedAt" to workout.updatedAt,
            "startedAt" to workout.startedAt,
            "finishedAt" to workout.finishedAt,
            "deletedAt" to workout.deletedAt,
            "sets" to setsData
        )

        docRef.set(data, SetOptions.merge()).await()
    }

    suspend fun markWorkoutDeleted(userId: String, workoutId: String, deletedAt: Long): Result<Unit> = runCatching {
        if (userId.isBlank()) return Result.success(Unit)
        firestore.collection("users")
            .document(userId)
            .collection("workouts")
            .document(workoutId)
            .update(
                mapOf(
                    "deletedAt" to deletedAt,
                    "updatedAt" to deletedAt
                )
            ).await()
    }

    suspend fun syncFavorite(userId: String, exerciseId: String, isFavorite: Boolean): Result<Unit> = runCatching {
        if (userId.isBlank()) return Result.success(Unit)
        val docRef = firestore.collection("users")
            .document(userId)
            .collection("favorites")
            .document(exerciseId)

        if (isFavorite) {
            docRef.set(mapOf("exerciseId" to exerciseId, "updatedAt" to System.currentTimeMillis())).await()
        } else {
            docRef.delete().await()
        }
    }

    fun observeRemoteWorkouts(userId: String): Flow<List<WorkoutWithSets>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(userId)
            .collection("workouts")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    val id = doc.getString("id") ?: doc.id
                    val name = doc.getString("name") ?: return@mapNotNull null
                    val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    val updatedAt = doc.getLong("updatedAt") ?: createdAt
                    val startedAt = doc.getLong("startedAt")
                    val finishedAt = doc.getLong("finishedAt")
                    val deletedAt = doc.getLong("deletedAt")

                    val workout = WorkoutEntity(
                        id = id,
                        userId = userId,
                        name = name,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        startedAt = startedAt,
                        finishedAt = finishedAt,
                        deletedAt = deletedAt,
                        needsSync = false
                    )

                    @Suppress("UNCHECKED_CAST")
                    val rawSets = doc.get("sets") as? List<Map<String, Any>> ?: emptyList()
                    val sets = rawSets.mapNotNull { map ->
                        val setId = map["id"] as? String ?: return@mapNotNull null
                        val exerciseId = map["exerciseId"] as? String ?: return@mapNotNull null
                        val exerciseName = map["exerciseName"] as? String ?: ""
                        val setNumber = (map["setNumber"] as? Long)?.toInt() ?: 1
                        val weightKg = (map["weightKg"] as? Number)?.toDouble() ?: 0.0
                        val reps = (map["reps"] as? Long)?.toInt() ?: 0
                        val setCreatedAt = (map["createdAt"] as? Long) ?: createdAt

                        WorkoutSetEntity(
                            id = setId,
                            workoutId = id,
                            exerciseId = exerciseId,
                            exerciseName = exerciseName,
                            setNumber = setNumber,
                            weightKg = weightKg,
                            reps = reps,
                            createdAt = setCreatedAt
                        )
                    }

                    WorkoutWithSets(workout = workout, sets = sets)
                }

                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    fun observeRemoteFavorites(userId: String): Flow<List<String>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(userId)
            .collection("favorites")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.map { doc -> doc.id }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }
}
