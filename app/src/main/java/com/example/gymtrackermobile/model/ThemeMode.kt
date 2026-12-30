package com.example.gymtrackermobile.model

/** Tema escolhido nas definições. SYSTEM segue o tema do telemóvel. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        /** Valor guardado em falta ou desconhecido: segue o telemóvel. */
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}
