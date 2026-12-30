package com.example.gymtrackermobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.model.ExerciseEntity
import com.example.gymtrackermobile.model.equipmentLabel
import com.example.gymtrackermobile.model.muscleLabel
import com.example.gymtrackermobile.ui.components.BackButton
import com.example.gymtrackermobile.viewmodel.ExerciseCatalogViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    workoutSaved: Boolean = false,
    onWorkoutSavedHandled: () -> Unit = {},
    onContinueToWorkout: (List<ExerciseEntity>) -> Unit = {},
    viewModel: ExerciseCatalogViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val selectedCount = state.selectedExerciseIds.size

    // A seleção já ficou num treino: o catálogo volta a ficar limpo
    LaunchedEffect(workoutSaved) {
        if (workoutSaved) {
            viewModel.clearSelection()
            onWorkoutSavedHandled()
        }
    }

    Scaffold(
        floatingActionButton = {
            if (selectedCount > 0) {
                ExtendedFloatingActionButton(
                    onClick = { onContinueToWorkout(viewModel.getSelectedExercises()) },
                    icon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                    text = { Text("Criar treino ($selectedCount)") }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton()
                Text(
                    text = "Catálogo de Exercícios",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            PrimaryTabRow(selectedTabIndex = if (state.onlyFavorites) 1 else 0) {
                Tab(
                    selected = !state.onlyFavorites,
                    onClick = { viewModel.onOnlyFavoritesChanged(false) },
                    text = { Text("Todos") }
                )
                Tab(
                    selected = state.onlyFavorites,
                    onClick = { viewModel.onOnlyFavoritesChanged(true) },
                    text = { Text("Favoritos") }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchQueryChanged,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Pesquisar por nome, músculo ou equipamento") }
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(state.muscles, key = { it }) { muscle ->
                    FilterChip(
                        selected = state.selectedMuscle.equals(muscle, ignoreCase = true),
                        onClick = { viewModel.onMuscleSelected(muscle) },
                        label = { Text(muscleLabel(muscle)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.errorMessage != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = state.errorMessage ?: "Erro ao carregar catálogo.",
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = viewModel::loadExercises) {
                            Text("Tentar novamente")
                        }
                    }
                }

                state.filteredExercises.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (state.onlyFavorites && state.likedExerciseIds.isEmpty()) {
                                "Ainda não tens favoritos. Toca no coração de um exercício."
                            } else {
                                "Não foram encontrados exercícios."
                            }
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.filteredExercises, key = { it.id }) { exercise ->
                            val isLiked = exercise.id in state.likedExerciseIds
                            val isSelected = exercise.id in state.selectedExerciseIds

                            ExerciseCard(
                                exercise = exercise,
                                isLiked = isLiked,
                                isSelected = isSelected,
                                onToggleLike = { viewModel.toggleLike(exercise.id) },
                                onToggleSelect = { viewModel.toggleSelection(exercise.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseCard(
    exercise: ExerciseEntity,
    isLiked: Boolean,
    isSelected: Boolean,
    onToggleLike: () -> Unit,
    onToggleSelect: () -> Unit
) {
    val primaryMuscleText = exercise.primaryMuscles.joinToString(", ") { muscleLabel(it) }.ifBlank { "Geral" }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Músculo: $primaryMuscleText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Equipamento: ${equipmentLabel(exercise.equipment)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(
                            if (isLiked) R.string.favorite_remove else R.string.favorite_add
                        ),
                        tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onToggleSelect) {
                    Icon(
                        imageVector = if (isSelected) Icons.Filled.Check else Icons.Default.Add,
                        contentDescription = "Selecionar exercício"
                    )
                }
            }
        }
    }
}