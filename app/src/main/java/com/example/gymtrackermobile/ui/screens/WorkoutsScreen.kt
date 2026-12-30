package com.example.gymtrackermobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.model.WorkoutStatus
import com.example.gymtrackermobile.model.WorkoutSummary
import com.example.gymtrackermobile.ui.components.BackButton
import com.example.gymtrackermobile.viewmodel.WorkoutsViewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WorkoutsScreen(
    onCreate: () -> Unit,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkoutsViewModel = viewModel()
) {
    val workouts by viewModel.workouts.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<WorkoutSummary?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton()
                Text(
                    text = stringResource(R.string.workouts_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(onClick = onCreate) {
                Text(stringResource(R.string.workouts_new))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (workouts.isEmpty()) {
            Text(
                text = stringResource(R.string.workouts_empty),
                style = MaterialTheme.typography.bodyLarge
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(workouts, key = { it.id }) { workout ->
                    WorkoutCard(
                        workout = workout,
                        onStart = { viewModel.start(workout.id) },
                        onFinish = { viewModel.finish(workout.id) },
                        onEdit = { onEdit(workout.id) },
                        onDuplicate = { viewModel.duplicate(workout.id) },
                        onDelete = { pendingDelete = workout }
                    )
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    pendingDelete?.let { workout ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.workouts_delete_title)) },
            text = { Text(stringResource(R.string.workouts_delete_message, workout.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(workout.id)
                        pendingDelete = null
                    }
                ) {
                    Text(stringResource(R.string.workouts_action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.workouts_cancel))
                }
            }
        )
    }
}

@Composable
private fun WorkoutCard(
    workout: WorkoutSummary,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val status = workout.status()
    val statusLabel = when (status) {
        WorkoutStatus.DRAFT -> R.string.workouts_status_draft
        WorkoutStatus.IN_PROGRESS -> R.string.workouts_status_in_progress
        WorkoutStatus.COMPLETED -> R.string.workouts_status_completed
    }
    val timestamp = workout.finishedAt ?: workout.startedAt ?: workout.createdAt
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(timestamp))

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = workout.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(statusLabel),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = workoutSummaryLine(workout),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(text = date, style = MaterialTheme.typography.bodySmall)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (status) {
                    WorkoutStatus.DRAFT -> {
                        Button(onClick = onStart) {
                            Text(stringResource(R.string.workouts_action_start))
                        }
                        OutlinedButton(onClick = onEdit) {
                            Text(stringResource(R.string.workouts_action_edit))
                        }
                    }
                    WorkoutStatus.IN_PROGRESS -> {
                        Button(onClick = onFinish) {
                            Text(stringResource(R.string.workouts_action_finish))
                        }
                        OutlinedButton(onClick = onEdit) {
                            Text(stringResource(R.string.workouts_action_edit))
                        }
                    }
                    WorkoutStatus.COMPLETED -> {
                        OutlinedButton(onClick = onDuplicate) {
                            Text(stringResource(R.string.workouts_action_duplicate))
                        }
                    }
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.workouts_action_delete))
                }
            }
        }
    }
}

private fun WorkoutSummary.status(): WorkoutStatus = when {
    finishedAt != null -> WorkoutStatus.COMPLETED
    startedAt != null -> WorkoutStatus.IN_PROGRESS
    else -> WorkoutStatus.DRAFT
}

/** Linha "1 exercício · 2 séries · 800 kg", usada nos Treinos e no Perfil. */
@Composable
internal fun workoutSummaryLine(workout: WorkoutSummary): String = stringResource(
    R.string.workouts_summary_line,
    pluralStringResource(R.plurals.workouts_exercise_count, workout.exerciseCount, workout.exerciseCount),
    pluralStringResource(R.plurals.workouts_set_count, workout.setCount, workout.setCount),
    formatVolume(workout.totalVolume)
)

internal fun formatVolume(volume: Double): String {
    val pattern = if (volume % 1.0 == 0.0) "%,.0f" else "%,.1f"
    return String.format(Locale.getDefault(), pattern, volume)
}