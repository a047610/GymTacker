package com.example.gymtrackermobile.viewmodel

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymtrackermobile.R
import com.example.gymtrackermobile.data.local.AppDatabase
import com.example.gymtrackermobile.data.local.RoomUserData
import com.example.gymtrackermobile.data.remote.FirestoreRemoteDataSource
import com.example.gymtrackermobile.data.repository.AccountProof
import com.example.gymtrackermobile.data.repository.AccountRepository
import com.example.gymtrackermobile.data.repository.AuthRepository
import com.example.gymtrackermobile.data.repository.DeleteAccountResult
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DeleteAccountUiState(
    val isOpen: Boolean = false,
    /** false: a conta só tem Google, confirma-se no seletor de contas. */
    val usesPassword: Boolean = true,
    val isBusy: Boolean = false,
    @StringRes val errorRes: Int? = null,
    val isDeleted: Boolean = false
)

class DeleteAccountViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = AuthRepository()
    private val accountRepository = AccountRepository(
        auth = authRepository,
        cloud = FirestoreRemoteDataSource(),
        local = RoomUserData(AppDatabase.getInstance(application))
    )

    private val _uiState = MutableStateFlow(DeleteAccountUiState())
    val uiState: StateFlow<DeleteAccountUiState> = _uiState.asStateFlow()

    fun open() {
        _uiState.value = DeleteAccountUiState(
            isOpen = true,
            usesPassword = authRepository.hasPassword()
        )
    }

    /** Não faz nada a meio da operação: o diálogo só fecha quando ela acabar. */
    fun dismiss() {
        if (_uiState.value.isBusy) return
        accountRepository.giveUp()
        _uiState.value = DeleteAccountUiState()
    }

    fun confirmWithPassword(password: String) {
        if (password.isBlank()) {
            _uiState.update { it.copy(errorRes = R.string.error_password_required) }
            return
        }
        if (startBusy()) delete(AccountProof.Password(password))
    }

    /** Chamar antes de abrir o seletor do Google. Devolve false se já houver um pedido a correr. */
    fun startGoogleConfirmation(): Boolean = startBusy()

    /** Token null: o utilizador fechou o seletor de contas. */
    fun onGoogleToken(result: Result<String?>) {
        val token = result.getOrElse {
            stopBusy(R.string.error_google_login)
            return
        }
        if (token == null) stopBusy(null) else delete(AccountProof.Google(token))
    }

    private fun delete(proof: AccountProof) {
        viewModelScope.launch {
            try {
                val result = accountRepository.deleteAccount(proof)
                if (result is DeleteAccountResult.Deleted) {
                    _uiState.update { it.copy(isDeleted = true) }
                } else {
                    stopBusy(result.errorRes(proof))
                }
            } finally {
                // O ecrã desapareceu a meio: já não há quem tente outra vez
                if (!isActive) accountRepository.giveUp()
            }
        }
    }

    private fun startBusy(): Boolean {
        if (_uiState.value.isBusy) return false
        _uiState.update { it.copy(isBusy = true, errorRes = null) }
        return true
    }

    private fun stopBusy(@StringRes errorRes: Int?) {
        _uiState.update { it.copy(isBusy = false, errorRes = errorRes) }
    }

    override fun onCleared() {
        // Saiu do ecrã depois de uma falha, sem fechar o diálogo
        if (!_uiState.value.isBusy) accountRepository.giveUp()
    }
}

@StringRes
private fun DeleteAccountResult.errorRes(proof: AccountProof): Int? = when (this) {
    DeleteAccountResult.Deleted -> null
    DeleteAccountResult.NoSession -> R.string.editor_error_session
    is DeleteAccountResult.CloudFailed -> R.string.delete_account_error_cloud
    is DeleteAccountResult.AccountFailed -> R.string.delete_account_error_account
    is DeleteAccountResult.NotConfirmed -> when (cause) {
        is FirebaseNetworkException -> R.string.error_network
        is FirebaseTooManyRequestsException -> R.string.error_too_many_requests
        is FirebaseAuthInvalidCredentialsException -> when (proof) {
            is AccountProof.Password -> R.string.delete_account_error_password
            is AccountProof.Google -> R.string.delete_account_error_google
        }
        else -> R.string.delete_account_error_confirm
    }
}
