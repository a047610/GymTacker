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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.model.UserStats
import com.example.gymtrackermobile.model.WorkoutSummary
import com.example.gymtrackermobile.ui.components.BackButton
import com.example.gymtrackermobile.ui.components.VolumeChart
import com.example.gymtrackermobile.viewmodel.ProfileViewModel
import java.text.DateFormat
import java.util.Date

/** Quantos treinos cabem no gráfico sem as barras ficarem demasiado finas. */
private const val CHART_WORKOUTS = 10

@Composable
fun ProfileScreen(
    userName: String,
    userEmail: String,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton()
            Text(
                text = stringResource(R.string.profile_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column {
                    if (userName.isNotBlank()) {
                        Text(text = userName, style = MaterialTheme.typography.titleLarge)
                    }
                    Text(text = userEmail, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!state.isLoading) {
                item { StatsRow(state.stats) }
                if (state.history.isNotEmpty()) {
                    item { ChartCard(state.history) }
                }
                item {
                    Text(
                        text = stringResource(R.string.profile_history_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (state.history.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.profile_history_empty),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                items(state.history, key = { it.id }) { workout -> HistoryCard(workout) }
            }
            item {
                TextButton(
                    onClick = onDeleteAccount,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.delete_account_action))
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatsRow(stats: UserStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            label = stringResource(R.string.profile_completed_workouts),
            value = stats.completedWorkouts.toString(),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = stringResource(R.string.profile_total_volume),
            value = stringResource(R.string.profile_volume_value, formatVolume(stats.totalVolume)),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ChartCard(history: List<WorkoutSummary>) {
    // O histórico vem do mais recente para o mais antigo; o gráfico lê-se ao contrário
    val workouts = remember(history) { history.take(CHART_WORKOUTS).reversed() }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    // Sem toque, ou se o treino escolhido foi apagado, mostra o mais recente
    val selectedIndex = workouts.indexOfFirst { it.id == selectedId }
        .takeIf { it >= 0 } ?: workouts.lastIndex
    val selected = workouts[selectedIndex]
    val maxVolume = formatVolume(workouts.maxOf { it.totalVolume })

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.profile_chart_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.profile_chart_hint),
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    R.string.profile_chart_selected,
                    selected.name,
                    selected.finishedDate(),
                    formatVolume(selected.totalVolume)
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Valor da linha de cima do gráfico
            Text(
                text = stringResource(R.string.profile_volume_value, maxVolume),
                style = MaterialTheme.typography.labelSmall
            )
            VolumeChart(
                values = workouts.map { it.totalVolume },
                selectedIndex = selectedIndex,
                onSelect = { selectedId = workouts[it].id },
                description = stringResource(
                    R.string.profile_chart_description,
                    workouts.size,
                    maxVolume
                )
            )
            if (workouts.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = workouts.first().finishedDate(),
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = workouts.last().finishedDate(),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(workout: WorkoutSummary) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = workout.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = workoutSummaryLine(workout),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(text = workout.finishedDate(), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun WorkoutSummary.finishedDate(): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(finishedAt ?: updatedAt))
