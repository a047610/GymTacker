package com.example.gymtrackermobile.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymtrackermobile.data.local.AppDatabase
import com.example.gymtrackermobile.data.remote.FirestoreRemoteDataSource
import com.example.gymtrackermobile.data.repository.AuthRepository
import com.example.gymtrackermobile.model.ExerciseEntity
import com.example.gymtrackermobile.model.UserFavoriteEntity
import com.example.gymtrackermobile.repository.ExerciseRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CatalogUiState(
    val isLoading: Boolean = false,
    val exercises: List<ExerciseEntity> = emptyList(),
    val filteredExercises: List<ExerciseEntity> = emptyList(),
    val muscles: List<String> = listOf("Todos"),
    val selectedMuscle: String = "Todos",
    val searchQuery: String = "",
    val likedExerciseIds: Set<String> = emptySet(),
    val selectedExerciseIds: Set<String> = emptySet(),
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseCatalogViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = ExerciseRepository(exerciseDao = database.exerciseDao())
    private val favoriteDao = database.userFavoriteDao()
    private val authRepository = AuthRepository()
    private val remoteDataSource = FirestoreRemoteDataSource()

    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    init {
        loadExercises()

        viewModelScope.launch {
            authRepository.currentUserFlow
                .flatMapLatest { user ->
                    val uid = user?.uid
                    if (uid.isNullOrBlank()) flowOf(emptyList())
                    else favoriteDao.observeFavoriteExerciseIds(uid)
                }
                .collect { favoriteIds ->
                    _uiState.update { it.copy(likedExerciseIds = favoriteIds.toSet()) }
                }
        }

        viewModelScope.launch {
            authRepository.currentUserFlow.collect { user ->
                val uid = user?.uid
                if (!uid.isNullOrBlank()) {
                    remoteDataSource.observeRemoteFavorites(uid).collect { remoteFavs ->
                        remoteFavs.forEach { exerciseId ->
                            if (!favoriteDao.isFavorite(uid, exerciseId)) {
                                favoriteDao.addFavorite(UserFavoriteEntity(userId = uid, exerciseId = exerciseId))
                            }
                        }
                    }
                }
            }
        }
    }

    fun loadExercises() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            repository.fetchExercisesFromApi()
                .onSuccess { list ->
                    val availableMuscles = listOf("Todos") + list
                        .flatMap { it.primaryMuscles }
                        .map { muscle -> muscle.trim() }
                        .filter { it.isNotEmpty() }
                        .distinctBy { it.lowercase() }
                        .sortedBy { it.lowercase() }

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            exercises = list,
                            filteredExercises = filterList(
                                list = list,
                                query = state.searchQuery,
                                muscle = state.selectedMuscle
                            ),
                            muscles = availableMuscles,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { exception ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = exception.localizedMessage
                                ?: "Erro ao carregar exercícios da API."
                        )
                    }
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                filteredExercises = filterList(
                    list = state.exercises,
                    query = query,
                    muscle = state.selectedMuscle
                )
            )
        }
    }

    fun onMuscleSelected(muscle: String) {
        _uiState.update { state ->
            state.copy(
                selectedMuscle = muscle,
                filteredExercises = filterList(
                    list = state.exercises,
                    query = state.searchQuery,
                    muscle = muscle
                )
            )
        }
    }

    fun toggleLike(exerciseId: String) {
        val uid = authRepository.currentUser()?.uid ?: return
        viewModelScope.launch {
            val isLiked = favoriteDao.isFavorite(uid, exerciseId)
            if (isLiked) {
                favoriteDao.removeFavorite(uid, exerciseId)
                remoteDataSource.syncFavorite(uid, exerciseId, false)
            } else {
                favoriteDao.addFavorite(UserFavoriteEntity(userId = uid, exerciseId = exerciseId))
                remoteDataSource.syncFavorite(uid, exerciseId, true)
            }
        }
    }

    fun toggleSelection(exerciseId: String) {
        _uiState.update { state ->
            val updatedSelection = state.selectedExerciseIds.toMutableSet().apply {
                if (!add(exerciseId)) remove(exerciseId)
            }
            state.copy(selectedExerciseIds = updatedSelection)
        }
    }

    fun getSelectedExercises(): List<ExerciseEntity> {
        val currentState = _uiState.value
        return currentState.exercises.filter { it.id in currentState.selectedExerciseIds }
    }

    private fun filterList(
        list: List<ExerciseEntity>,
        query: String,
        muscle: String
    ): List<ExerciseEntity> {
        val trimmedQuery = query.trim()
        return list.filter { exercise ->
            val matchesMuscle = muscle.equals("Todos", ignoreCase = true) ||
                    exercise.primaryMuscles.any { it.equals(muscle, ignoreCase = true) }

            val matchesQuery = trimmedQuery.isEmpty() ||
                    exercise.name.contains(trimmedQuery, ignoreCase = true) ||
                    exercise.primaryMuscles.any { it.contains(trimmedQuery, ignoreCase = true) } ||
                    (exercise.equipment?.contains(trimmedQuery, ignoreCase = true) == true)

            matchesMuscle && matchesQuery
        }
    }
}
