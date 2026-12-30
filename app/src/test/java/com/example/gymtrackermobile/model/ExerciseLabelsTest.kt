package com.example.gymtrackermobile.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseLabelsTest {

    private fun exercise(equipment: String? = "dumbbell") = ExerciseEntity(
        id = "e1",
        name = "Hammer Curls",
        level = null,
        equipment = equipment,
        category = null,
        primaryMuscles = listOf("biceps"),
        secondaryMuscles = emptyList(),
        instructions = emptyList(),
        images = emptyList()
    )

    @Test
    fun translatesMuscleAndEquipment() {
        assertEquals("Peito", muscleLabel("chest"))
        assertEquals("Lombar", muscleLabel("Lower Back"))
        assertEquals("Peso do corpo", equipmentLabel("body only"))
    }

    @Test
    fun missingEquipmentHasItsOwnLabel() {
        assertEquals("Sem equipamento", equipmentLabel(null))
        assertEquals("Sem equipamento", equipmentLabel(" "))
    }

    @Test
    fun unknownValueStaysInEnglish() {
        assertEquals("Sandbag", equipmentLabel("sandbag"))
    }

    @Test
    fun searchWorksInPortugueseAndEnglish() {
        val curl = exercise()
        assertTrue(curl.matchesSearch("hammer"))
        assertTrue(curl.matchesSearch("halteres"))
        assertTrue(curl.matchesSearch("dumbbell"))
        assertTrue(curl.matchesSearch(""))
        assertFalse(curl.matchesSearch("peito"))
    }

    @Test
    fun searchIgnoresAccents() {
        assertTrue(exercise().matchesSearch("bíceps"))
        assertTrue(exercise(equipment = "machine").matchesSearch("maquina"))
    }
}
