package com.example.gymtrackermobile.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Pausa a sincronização de uma conta enquanto ela está a ser apagada. */
class SyncGate {

    private val pausedUserId = MutableStateFlow<String?>(null)

    /** Quando devolve, já não há nenhum envio desta conta a meio de entrar na fila do Firestore. */
    @Synchronized
    fun pause(userId: String) {
        pausedUserId.value = userId
    }

    fun resume() {
        pausedUserId.value = null
    }

    fun isPaused(userId: String): Boolean = pausedUserId.value == userId

    /**
     * Põe um envio na fila, ou falha se a conta estiver em pausa. O bloqueio é o mesmo de
     * [pause]: ou o envio entra na fila antes da pausa, e quem apaga espera por ele, ou não entra.
     */
    @Synchronized
    fun <T> enqueue(userId: String, send: () -> T): T {
        check(!isPaused(userId)) { "Sincronização em pausa" }
        return send()
    }

    /** Em pausa, deixa de ouvir [source]; quando a pausa acaba, volta a ouvir. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> whileActive(userId: String, source: Flow<T>): Flow<T> =
        pausedUserId
            .map { it == userId }
            .distinctUntilChanged()
            .flatMapLatest { paused -> if (paused) emptyFlow() else source }

    companion object {
        /** Partilhado por toda a app: a pausa tem de valer para todos os ecrãs. */
        val shared = SyncGate()
    }
}
