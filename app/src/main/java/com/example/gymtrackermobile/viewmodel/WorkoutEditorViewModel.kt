package com.example.gymtrackermobile.viewmodel

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.data.local.AppDatabase
import com.example.gymtrackermobile.data.repository.AuthRepository
import com.example.gymtrackermobile.data.repository.WorkoutRepository
import com.example.gymtrackermobile.model.ExerciseEntity
import com.example.gymtrackermobile.model.NEW_WORKOUT_ID
import com.example.gymtrackermobile.model.WorkoutEntity
import com.example.gymtrackermobile.model.WorkoutLimits
import com.example.gymtrackermobile.model.WorkoutSetEntity
import com.example.gymtrackermobile.model.totalVolume
import com.example.gymtrackermobile.repository.ExerciseRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class DraftSet(
    val key: Long,
    val exerciseId: String,
    val exerciseName: String,
    val weightKg: Double,
    val reps: Int,
    val isValid: Boolean = true
)

data class EditorUiState(
    val name: String = "",
    val sets: List<DraftSet> = emptyList(),
    val totalVolume: Double = 0.0,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    @StringRes val errorRes: Int? = null,
    val savedWorkoutId: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = WorkoutRepository(database.workoutDao())
    private val exerciseDao = database.exerciseDao()
    private val exerciseRepository = ExerciseRepository(exerciseDao = exerciseDao)
    private val authRepository = AuthRepository()

    private val currentUserId: String
        get() = authRepository.currentUser()?.uid.orEmpty()

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val _pickerQuery = MutableStateFlow("")
    val pickerQuery: StateFlow<String> = _pickerQuery.asStateFlow()

    private val _pickerMuscle = MutableStateFlow<String?>(null)
    val pickerMuscle: StateFlow<String?> = _pickerMuscle.asStateFlow()

    val pickerResults: StateFlow<List<ExerciseEntity>> =
        combine(_pickerQuery, _pickerMuscle) { query, muscle -> query.trim() to muscle }
            .flatMapLatest { (query, muscle) -> exerciseDao.observeExercises(query, muscle) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var loadedWorkoutId: String? = null
    private var loadedInitialExerciseIds: List<String>? = null
    private var baseWorkout: WorkoutEntity? = null
    private var nextKey = 1L

    fun load(workoutId: String, initialExerciseIds: List<String> = emptyList()) {
        if (loadedWorkoutId == workoutId && loadedInitialExerciseIds == initialExerciseIds) return
        loadedWorkoutId = workoutId
        loadedInitialExerciseIds = initialExerciseIds

        viewModelScope.launch {
            if (exerciseDao.count() == 0) {
                exerciseRepository.ensureExercisesLoaded()
            }

            if (workoutId == NEW_WORKOUT_ID) {
                val currentSets = _state.value.sets
                if (currentSets.isEmpty() && initialExerciseIds.isNotEmpty()) {
                    val entities = exerciseDao.getByIds(initialExerciseIds)
                    val initialDrafts = entities.map { ex ->
                        DraftSet(
                            key = nextKey++,
                            exerciseId = ex.id,
                            exerciseName = ex.name,
                            weightKg = 0.0,
                            reps = 10
                        )
                    }
                    _state.update { it.copy(isLoading = false).withSets(initialDrafts) }
                } else {
                    _state.update { it.copy(isLoading = false) }
                }
                return@launch
            }

            val uid = currentUserId
            val data = repository.getWorkoutWithSets(workoutId, uid)
            if (data == null) {
                _state.update {
                    it.copy(isLoading = false, errorRes = R.string.editor_error_not_found)
                }
                return@launch
            }
            baseWorkout = data.workout
            val drafts = data.sets.sortedBy { it.createdAt }.map { set ->
                DraftSet(
                    key = nextKey++,
                    exerciseId = set.exerciseId,
                    exerciseName = set.exerciseName,
                    weightKg = set.weightKg,
                    reps = set.reps
                )
            }
            _state.update {
                it.copy(name = data.workout.name, isLoading = false).withSets(drafts)
            }
        }
    }

    fun onNameChange(name: String) {
        _state.update { it.copy(name = name.take(WorkoutLimits.MAX_NAME_LENGTH), errorRes = null) }
    }

    fun addExercise(exercise: ExerciseEntity) {
        val current = _state.value.sets
        if (current.any { it.exerciseId == exercise.id }) return
        if (current.size >= WorkoutLimits.MAX_SETS_PER_WORKOUT) {
            setError(R.string.editor_error_limit)
            return
        }
        updateSets(
            current + DraftSet(
                key = nextKey++,
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                weightKg = 0.0,
                reps = 10
            )
        )
    }

    fun addSet(exerciseId: String) {
        val current = _state.value.sets
        if (current.size >= WorkoutLimits.MAX_SETS_PER_WORKOUT) {
            setError(R.string.editor_error_limit)
            return
        }
        val last = current.lastOrNull { it.exerciseId == exerciseId } ?: return
        val updated = current.toMutableList()
        updated.add(current.indexOf(last) + 1, last.copy(key = nextKey++, isValid = true))
        updateSets(updated)
    }

    fun updateSet(key: Long, weightText: String, repsText: String) {
        val weight = weightText.replace(',', '.').toDoubleOrNull()
            ?.takeIf { it in 0.0..WorkoutLimits.MAX_WEIGHT_KG }
        val reps = repsText.toIntOrNull()
            ?.takeIf { it in 1..WorkoutLimits.MAX_REPS }
        updateSets(
            _state.value.sets.map { set ->
                when {
                    set.key != key -> set
                    weight != null && reps != null ->
                        set.copy(weightKg = weight, reps = reps, isValid = true)
                    else -> set.copy(isValid = false)
                }
            }
        )
    }

    fun removeSet(key: Long) {
        updateSets(_state.value.sets.filterNot { it.key == key })
    }

    fun removeExercise(exerciseId: String) {
        updateSets(_state.value.sets.filterNot { it.exerciseId == exerciseId })
    }

    fun setPickerQuery(query: String) {
        _pickerQuery.value = query.take(WorkoutLimits.MAX_NAME_LENGTH)
    }

    fun setPickerMuscle(muscle: String?) {
        _pickerMuscle.value = muscle
    }

    fun save() {
        val current = _state.value
        val name = current.name.trim()
        val uid = currentUserId
        when {
            uid.isBlank() -> setError(R.string.editor_error_session)
            name.isBlank() -> setError(R.string.editor_error_name)
            current.sets.isEmpty() -> setError(R.string.editor_error_no_sets)
            current.sets.any { !it.isValid } -> setError(R.string.editor_error_invalid_values)
            else -> persist(name, current.sets, uid)
        }
    }

    private fun persist(name: String, drafts: List<DraftSet>, uid: String) {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, errorRes = null) }
            val now = System.currentTimeMillis()
            val workout = baseWorkout?.copy(name = name, updatedAt = now)
                ?: WorkoutEntity(userId = uid, name = name, createdAt = now, updatedAt = now)
            val counters = mutableMapOf<String, Int>()
            val sets = drafts.mapIndexed { index, draft ->
                val number = (counters[draft.exerciseId] ?: 0) + 1
                counters[draft.exerciseId] = number
                WorkoutSetEntity(
                    workoutId = workout.id,
                    exerciseId = draft.exerciseId,
                    exerciseName = draft.exerciseName,
                    setNumber = number,
                    weightKg = draft.weightKg,
                    reps = draft.reps,
                    createdAt = now + index
                )
            }
            try {
                val result = repository.save(workout, sets, uid)
                result.onSuccess { id ->
                    _state.update { it.copy(isSaving = false, savedWorkoutId = id) }
                }.onFailure {
                    _state.update {
                        it.copy(isSaving = false, errorRes = R.string.editor_error_generic)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(isSaving = false, errorRes = R.string.editor_error_generic)
                }
            }
        }
    }

    private fun updateSets(sets: List<DraftSet>) {
        _state.update { it.withSets(sets) }
    }

    private fun setError(@StringRes errorRes: Int) {
        _state.update { it.copy(errorRes = errorRes) }
    }

    private fun EditorUiState.withSets(sets: List<DraftSet>): EditorUiState =
        copy(sets = sets, totalVolume = sets.volume(), errorRes = null)

    private fun List<DraftSet>.volume(): Double = map {
        WorkoutSetEntity(
            workoutId = "",
            exerciseId = it.exerciseId,
            exerciseName = it.exerciseName,
            setNumber = 0,
            weightKg = it.weightKg,
            reps = it.reps,
            createdAt = 0L
        )
    }.totalVolume()
}
