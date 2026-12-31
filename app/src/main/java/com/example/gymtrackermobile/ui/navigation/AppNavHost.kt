package com.example.gymtrackermobile.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.gymtrackermobile.data.remote.GoogleAuthClient
import com.example.gymtrackermobile.model.NEW_WORKOUT_ID
import com.example.gymtrackermobile.model.ThemeMode
import com.example.gymtrackermobile.ui.components.DeleteAccountDialog
import com.example.gymtrackermobile.ui.screens.AuthScreen
import com.example.gymtrackermobile.ui.screens.CatalogScreen
import com.example.gymtrackermobile.ui.screens.HomeScreen
import com.example.gymtrackermobile.ui.screens.ProfileScreen
import com.example.gymtrackermobile.ui.screens.SettingsScreen
import com.example.gymtrackermobile.ui.screens.WorkoutEditorScreen
import com.example.gymtrackermobile.ui.screens.WorkoutsScreen
import com.example.gymtrackermobile.viewmodel.AuthViewModel
import com.example.gymtrackermobile.viewmodel.DeleteAccountViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Recado do editor para o catálogo, pelo savedStateHandle do ecrã anterior. */
private const val WORKOUT_SAVED_KEY = "workout_saved"

@Composable
fun AppNavHost(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    authViewModel: AuthViewModel = viewModel()
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val startDestination = remember {
        if (authViewModel.uiState.value.isLoggedIn) Routes.HOME else Routes.LOGIN
    }

    val context = LocalContext.current
    // Scope do NavHost: continua vivo quando se muda de ecrã (o logout precisa disso)
    val scope = rememberCoroutineScope()
    val googleAuthClient = remember(context) { GoogleAuthClient(context) }

    // Se o ecrã for destruído com o seletor aberto, conta como cancelado
    fun askGoogleToken(onResult: (Result<String?>) -> Unit) {
        scope.launch {
            val result = try {
                googleAuthClient.requestIdToken(context)
            } catch (e: CancellationException) {
                onResult(Result.success(null))
                throw e
            }
            onResult(result)
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Routes.LOGIN) {
            AuthScreen(
                state = authState,
                onLogin = authViewModel::login,
                onRegister = authViewModel::register,
                onResetPassword = authViewModel::sendPasswordReset,
                onClearError = authViewModel::clearError,
                onGoogleLogin = {
                    scope.launch {
                        googleAuthClient.requestIdToken(context)
                            .onSuccess { token ->
                                // token null: o utilizador fechou o seletor de contas
                                if (token != null) authViewModel.loginWithGoogle(token)
                            }
                            .onFailure { authViewModel.onGoogleLoginFailed() }
                    }
                },
                onAuthSuccess = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                userName = authState.userName,
                userEmail = authState.userEmail,
                onOpenCatalog = {
                    navController.navigate(Routes.CATALOG)
                },
                onOpenWorkouts = {
                    navController.navigate(Routes.WORKOUTS)
                },
                onOpenProfile = {
                    navController.navigate(Routes.PROFILE)
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                },
                onLogout = {
                    authViewModel.logout()
                    scope.launch { googleAuthClient.clearCredentialState() }
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.CATALOG) { entry ->
            val workoutSaved by remember(entry) {
                entry.savedStateHandle.getStateFlow(WORKOUT_SAVED_KEY, false)
            }.collectAsStateWithLifecycle()

            CatalogScreen(
                workoutSaved = workoutSaved,
                onWorkoutSavedHandled = { entry.savedStateHandle[WORKOUT_SAVED_KEY] = false },
                onContinueToWorkout = { selectedExercises ->
                    val ids = selectedExercises.map { it.id }
                    navController.navigate(Routes.workoutEditor(NEW_WORKOUT_ID, ids))
                }
            )
        }
        composable(Routes.PROFILE) {
            val deleteViewModel: DeleteAccountViewModel = viewModel()
            val deleteState by deleteViewModel.uiState.collectAsStateWithLifecycle()

            ProfileScreen(
                userName = authState.userName,
                userEmail = authState.userEmail,
                onDeleteAccount = deleteViewModel::open
            )
            if (deleteState.isOpen) {
                DeleteAccountDialog(
                    state = deleteState,
                    onConfirmPassword = deleteViewModel::confirmWithPassword,
                    onConfirmGoogle = {
                        if (deleteViewModel.startGoogleConfirmation()) {
                            askGoogleToken(deleteViewModel::onGoogleToken)
                        }
                    },
                    onDismiss = deleteViewModel::dismiss
                )
            }
            LaunchedEffect(deleteState.isDeleted) {
                if (deleteState.isDeleted) {
                    authViewModel.logout()
                    scope.launch { googleAuthClient.clearCredentialState() }
                    // Limpa a pilha toda: voltar atrás sai da app
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                }
            }
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange
            )
        }
        composable(Routes.WORKOUTS) {
            WorkoutsScreen(
                onCreate = { navController.navigate(Routes.workoutEditor(NEW_WORKOUT_ID)) },
                onEdit = { id -> navController.navigate(Routes.workoutEditor(id)) }
            )
        }
        composable(
            route = Routes.WORKOUT_EDITOR,
            arguments = listOf(
                navArgument("workoutId") { type = NavType.StringType; defaultValue = NEW_WORKOUT_ID },
                navArgument("exerciseIds") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            val workoutId = entry.arguments?.getString("workoutId") ?: NEW_WORKOUT_ID
            val exerciseIdsParam = entry.arguments?.getString("exerciseIds")
            val initialExerciseIds = remember(exerciseIdsParam) {
                exerciseIdsParam?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
            }
            WorkoutEditorScreen(
                workoutId = workoutId,
                initialExerciseIds = initialExerciseIds,
                onSaved = {
                    // Avisa o ecrã anterior de que o treino ficou guardado
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(WORKOUT_SAVED_KEY, true)
                    navController.popBackStack()
                },
                onClose = { navController.popBackStack() }
            )
        }
    }
}
