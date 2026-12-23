package com.example.gymtrackermobile.data.remote

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.gymtrackermobile.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** Pede ao Credential Manager a conta Google e devolve o ID token para o Firebase. */
class GoogleAuthClient(context: Context) {

    private val credentialManager = CredentialManager.create(context.applicationContext)

    /**
     * [activityContext] tem de ser o contexto da Activity, porque abre o seletor de contas.
     * Devolve null se o utilizador cancelar.
     */
    suspend fun requestIdToken(activityContext: Context): Result<String?> {
        val option = GetSignInWithGoogleOption.Builder(
            activityContext.getString(R.string.default_web_client_id)
        ).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val credential = credentialManager.getCredential(activityContext, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                Result.failure(IllegalStateException("Credencial inesperada: ${credential.type}"))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.success(null)
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Login Google falhou: ${e.type}")
            Result.failure(e)
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "ID token do Google inválido")
            Result.failure(e)
        }
    }

    /** Esquece a conta Google escolhida. Chamar no logout. */
    suspend fun clearCredentialState() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            // A sessão do Firebase já terminou; aqui basta registar.
            Log.w(TAG, "Não foi possível limpar a conta Google: ${e.type}")
        }
    }

    private companion object {
        const val TAG = "GoogleAuthClient"
    }
}
