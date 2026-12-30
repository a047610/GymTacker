package com.example.gymtrackermobile.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymtrackermobile.data.local.AppDatabase
import com.example.gymtrackermobile.data.repository.AuthRepository
import com.example.gymtrackermobile.data.repository.WorkoutRepository
import com.example.gymtrackermobile.model.UserStats
import com.example.gymtrackermobile.model.WorkoutSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = true,
    val stats: UserStats = UserStats(completedWorkouts = 0, totalVolume = 0.0),
    /** Treinos concluídos, do mais recente para o mais antigo. */
    val history: List<WorkoutSummary> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = WorkoutRepository(AppDatabase.getInstance(application).workoutDao())
    private val authRepository = AuthRepository()

    init {
        // Num telemóvel novo, o perfil pode ser aberto antes do ecrã de treinos
        viewModelScope.launch {
            authRepository.currentUserFlow.collect { user ->
                val uid = user?.uid
                if (!uid.isNullOrBlank()) {
                    repository.startRemoteSync(uid, viewModelScope)
                }
            }
        }
    }

    val uiState: StateFlow<ProfileUiState> = authRepository.currentUserFlow
        .flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) {
                flowOf(ProfileUiState(isLoading = false))
            } else {
                combine(
                    repository.observeUserStats(uid),
                    repository.observeCompletedSummaries(uid)
                ) { stats, history ->
                    ProfileUiState(isLoading = false, stats = stats, history = history)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())
}
