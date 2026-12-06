package com.dochai.feature.settings

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dochai.designsystem.components.DochaiScreen
import com.dochai.designsystem.components.LoadingState
import com.dochai.designsystem.components.SettingsActionRow
import com.dochai.designsystem.components.SettingsInfoRow
import com.dochai.designsystem.components.SettingsRadioRow
import com.dochai.designsystem.components.SettingsSection
import com.dochai.designsystem.components.SettingsSwitchRow
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.HistoryRetention
import com.dochai.domain.settings.ThemeChoice
import java.io.File

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val empty = stringResource(R.string.settings_export_empty)
    val failed = stringResource(R.string.settings_export_failed)
    val deleted = stringResource(R.string.settings_delete_all_done)
    val deleteFailed = stringResource(R.string.settings_delete_all_failed)
    val chooser = stringResource(R.string.settings_export_share)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShareExport -> shareExport(context, event.file, chooser)
                SettingsEvent.NothingToExport -> snackbar.showSnackbar(empty)
                SettingsEvent.ExportFailed -> snackbar.showSnackbar(failed)
                SettingsEvent.AllDeleted -> snackbar.showSnackbar(deleted)
                SettingsEvent.DeleteFailed -> snackbar.showSnackbar(deleteFailed)
            }
        }
    }
    val settings = state.settings
    val app = state.app
    SettingsScreen(
        settings = settings,
        internetDeclared = app?.internetDeclared ?: false,
        requestedPermissions = app?.requestedPermissions.orEmpty(),
        snackbar = snackbar,
        onBack = onBack,
        onTheme = viewModel::setTheme,
        onDynamicColor = viewModel::setDynamicColor,
        onHaptics = viewModel::setHaptics,
        onRetention = viewModel::setRetention,
        onIncognito = viewModel::setIncognito,
        onExport = viewModel::export,
        onDeleteAll = viewModel::deleteAllData,
        onOpenAbout = onOpenAbout,
        onOpenDiagnostics = onOpenDiagnostics,
        modifier = modifier,
    )
}

@Composable
fun SettingsScreen(
    settings: AppSettings?,
    internetDeclared: Boolean,
    requestedPermissions: List<String>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onTheme: (ThemeChoice) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onRetention: (HistoryRetention) -> Unit,
    onIncognito: (Boolean) -> Unit,
    onExport: () -> Unit,
    onDeleteAll: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    DochaiScreen(title = stringResource(R.string.settings_title), onBack = onBack, modifier = modifier) { padding ->
        if (settings == null) {
            LoadingState(Modifier.padding(padding))
            return@DochaiScreen
        }
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            SettingsSection(stringResource(R.string.settings_general)) {
                SettingsSwitchRow(
                    stringResource(R.string.settings_haptics),
                    stringResource(R.string.settings_haptics_summary),
                    settings.haptics,
                    onHaptics,
                )
            }
            SettingsSection(stringResource(R.string.settings_appearance)) {
                SettingsRadioRow(stringResource(R.string.settings_theme_system), settings.theme == ThemeChoice.SYSTEM, { onTheme(ThemeChoice.SYSTEM) })
                SettingsRadioRow(stringResource(R.string.settings_theme_dark), settings.theme == ThemeChoice.DARK, { onTheme(ThemeChoice.DARK) })
                SettingsRadioRow(stringResource(R.string.settings_theme_light), settings.theme == ThemeChoice.LIGHT, { onTheme(ThemeChoice.LIGHT) })
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsSwitchRow(
                        stringResource(R.string.settings_dynamic_color),
                        stringResource(R.string.settings_dynamic_color_summary),
                        settings.dynamicColor,
                        onDynamicColor,
                    )
                }
            }
            SettingsSection(stringResource(R.string.settings_privacy)) {
                SettingsInfoRow(stringResource(R.string.settings_privacy), stringResource(R.string.settings_privacy_intro))
                SettingsInfoRow(stringResource(R.string.settings_retention_title), null)
                retentionOptions().forEach { (value, label) ->
                    SettingsRadioRow(
                        title = label,
                        selected = settings.retention == value,
                        onSelect = { onRetention(value) },
                        summary = if (value == HistoryRetention.DONT_SAVE) stringResource(R.string.settings_retention_none_summary) else null,
                    )
                }
                SettingsSwitchRow(
                    stringResource(R.string.settings_incognito),
                    stringResource(R.string.settings_incognito_summary),
                    settings.incognito,
                    onIncognito,
                )
                SettingsActionRow(stringResource(R.string.settings_export), stringResource(R.string.settings_export_summary), onExport)
                SettingsActionRow(
                    stringResource(R.string.settings_delete_all),
                    stringResource(R.string.settings_delete_all_summary),
                    { confirmDelete = true },
                    destructive = true,
                )
            }
            SettingsSection(stringResource(R.string.settings_permissions)) {
                SettingsInfoRow(
                    stringResource(R.string.settings_permissions_network),
                    stringResource(if (internetDeclared) R.string.settings_permissions_network_present else R.string.settings_permissions_network_none),
                )
                SettingsInfoRow(
                    stringResource(R.string.settings_permissions_requested),
                    requestedPermissions.takeIf { it.isNotEmpty() }?.joinToString("\n") { it.substringAfterLast('.') }
                        ?: stringResource(R.string.settings_permissions_requested_none),
                )
                SettingsInfoRow(stringResource(R.string.settings_permissions_later), stringResource(R.string.settings_permissions_later_summary))
            }
            SettingsSection(stringResource(R.string.about_title)) {
                SettingsActionRow(stringResource(R.string.settings_about_row), null, onOpenAbout)
                SettingsActionRow(stringResource(R.string.settings_diagnostics_row), stringResource(R.string.settings_diagnostics_row_summary), onOpenDiagnostics)
            }
        }
        SnackbarHost(snackbar)
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.settings_delete_all_title)) },
            text = { Text(stringResource(R.string.settings_delete_all_message)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDeleteAll() }) { Text(stringResource(R.string.settings_delete_all_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.settings_cancel)) } },
        )
    }
}

@Composable
private fun retentionOptions(): List<Pair<HistoryRetention, String>> = listOf(
    HistoryRetention.FOREVER to stringResource(R.string.settings_retention_forever),
    HistoryRetention.DAYS_90 to stringResource(R.string.settings_retention_90),
    HistoryRetention.DAYS_30 to stringResource(R.string.settings_retention_30),
    HistoryRetention.DAYS_7 to stringResource(R.string.settings_retention_7),
    HistoryRetention.DONT_SAVE to stringResource(R.string.settings_retention_none),
)

private fun shareExport(context: Context, file: File, chooserTitle: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/json")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
