package com.example.gymtrackermobile.ui.screens


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.model.ExerciseEntity
import com.example.gymtrackermobile.model.NEW_WORKOUT_ID
import com.example.gymtrackermobile.model.WorkoutLimits
import com.example.gymtrackermobile.ui.components.BackButton
import com.example.gymtrackermobile.viewmodel.DraftSet
import com.example.gymtrackermobile.viewmodel.WorkoutEditorViewModel

private val pickerMuscles = listOf(
    "chest" to "Peito",
    "lats" to "Dorsais",
    "middle back" to "Costas (meio)",
    "lower back" to "Lombar",
    "traps" to "Trapézio",
    "shoulders" to "Ombros",
    "biceps" to "Bíceps",
    "triceps" to "Tríceps",
    "forearms" to "Antebraços",
    "abdominals" to "Abdominais",
    "quadriceps" to "Quadríceps",
    "hamstrings" to "Isquiotibiais",
    "glutes" to "Glúteos",
    "calves" to "Gémeos",
    "abductors" to "Abdutores",
    "adductors" to "Adutores",
    "neck" to "Pescoço"
)

@Composable
fun WorkoutEditorScreen(
    workoutId: String,
    initialExerciseIds: List<String> = emptyList(),
    onSaved: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkoutEditorViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showPicker by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(workoutId, initialExerciseIds) {
        viewModel.load(workoutId, initialExerciseIds)
    }
    LaunchedEffect(state.savedWorkoutId) {
        if (state.savedWorkoutId != null) onSaved()
    }

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val groups = remember(state.sets) { state.sets.groupBy { it.exerciseId }.toList() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton()
            Text(
                text = stringResource(
                    if (workoutId == NEW_WORKOUT_ID) R.string.editor_title_new else R.string.editor_title_edit
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::onNameChange,
            label = { Text(stringResource(R.string.editor_name_label)) },
            supportingText = { Text("${state.name.length}/${WorkoutLimits.MAX_NAME_LENGTH}") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Text(
                text = stringResource(
                    R.string.editor_total_volume,
                    formatVolume(state.totalVolume)
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (groups.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.editor_no_sets_hint),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            items(groups, key = { it.first }) { (exerciseId, sets) ->
                ExerciseCard(
                    name = sets.first().exerciseName,
                    sets = sets,
                    onUpdateSet = viewModel::updateSet,
                    onRemoveSet = viewModel::removeSet,
                    onAddSet = { viewModel.addSet(exerciseId) },
                    onRemoveExercise = { viewModel.removeExercise(exerciseId) }
                )
            }
        }

        state.errorRes?.let { errorRes ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(errorRes),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = { showPicker = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.editor_add_exercise))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.editor_cancel))
            }
            Button(
                onClick = viewModel::save,
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.editor_save))
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showPicker) {
        ExercisePickerDialog(
            viewModel = viewModel,
            onDismiss = { showPicker = false },
            onPick = { exercise ->
                viewModel.addExercise(exercise)
                showPicker = false
            }
        )
    }
}

@Composable
private fun ExerciseCard(
    name: String,
    sets: List<DraftSet>,
    onUpdateSet: (Long, String, String) -> Unit,
    onRemoveSet: (Long) -> Unit,
    onAddSet: () -> Unit,
    onRemoveExercise: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRemoveExercise) {
                    Text(stringResource(R.string.editor_remove_exercise))
                }
            }
            sets.forEachIndexed { index, set ->
                SetRow(
                    number = index + 1,
                    set = set,
                    onUpdate = onUpdateSet,
                    onRemove = { onRemoveSet(set.key) }
                )
            }
            TextButton(onClick = onAddSet) {
                Text(stringResource(R.string.editor_add_set))
            }
        }
    }
}

@Composable
private fun SetRow(
    number: Int,
    set: DraftSet,
    onUpdate: (Long, String, String) -> Unit,
    onRemove: () -> Unit
) {
    var weightText by remember(set.key) { mutableStateOf(formatWeight(set.weightKg)) }
    var repsText by remember(set.key) { mutableStateOf(set.reps.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.editor_set_label, number),
                style = MaterialTheme.typography.labelLarge
            )
            TextButton(onClick = onRemove) {
                Text(stringResource(R.string.editor_remove_set))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = weightText,
                onValueChange = {
                    weightText = it
                    onUpdate(set.key, it, repsText)
                },
                label = { Text(stringResource(R.string.editor_weight)) },
                isError = !set.isValid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = repsText,
                onValueChange = {
                    repsText = it
                    onUpdate(set.key, weightText, it)
                },
                label = { Text(stringResource(R.string.editor_reps)) },
                isError = !set.isValid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ExercisePickerDialog(
    viewModel: WorkoutEditorViewModel,
    onDismiss: () -> Unit,
    onPick: (ExerciseEntity) -> Unit
) {
    val query by viewModel.pickerQuery.collectAsStateWithLifecycle()
    val muscle by viewModel.pickerMuscle.collectAsStateWithLifecycle()
    val results by viewModel.pickerResults.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.picker_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::setPickerQuery,
                    label = { Text(stringResource(R.string.picker_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = muscle == null,
                            onClick = { viewModel.setPickerMuscle(null) },
                            label = { Text(stringResource(R.string.picker_all)) }
                        )
                    }
                    items(pickerMuscles, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = muscle == key,
                            onClick = { viewModel.setPickerMuscle(key) },
                            label = { Text(label) }
                        )
                    }
                }
                if (results.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_empty),
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(results, key = { it.id }) { exercise ->
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(exercise) }
                                    .padding(vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.picker_close))
            }
        }
    )
}

private fun formatWeight(weight: Double): String =
    if (weight % 1.0 == 0.0) weight.toInt().toString() else weight.toString()