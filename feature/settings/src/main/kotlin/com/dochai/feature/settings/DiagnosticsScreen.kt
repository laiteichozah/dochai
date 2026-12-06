package com.dochai.feature.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dochai.designsystem.components.DochaiScreen
import com.dochai.designsystem.components.EmptyState
import com.dochai.designsystem.components.LoadingState
import com.dochai.designsystem.theme.Spacing
import com.dochai.domain.device.AppInfoProvider
import com.dochai.domain.log.DiagnosticsLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DiagnosticsState {
    data object Loading : DiagnosticsState
    data class Loaded(val entries: List<String>) : DiagnosticsState
}

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val log: DiagnosticsLog,
    appInfo: AppInfoProvider,
) : ViewModel() {
    val versionName: String = appInfo.info().versionName
    private val _state = MutableStateFlow<DiagnosticsState>(DiagnosticsState.Loading)
    val state: StateFlow<DiagnosticsState> = _state

    init {
        refresh()
    }

    private fun refresh() {
        viewModelScope.launch {
            _state.value = DiagnosticsState.Loaded(try { log.entries() } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() })
        }
    }

    fun clear() {
        viewModelScope.launch {
            try { log.clear() } catch (e: CancellationException) { throw e } catch (_: Exception) { /* nothing more to record it in */ }
            refresh()
        }
    }
}

@Composable
fun DiagnosticsRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: DiagnosticsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val header = stringResource(R.string.diagnostics_report_header, viewModel.versionName)
    val chooser = stringResource(R.string.diagnostics_share_chooser)
    val cleared = stringResource(R.string.diagnostics_cleared)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    DiagnosticsScreen(
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onShare = { entries ->
            val text = (listOf(header) + entries).joinToString("\n")
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            context.startActivity(Intent.createChooser(send, chooser).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        },
        onClear = { viewModel.clear(); scope.launch { snackbar.showSnackbar(cleared) } },
        modifier = modifier,
    )
}

@Composable
fun DiagnosticsScreen(
    state: DiagnosticsState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onShare: (List<String>) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DochaiScreen(title = stringResource(R.string.diagnostics_title), onBack = onBack, modifier = modifier) { padding ->
        when (state) {
            DiagnosticsState.Loading -> LoadingState(Modifier.padding(padding))
            is DiagnosticsState.Loaded -> Column(Modifier.padding(padding).fillMaxSize()) {
                Text(
                    stringResource(R.string.diagnostics_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.md),
                )
                if (state.entries.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.diagnostics_empty_title),
                        message = stringResource(R.string.diagnostics_empty_message),
                    )
                } else {
                    Row(Modifier.padding(horizontal = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Button(onClick = { onShare(state.entries) }) { Text(stringResource(R.string.diagnostics_share)) }
                        OutlinedButton(onClick = onClear) { Text(stringResource(R.string.diagnostics_clear)) }
                    }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        itemsIndexed(state.entries) { _, line ->
                            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar)
    }
}
