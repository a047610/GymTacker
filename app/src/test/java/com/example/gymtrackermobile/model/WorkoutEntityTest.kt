package com.example.gymtrackermobile.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WorkoutEntityTest {

    private fun workout(name: String) =
        WorkoutEntity(userId = "u1", name = name, createdAt = 0L)

    @Test
    fun eachWorkoutGetsItsOwnUuid() {
        val a = workout("A")
        val b = workout("B")
        assertNotEquals(a.id, b.id)
        assertEquals(36, a.id.length)
    }

    @Test
    fun statusFollowsTimestamps() {
        val draft = workout("A")
        assertEquals(WorkoutStatus.DRAFT, draft.status())
        assertEquals(WorkoutStatus.IN_PROGRESS, draft.copy(startedAt = 1L).status())
        assertEquals(
            WorkoutStatus.COMPLETED,
            draft.copy(startedAt = 1L, finishedAt = 2L).status()
        )
    }
}