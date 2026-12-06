package com.dochai.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.dochai.designsystem.components.DochaiScreen
import com.dochai.designsystem.components.SettingsInfoRow
import com.dochai.designsystem.theme.DochaiText
import com.dochai.designsystem.theme.Spacing
import com.dochai.domain.device.AppInfo
import com.dochai.domain.device.AppInfoProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class AboutViewModel @Inject constructor(provider: AppInfoProvider) : ViewModel() {
    val info: AppInfo = provider.info()
}

@Composable
fun AboutRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: AboutViewModel = hiltViewModel()) {
    AboutScreen(viewModel.info, onBack, modifier)
}

@Composable
fun AboutScreen(info: AppInfo, onBack: () -> Unit, modifier: Modifier = Modifier) {
    DochaiScreen(title = stringResource(R.string.about_title), onBack = onBack, modifier = modifier) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.xs)) {
                Text(stringResource(R.string.about_wordmark), style = DochaiText.Wordmark, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            SettingsInfoRow(
                stringResource(R.string.about_version),
                stringResource(R.string.about_version_value, info.versionName, info.versionCode) + "\n" +
                    stringResource(if (info.debuggable) R.string.about_build_debug else R.string.about_build_release),
            )
            Heading(stringResource(R.string.about_how_title))
            Text(stringResource(R.string.about_how_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Spacing.md), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Heading(stringResource(R.string.about_licenses_title))
            Text(stringResource(R.string.about_licenses_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs).padding(top = Spacing.sm).semantics { heading() },
    )
}
