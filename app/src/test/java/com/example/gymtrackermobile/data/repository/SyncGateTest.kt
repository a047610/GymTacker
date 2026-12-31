package com.example.gymtrackermobile.data.repository

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncGateTest {

    private val gate = SyncGate()

    @Test
    fun pauseWaitsForASendThatAlreadyStarted() {
        val sendStarted = CountDownLatch(1)
        val finishSend = CountDownLatch(1)
        val pauseCalled = CountDownLatch(1)
        val pauseReturned = CountDownLatch(1)
        var sent = false

        val sender = thread {
            gate.enqueue("u1") {
                sendStarted.countDown()
                finishSend.await(5, TimeUnit.SECONDS)
                sent = true
            }
        }
        assertTrue(sendStarted.await(5, TimeUnit.SECONDS))
        val deleter = thread {
            pauseCalled.countDown()
            gate.pause("u1")
            pauseReturned.countDown()
        }
        assertTrue(pauseCalled.await(5, TimeUnit.SECONDS))

        // Com o envio a meio, a pausa não pode devolver
        assertFalse(pauseReturned.await(200, TimeUnit.MILLISECONDS))
        finishSend.countDown()
        assertTrue(pauseReturned.await(5, TimeUnit.SECONDS))
        sender.join()
        deleter.join()
        assertTrue(sent)
    }

    @Test
    fun nothingIsSentWhilePaused() {
        var sent = 0
        gate.pause("u1")

        assertThrows(IllegalStateException::class.java) { gate.enqueue("u1") { sent++ } }
        assertEquals(0, sent)

        // Outra conta não é afetada, e depois da pausa volta tudo ao normal
        gate.enqueue("u2") { sent++ }
        gate.resume()
        gate.enqueue("u1") { sent++ }
        assertEquals(2, sent)
    }
}
