package com.example.gymtrackermobile.repository

import com.example.gymtrackermobile.data.local.ExerciseDao
import com.example.gymtrackermobile.data.remote.ExerciseApiService
import com.example.gymtrackermobile.data.remote.ExerciseDto
import com.example.gymtrackermobile.model.ExerciseEntity

class ExerciseRepository(
    private val exerciseDao: ExerciseDao? = null,
    private val apiService: ExerciseApiService = ExerciseApiService.create()
) {
    suspend fun fetchExercisesFromApi(): Result<List<ExerciseEntity>> {
        return try {
            val remoteList = apiService.getExercises()
            val entities = remoteList
                .filter { !it.name.isNullOrBlank() }
                .mapIndexed { index, dto -> dto.toEntity(index) }

            if (entities.isNotEmpty()) {
                exerciseDao?.replaceAll(entities)
            }
            Result.success(entities)
        } catch (e: Exception) {
            val cached = exerciseDao?.getAll().orEmpty()
            if (cached.isNotEmpty()) {
                Result.success(cached)
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun ensureExercisesLoaded(): List<ExerciseEntity> {
        val cached = exerciseDao?.getAll().orEmpty()
        if (cached.isNotEmpty()) {
            return cached
        }
        val result = fetchExercisesFromApi()
        return result.getOrDefault(emptyList())
    }

    private fun ExerciseDto.toEntity(fallbackIndex: Int): ExerciseEntity {
        val cleanName = name.orEmpty().trim()
        val safeId = id?.takeIf { it.isNotBlank() }
            ?: "${cleanName.lowercase().replace(" ", "_")}_$fallbackIndex"

        return ExerciseEntity(
            id = safeId,
            name = cleanName,
            level = level?.takeIf { it.isNotBlank() },
            equipment = equipment?.takeIf { it.isNotBlank() },
            category = category?.takeIf { it.isNotBlank() },
            primaryMuscles = primaryMuscles.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
            secondaryMuscles = secondaryMuscles.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
            instructions = instructions.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
            images = images.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
        )
    }
}