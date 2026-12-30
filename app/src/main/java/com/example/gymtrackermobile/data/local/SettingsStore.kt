package com.example.gymtrackermobile.data.local

import android.content.Context
import com.example.gymtrackermobile.model.ThemeMode

/**
 * Definições deste telemóvel. Ficam em SharedPreferences e não no Room porque
 * não pertencem a um utilizador nem são sincronizadas.
 */
class SettingsStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = ThemeMode.fromName(preferences.getString(KEY_THEME_MODE, null))
        set(value) = preferences.edit().putString(KEY_THEME_MODE, value.name).apply()

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
    }
}
