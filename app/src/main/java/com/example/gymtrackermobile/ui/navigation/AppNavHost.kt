package com.example.gymtrackermobile.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.gymtrackermobile.ui.screens.AuthScreen
import com.example.gymtrackermobile.ui.screens.HomeScreen
import com.example.gymtrackermobile.viewmodel.AuthViewModel
import com.example.gymtrackermobile.ui.screens.CatalogScreen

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
            AuthScreen(
                state = authState,
                onLogin = authViewModel::login,
                onRegister = authViewModel::register,
                onClearError = authViewModel::clearError,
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
                    // Próxima etapa: passar os exercícios selecionados para a criação de treino
                    //navController.navigate(Routes.WORKOUT_CREATE)
                }
            )
        }
    }
}