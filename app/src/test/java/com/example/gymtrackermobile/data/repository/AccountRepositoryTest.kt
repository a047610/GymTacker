package com.example.gymtrackermobile.data.repository

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountRepositoryTest {

    private val calls = mutableListOf<String>()
    private val gate = SyncGate()
    private val proof = AccountProof.Password("segredo")

    /** Regista cada passo e se a sincronização estava parada nessa altura. */
    private fun step(name: String, fails: Boolean) {
        calls += if (gate.isPaused("u1")) "$name em pausa" else name
        if (fails) throw IOException(name)
    }

    private fun repository(
        userId: String? = "u1",
        reauthFails: Boolean = false,
        cloudFails: Boolean = false,
        accountFails: Boolean = false
    ) = AccountRepository(
        auth = object : AccountAuth {
            override val currentUserId = userId
            override suspend fun reauthenticate(proof: AccountProof) = step("confirmar", reauthFails)
            override suspend fun deleteCurrentUser() = step("conta", accountFails)
        },
        cloud = object : CloudUserData {
            override suspend fun deleteAllUserData(userId: String) = step("nuvem $userId", cloudFails)
        },
        local = object : LocalUserData {
            override suspend fun deleteAllUserData(userId: String) = step("telemovel $userId", false)
            override suspend fun markWorkoutsForResend(userId: String) = step("reenviar $userId", false)
        },
        syncGate = gate
    )

    @Test
    fun deletesCloudThenAccountThenPhone() = runBlocking {
        val result = repository().deleteAccount(proof)

        assertEquals(DeleteAccountResult.Deleted, result)
        assertEquals(
            listOf("confirmar", "nuvem u1 em pausa", "conta em pausa", "telemovel u1 em pausa"),
            calls
        )
    }

    @Test
    fun wrongPasswordDeletesNothing() = runBlocking {
        val result = repository(reauthFails = true).deleteAccount(proof)

        assertTrue(result is DeleteAccountResult.NotConfirmed)
        assertEquals(listOf("confirmar"), calls)
        assertFalse(gate.isPaused("u1"))
    }

    @Test
    fun cloudFailureKeepsAccountAndPhoneAndResumesSync() = runBlocking {
        val result = repository(cloudFails = true).deleteAccount(proof)

        assertTrue(result is DeleteAccountResult.CloudFailed)
        assertEquals(listOf("confirmar", "nuvem u1 em pausa", "reenviar u1 em pausa"), calls)
        assertFalse(gate.isPaused("u1"))
    }

    @Test
    fun accountFailureKeepsPhoneAndStaysPausedUntilGivingUp() = runBlocking {
        val repository = repository(accountFails = true)
        val result = repository.deleteAccount(proof)

        assertTrue(result is DeleteAccountResult.AccountFailed)
        assertEquals(
            listOf("confirmar", "nuvem u1 em pausa", "conta em pausa", "reenviar u1 em pausa"),
            calls
        )
        assertTrue(gate.isPaused("u1"))

        repository.giveUp()
        assertFalse(gate.isPaused("u1"))
    }

    @Test
    fun withoutSessionDoesNothing() = runBlocking {
        val result = repository(userId = null).deleteAccount(proof)

        assertEquals(DeleteAccountResult.NoSession, result)
        assertTrue(calls.isEmpty())
    }
}
