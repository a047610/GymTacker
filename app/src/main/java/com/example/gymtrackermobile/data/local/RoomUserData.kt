package com.example.gymtrackermobile.data.local

import androidx.room.withTransaction
import com.example.gymtrackermobile.data.repository.LocalUserData

/** Apaga do Room só o que é de um utilizador. O catálogo de exercícios é de todos e fica. */
class RoomUserData(private val database: AppDatabase) : LocalUserData {

    override suspend fun deleteAllUserData(userId: String) {
        database.withTransaction {
            // As séries saem com os treinos (chave estrangeira em CASCADE)
            database.workoutDao().deleteAllForUser(userId)
            database.userFavoriteDao().deleteAllForUser(userId)
        }
    }

    override suspend fun markWorkoutsForResend(userId: String) =
        database.workoutDao().markAllForResend(userId)
}
