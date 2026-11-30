package com.example.gymtrackermobile.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

data class ExerciseDto(
    val id: String? = null,
    val name: String? = null,
    val level: String? = null,
    val equipment: String? = null,
    val category: String? = null,
    val primaryMuscles: List<String>? = null,
    val secondaryMuscles: List<String>? = null,
    val instructions: List<String>? = null,
    val images: List<String>? = null
)

interface ExerciseApiService {
    @GET("yuhonas/free-exercise-db/main/dist/exercises.json")
    suspend fun getExercises(): List<ExerciseDto>

    companion object {
        private const val BASE_URL = "https://raw.githubusercontent.com/"
        const val IMAGES_BASE_URL = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/"

        fun create(): ExerciseApiService {
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ExerciseApiService::class.java)
        }
    }
}