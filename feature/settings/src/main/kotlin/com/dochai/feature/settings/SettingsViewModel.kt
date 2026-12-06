package com.dochai.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dochai.domain.device.AppInfo
import com.dochai.domain.device.AppInfoProvider
import com.dochai.domain.history.ConversationRepository
import com.dochai.domain.log.DiagnosticsLog
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.HistoryRetention
import com.dochai.domain.settings.SettingsRepository
import com.dochai.domain.settings.ThemeChoice
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface SettingsEvent {
    data class ShareExport(val file: File) : SettingsEvent
    data object NothingToExport : SettingsEvent
    data object ExportFailed : SettingsEvent
    data object AllDeleted : SettingsEvent
    data object DeleteFailed : SettingsEvent
}

data class SettingsUiState(val settings: AppSettings? = null, val app: AppInfo? = null)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val conversations: ConversationRepository,
    private val diagnostics: DiagnosticsLog,
    appInfo: AppInfoProvider,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val app = appInfo.info()

    val state: StateFlow<SettingsUiState> = repository.settings
        .map { SettingsUiState(it, app) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(null, app))

    private val eventChannel = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    fun setTheme(value: ThemeChoice) = launch("setTheme") { repository.setTheme(value) }
    fun setDynamicColor(value: Boolean) = launch("setDynamicColor") { repository.setDynamicColor(value) }
    fun setHaptics(value: Boolean) = launch("setHaptics") { repository.setHaptics(value) }
    fun setRetention(value: HistoryRetention) = launch("setRetention") { repository.setRetention(value) }
    fun setIncognito(value: Boolean) = launch("setIncognito") { repository.setIncognito(value) }

    fun export() {
        viewModelScope.launch {
            try {
                val all = conversations.exportAll()
                if (all.isEmpty()) {
                    eventChannel.trySend(SettingsEvent.NothingToExport)
                    return@launch
                }
                eventChannel.trySend(SettingsEvent.ShareExport(HistoryExporter.write(context, all)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.record("settings.export", e)
                eventChannel.trySend(SettingsEvent.ExportFailed)
            }
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            try {
                conversations.deleteAll()
                repository.clear()
                diagnostics.clear()
                HistoryExporter.clear(context)
                eventChannel.trySend(SettingsEvent.AllDeleted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.record("settings.deleteAll", e)
                eventChannel.trySend(SettingsEvent.DeleteFailed)
            }
        }
    }

    private fun launch(component: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.record("settings.$component", e)
            }
        }
    }
}
