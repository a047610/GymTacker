package com.example.gymtrackermobile.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.gymtrackermobile.model.UserFavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserFavoriteDao {

    @Query("SELECT exerciseId FROM user_favorites WHERE userId = :userId")
    fun observeFavoriteExerciseIds(userId: String): Flow<List<String>>

    @Query("SELECT exerciseId FROM user_favorites WHERE userId = :userId")
    suspend fun getFavoriteExerciseIds(userId: String): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM user_favorites WHERE userId = :userId AND exerciseId = :exerciseId)")
    suspend fun isFavorite(userId: String, exerciseId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: UserFavoriteEntity)

    @Query("DELETE FROM user_favorites WHERE userId = :userId AND exerciseId = :exerciseId")
    suspend fun removeFavorite(userId: String, exerciseId: String)

    @Query("DELETE FROM user_favorites WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
