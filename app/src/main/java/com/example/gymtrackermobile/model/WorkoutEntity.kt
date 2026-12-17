package com.example.gymtrackermobile.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID
import androidx.room.ColumnInfo


const val NEW_WORKOUT_ID = "new"

@Entity(
    tableName = "workouts",
    indices = [Index("userId")]
)
data class WorkoutEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val userId: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val deletedAt: Long? = null,
    @ColumnInfo(defaultValue = "1") val needsSync: Boolean = true
)

enum class WorkoutStatus {
    DRAFT,
    IN_PROGRESS,
    COMPLETED
}

fun WorkoutEntity.status(): WorkoutStatus = when {
    finishedAt != null -> WorkoutStatus.COMPLETED
    startedAt != null -> WorkoutStatus.IN_PROGRESS
    else -> WorkoutStatus.DRAFT
}