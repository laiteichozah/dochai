package com.dochai.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Holds only what the whole window needs: the theme settings. Null until DataStore has answered (splash stays up). */
@HiltViewModel
class MainViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val settings: StateFlow<AppSettings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
