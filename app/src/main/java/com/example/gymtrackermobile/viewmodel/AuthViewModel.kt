package com.example.gymtrackermobile.viewmodel

import android.util.Patterns
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.data.repository.AuthRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    @StringRes val errorRes: Int? = null,
    @StringRes val infoRes: Int? = null,
    val isLoggedIn: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val userId: String = ""
)

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        syncUser()
    }

    fun login(email: String, password: String) {
        val cleanEmail = email.trim()
        when {
            !isValidEmail(cleanEmail) -> setError(R.string.error_email_invalid)
            password.isBlank() -> setError(R.string.error_password_required)
            else -> launchAuth { repository.login(cleanEmail, password) }
        }
    }

    fun register(name: String, email: String, password: String) {
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        when {
            cleanName.isBlank() -> setError(R.string.error_name_required)
            !isValidEmail(cleanEmail) -> setError(R.string.error_email_invalid)
            password.length < 6 -> setError(R.string.error_password_short)
            else -> launchAuth { repository.register(cleanName, cleanEmail, password) }
        }
    }

    fun loginWithGoogle(idToken: String) {
        launchAuth { repository.loginWithGoogle(idToken) }
    }

    fun onGoogleLoginFailed() {
        setError(R.string.error_google_login)
    }

    fun sendPasswordReset(email: String) {
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            setError(R.string.error_email_invalid)
            return
        }
        if (!startLoading()) return
        viewModelScope.launch {
            repository.sendPasswordReset(cleanEmail)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, infoRes = R.string.auth_reset_sent) }
                }
                .onFailure { error ->
                    if (error is FirebaseAuthInvalidUserException) {
                        _uiState.update {
                            it.copy(isLoading = false, infoRes = R.string.auth_reset_sent)
                        }
                    } else {
                        _uiState.update {
                            it.copy(isLoading = false, errorRes = error.toErrorRes())
                        }
                    }
                }
        }
    }

    fun logout() {
        repository.logout()
        syncUser()
    }

    fun clearError() {
        _uiState.update { it.copy(errorRes = null, infoRes = null) }
    }

    private fun launchAuth(call: suspend () -> Result<Unit>) {
        if (!startLoading()) return
        viewModelScope.launch {
            call()
                .onSuccess { syncUser() }
                .onFailure { error ->
                    _uiState.update { it.copy(isLoading = false, errorRes = error.toErrorRes()) }
                }
        }
    }

    /** Limpa as mensagens e liga o loading. Devolve false se já houver um pedido a correr. */
    private fun startLoading(): Boolean {
        if (_uiState.value.isLoading) return false
        _uiState.update { it.copy(isLoading = true, errorRes = null, infoRes = null) }
        return true
    }

    private fun syncUser() {
        val user = repository.currentUser()
        _uiState.value = AuthUiState(
            isLoggedIn = user != null,
            userName = user?.displayName.orEmpty(),
            userEmail = user?.email.orEmpty(),
            userId = user?.uid.orEmpty()
        )
    }

    private fun setError(@StringRes errorRes: Int) {
        _uiState.update { it.copy(errorRes = errorRes, infoRes = null) }
    }

    private fun isValidEmail(email: String): Boolean =
        Patterns.EMAIL_ADDRESS.matcher(email).matches()

    private fun Throwable.toErrorRes(): Int = when (this) {
        is FirebaseAuthWeakPasswordException -> R.string.error_password_short
        is FirebaseAuthUserCollisionException -> R.string.error_email_in_use
        is FirebaseAuthInvalidUserException,
        is FirebaseAuthInvalidCredentialsException -> R.string.error_invalid_credentials
        is FirebaseNetworkException -> R.string.error_network
        is FirebaseTooManyRequestsException -> R.string.error_too_many_requests
        else -> R.string.error_generic
    }
}
