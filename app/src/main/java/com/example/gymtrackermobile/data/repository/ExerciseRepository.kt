package com.example.gymtrackermobile.repository

import com.example.gymtrackermobile.data.local.ExerciseDao
import com.example.gymtrackermobile.data.remote.ExerciseApiService
import com.example.gymtrackermobile.data.remote.ExerciseDto
import com.example.gymtrackermobile.model.ExerciseEntity

private val fallbackExercises = listOf(
    ExerciseEntity(
        id = "supino_reto",
        name = "Supino Reto com Barra",
        level = "beginner",
        equipment = "barbell",
        category = "chest",
        primaryMuscles = listOf("chest"),
        secondaryMuscles = listOf("shoulders", "triceps"),
        instructions = listOf("Deite-se no banco, segure a barra e empurre para cima."),
        images = emptyList()
    ),
    ExerciseEntity(
        id = "agachamento_barra",
        name = "Agachamento com Barra",
        level = "beginner",
        equipment = "barbell",
        category = "legs",
        primaryMuscles = listOf("quadriceps"),
        secondaryMuscles = listOf("glutes", "calves"),
        instructions = listOf("Coloque a barra nos ombros e agache até 90 graus."),
        images = emptyList()
    ),
    ExerciseEntity(
        id = "peso_morto",
        name = "Peso Morto",
        level = "intermediate",
        equipment = "barbell",
        category = "back",
        primaryMuscles = listOf("lower back", "glutes"),
        secondaryMuscles = listOf("hamstrings", "forearms"),
        instructions = listOf("Levante a barra do chão mantendo as costas direitas."),
        images = emptyList()
    ),
    ExerciseEntity(
        id = "puxada_frente",
        name = "Puxada à Frente na Polia",
        level = "beginner",
        equipment = "cable",
        category = "back",
        primaryMuscles = listOf("lats"),
        secondaryMuscles = listOf("biceps"),
        instructions = listOf("Puxe a barra em direção ao peito mantendo a postura."),
        images = emptyList()
    ),
    ExerciseEntity(
        id = "press_militar",
        name = "Press Militar de Ombros",
        level = "beginner",
        equipment = "barbell",
        category = "shoulders",
        primaryMuscles = listOf("shoulders"),
        secondaryMuscles = listOf("triceps"),
        instructions = listOf("Empurre a barra para cima a partir dos ombros."),
        images = emptyList()
    ),
    ExerciseEntity(
        id = "biceps_curl",
        name = "Curl de Bíceps com Halteres",
        level = "beginner",
        equipment = "dumbbell",
        category = "arms",
        primaryMuscles = listOf("biceps"),
        secondaryMuscles = listOf("forearms"),
        instructions = listOf("Dobre os cotovelos elevando os halteres."),
        images = emptyList()
    ),
    ExerciseEntity(
        id = "triceps_pulley",
        name = "Tríceps na Polia Alta",
        level = "beginner",
        equipment = "cable",
        category = "arms",
        primaryMuscles = listOf("triceps"),
        secondaryMuscles = emptyList(),
        instructions = listOf("Empurre a barra da polia para baixo estendendo os cotovelos."),
        images = emptyList()
    )
)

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
                exerciseDao?.insertAll(fallbackExercises)
                Result.success(fallbackExercises)
            }
        }
    }

    suspend fun ensureExercisesLoaded(): List<ExerciseEntity> {
        val cached = exerciseDao?.getAll().orEmpty()
        if (cached.isNotEmpty()) {
            return cached
        }
        val result = fetchExercisesFromApi()
        return result.getOrDefault(fallbackExercises)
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
