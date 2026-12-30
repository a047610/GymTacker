package com.example.gymtrackermobile.model

import java.text.Normalizer

/*
 * A API só fala inglês. O Room guarda os valores originais, que servem de chave
 * nos filtros, e a tradução só acontece ao mostrar e ao pesquisar.
 */

/** Músculos da API, pela ordem em que aparecem no seletor de exercícios. */
val muscleLabels: Map<String, String> = linkedMapOf(
    "chest" to "Peito",
    "lats" to "Dorsais",
    "middle back" to "Costas (meio)",
    "lower back" to "Lombar",
    "traps" to "Trapézio",
    "shoulders" to "Ombros",
    "biceps" to "Bíceps",
    "triceps" to "Tríceps",
    "forearms" to "Antebraços",
    "abdominals" to "Abdominais",
    "quadriceps" to "Quadríceps",
    "hamstrings" to "Isquiotibiais",
    "glutes" to "Glúteos",
    "calves" to "Gémeos",
    "abductors" to "Abdutores",
    "adductors" to "Adutores",
    "neck" to "Pescoço"
)

private val equipmentLabels: Map<String, String> = mapOf(
    "barbell" to "Barra",
    "dumbbell" to "Halteres",
    "cable" to "Cabo",
    "machine" to "Máquina",
    "kettlebells" to "Kettlebell",
    "bands" to "Elásticos",
    "medicine ball" to "Bola medicinal",
    "exercise ball" to "Bola de exercício",
    "foam roll" to "Rolo de espuma",
    "e-z curl bar" to "Barra EZ",
    "body only" to "Peso do corpo",
    "other" to "Outro"
)

/** Um valor novo na API, ainda sem tradução, aparece em inglês em vez de desaparecer. */
fun muscleLabel(muscle: String): String = labelFor(muscle, muscleLabels)

fun equipmentLabel(equipment: String?): String =
    if (equipment.isNullOrBlank()) "Sem equipamento" else labelFor(equipment, equipmentLabels)

private fun labelFor(value: String, labels: Map<String, String>): String =
    labels[value.trim().lowercase()] ?: value.trim().replaceFirstChar { it.uppercase() }

/** Pesquisa por nome, músculo ou equipamento, em português ou inglês, com ou sem acentos. */
fun ExerciseEntity.matchesSearch(query: String): Boolean {
    val wanted = query.trim().withoutAccents()
    if (wanted.isEmpty()) return true

    val searchable = buildList {
        add(name)
        primaryMuscles.forEach { muscle ->
            add(muscle)
            add(muscleLabel(muscle))
        }
        equipment?.let { add(it) }
        add(equipmentLabel(equipment))
    }
    return searchable.any { it.withoutAccents().contains(wanted, ignoreCase = true) }
}

private val accentMarks = Regex("\\p{Mn}+")

private fun String.withoutAccents(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(accentMarks, "")
