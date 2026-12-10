package com.example.gymtrackermobile.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.data.local.AppDatabase
import com.example.gymtrackermobile.data.repository.AuthRepository
import com.example.gymtrackermobile.data.repository.WorkoutRepository
import com.example.gymtrackermobile.model.WorkoutSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WorkoutsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WorkoutRepository(AppDatabase.getInstance(application).workoutDao())
    private val userId: String = AuthRepository().currentUser()?.uid.orEmpty()

    val workouts: StateFlow<List<WorkoutSummary>> = repository.observeSummaries(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun start(workoutId: String) {
        viewModelScope.launch { repository.start(workoutId) }
    }

    fun finish(workoutId: String) {
        viewModelScope.launch { repository.finish(workoutId) }
    }

    fun delete(workoutId: String) {
        viewModelScope.launch { repository.delete(workoutId, userId) }
    }

    fun duplicate(workoutId: String) {
        viewModelScope.launch {
            val suffix = getApplication<Application>().getString(R.string.workouts_copy_suffix)
            repository.duplicate(workoutId, userId, suffix)
        }
    }
}