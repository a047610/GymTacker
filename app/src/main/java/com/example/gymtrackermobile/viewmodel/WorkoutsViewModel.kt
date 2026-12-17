package com.example.gymtrackermobile.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.data.local.AppDatabase
import com.example.gymtrackermobile.data.repository.AuthRepository
import com.example.gymtrackermobile.data.repository.WorkoutRepository
import com.example.gymtrackermobile.model.WorkoutSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = WorkoutRepository(AppDatabase.getInstance(application).workoutDao())
    private val authRepository = AuthRepository()

    init {
        viewModelScope.launch {
            authRepository.currentUserFlow.collect { user ->
                val uid = user?.uid
                if (!uid.isNullOrBlank()) {
                    repository.startRemoteSync(uid, viewModelScope)
                }
            }
        }
    }

    val workouts: StateFlow<List<WorkoutSummary>> = authRepository.currentUserFlow
        .flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(emptyList()) else repository.observeSummaries(uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val currentUserId: String
        get() = authRepository.currentUser()?.uid.orEmpty()

    fun start(workoutId: String) {
        val uid = currentUserId
        if (uid.isBlank()) return
        viewModelScope.launch { repository.start(workoutId, uid) }
    }

    fun finish(workoutId: String) {
        val uid = currentUserId
        if (uid.isBlank()) return
        viewModelScope.launch { repository.finish(workoutId, uid) }
    }

    fun delete(workoutId: String) {
        val uid = currentUserId
        if (uid.isBlank()) return
        viewModelScope.launch { repository.delete(workoutId, uid) }
    }

    fun duplicate(workoutId: String) {
        val uid = currentUserId
        if (uid.isBlank()) return
        viewModelScope.launch {
            val suffix = getApplication<Application>().getString(R.string.workouts_copy_suffix)
            repository.duplicate(workoutId, uid, suffix)
        }
    }
}
