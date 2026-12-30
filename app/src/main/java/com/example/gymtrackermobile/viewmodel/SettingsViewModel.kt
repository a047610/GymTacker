package com.example.gymtrackermobile.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.gymtrackermobile.data.local.SettingsStore
import com.example.gymtrackermobile.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SettingsStore(application)

    // Lido logo no arranque, para a app não abrir com o tema errado
    private val _themeMode = MutableStateFlow(store.themeMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        store.themeMode = mode
        _themeMode.value = mode
    }
}
