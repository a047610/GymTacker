package com.example.gymtrackermobile.ui.navigation

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.model.NEW_WORKOUT_ID
import com.example.gymtrackermobile.ui.screens.AuthScreen
import com.example.gymtrackermobile.ui.screens.CatalogScreen
import com.example.gymtrackermobile.ui.screens.HomeScreen
import com.example.gymtrackermobile.ui.screens.WorkoutEditorScreen
import com.example.gymtrackermobile.ui.screens.WorkoutsScreen
import com.example.gymtrackermobile.viewmodel.AuthViewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    authViewModel: AuthViewModel = viewModel()
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val startDestination = remember {
        if (authViewModel.uiState.value.isLoggedIn) Routes.HOME else Routes.LOGIN
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Routes.LOGIN) {
            val context = LocalContext.current
            val googleSignInLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK) {
                    val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    runCatching {
                        val account = task.getResult(Exception::class.java)
                        account?.idToken?.let { token ->
                            authViewModel.loginWithGoogle(token)
                        }
                    }
                }
            }

            AuthScreen(
                state = authState,
                onLogin = authViewModel::login,
                onRegister = authViewModel::register,
                onResetPassword = authViewModel::sendPasswordReset,
                onClearError = authViewModel::clearError,
                onGoogleLogin = {
                    val webClientId = runCatching {
                        context.getString(R.string.default_web_client_id)
                    }.getOrNull()

                    if (!webClientId.isNullOrBlank()) {
                        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                            .requestIdToken(webClientId)
                            .requestEmail()
                            .build()
                        val client = GoogleSignIn.getClient(context, gso)
                        googleSignInLauncher.launch(client.signInIntent)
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
                onLogout = {
                    authViewModel.logout()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.CATALOG) {
            CatalogScreen(
                onContinueToWorkout = { selectedExercises ->
                    val ids = selectedExercises.map { it.id }
                    navController.navigate(Routes.workoutEditor(NEW_WORKOUT_ID, ids))
                }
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
                onClose = { navController.popBackStack() }
            )
        }
    }
}
