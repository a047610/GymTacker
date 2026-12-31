package com.example.gymtrackermobile.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Como o utilizador prova que é o dono da conta. */
sealed interface AccountProof {
    /** Não é data class, para a palavra-passe nunca aparecer num toString(). */
    class Password(val password: String) : AccountProof
    class Google(val idToken: String) : AccountProof
}

/** A conta com sessão iniciada (Firebase Auth). */
interface AccountAuth {
    val currentUserId: String?
    suspend fun reauthenticate(proof: AccountProof)
    suspend fun deleteCurrentUser()
}

/** Os dados da conta na nuvem (Firestore). */
interface CloudUserData {
    suspend fun deleteAllUserData(userId: String)
}

/** Os dados da conta neste telemóvel (Room). */
interface LocalUserData {
    suspend fun deleteAllUserData(userId: String)
    suspend fun markWorkoutsForResend(userId: String)
}

sealed interface DeleteAccountResult {
    data object Deleted : DeleteAccountResult
    data object NoSession : DeleteAccountResult

    /** Não provou que é o dono: nada foi apagado. */
    class NotConfirmed(val cause: Exception) : DeleteAccountResult

    /** A nuvem falhou: a conta e os dados do telemóvel ficam. */
    class CloudFailed(val cause: Exception) : DeleteAccountResult

    /** A nuvem já foi apagada, mas a conta não. */
    class AccountFailed(val cause: Exception) : DeleteAccountResult
}

/**
 * Apaga a conta por esta ordem: nuvem, conta, telemóvel.
 * A conta só sai depois da nuvem, porque sem sessão o Firestore já não deixa apagar nada.
 */
class AccountRepository(
    private val auth: AccountAuth,
    private val cloud: CloudUserData,
    private val local: LocalUserData,
    private val syncGate: SyncGate = SyncGate.shared
) {

    suspend fun deleteAccount(proof: AccountProof): DeleteAccountResult {
        val userId = auth.currentUserId ?: return DeleteAccountResult.NoSession
        try {
            auth.reauthenticate(proof)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return DeleteAccountResult.NotConfirmed(e)
        }
        // A partir daqui vai até ao fim, mesmo que o ecrã feche
        return withContext(NonCancellable) { deleteEverything(userId) }
    }

    /** O utilizador desistiu depois de uma falha: a sincronização volta a funcionar. */
    fun giveUp() = syncGate.resume()

    private suspend fun deleteEverything(userId: String): DeleteAccountResult {
        syncGate.pause(userId)

        failureOf { cloud.deleteAllUserData(userId) }?.let { error ->
            // Pode ter apagado uma parte: o telemóvel volta a enviar o que tem
            failureOf { local.markWorkoutsForResend(userId) }
            syncGate.resume()
            return DeleteAccountResult.CloudFailed(error)
        }

        failureOf { auth.deleteCurrentUser() }?.let { error ->
            // Continua em pausa até tentar outra vez ou desistir
            failureOf { local.markWorkoutsForResend(userId) }
            return DeleteAccountResult.AccountFailed(error)
        }

        // A conta já não existe. Se isto falhar, ficam só linhas locais de um uid que não volta.
        failureOf { local.deleteAllUserData(userId) }
        return DeleteAccountResult.Deleted
    }

    /** Devolve o erro, ou null se correu bem. Um tempo esgotado também conta como erro. */
    private suspend fun failureOf(step: suspend () -> Unit): Exception? =
        try {
            step()
            null
        } catch (e: Exception) {
            e
        }
}
