package com.example.gymtrackermobile.data.repository

import android.util.Log
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AccountAuth {

    val currentUserFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { authInstance ->
            trySend(authInstance.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    suspend fun login(email: String, password: String): Result<Unit> =
        try {
            auth.signInWithEmailAndPassword(email, password).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun register(name: String, email: String, password: String): Result<Unit> =
        try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            result.user?.let { saveDisplayName(it, name) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    /** Nesta altura a conta já existe: se o nome falhar, o registo conta na mesma como feito. */
    private suspend fun saveDisplayName(user: FirebaseUser, name: String) {
        try {
            val profile = UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build()
            user.updateProfile(profile).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("AuthRepository", "Conta criada, mas o nome não foi guardado", e)
        }
    }

    suspend fun loginWithGoogle(idToken: String): Result<Unit> =
        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            auth.signInWithCredential(credential).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun sendPasswordReset(email: String): Result<Unit> =
        try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    // ---------- Apagar conta ----------

    override val currentUserId: String?
        get() = auth.currentUser?.uid

    /** false se a conta só entrar com o Google. */
    fun hasPassword(): Boolean =
        auth.currentUser?.providerData.orEmpty().any { it.providerId == EmailAuthProvider.PROVIDER_ID }

    /** O Firebase recusa se a palavra-passe estiver errada ou se for outra conta Google. */
    override suspend fun reauthenticate(proof: AccountProof) {
        val user = checkNotNull(auth.currentUser) { "Sem sessão" }
        val credential = when (proof) {
            is AccountProof.Password -> EmailAuthProvider.getCredential(user.email.orEmpty(), proof.password)
            is AccountProof.Google -> GoogleAuthProvider.getCredential(proof.idToken, null)
        }
        user.reauthenticate(credential).await()
    }

    override suspend fun deleteCurrentUser() {
        checkNotNull(auth.currentUser) { "Sem sessão" }.delete().await()
    }

    fun logout() {
        auth.signOut()
    }
}
