package com.example.gymtrackermobile.model

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "user_favorites",
    primaryKeys = ["userId", "exerciseId"],
    indices = [
        Index(value = ["userId"]),
        Index(value = ["exerciseId"])
    ]
)
data class UserFavoriteEntity(
    val userId: String,
    val exerciseId: String
)
