package com.dochai.feature.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.dochai.designsystem.theme.DochaiTheme
import com.dochai.domain.device.AppInfo
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.HistoryRetention
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Core UI behavior of Settings, About and Diagnostics. Needs Robolectric to run on the JVM. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsScreensUiTest {
    @get:Rule val compose = createComposeRule()

    private fun settings(retention: (HistoryRetention) -> Unit = {}, deleteAll: () -> Unit = {}, internet: Boolean = false) =
        compose.setContent {
            DochaiTheme {
                SettingsScreen(
                    settings = AppSettings(), internetDeclared = internet, requestedPermissions = emptyList(), snackbar = SnackbarHostState(),
                    onBack = {}, onTheme = {}, onDynamicColor = {}, onHaptics = {}, onRetention = retention, onIncognito = {},
                    onExport = {}, onDeleteAll = deleteAll, onOpenAbout = {}, onOpenDiagnostics = {},
                )
            }
        }

    @Test
    fun permissionsSectionStatesThereIsNoInternetAccess() {
        settings()
        compose.onNodeWithText("None. This build doesn't ask for the internet permission, so it can't connect to anything.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun anUnexpectedInternetPermissionIsReportedNotHidden() {
        settings(internet = true)
        compose.onNodeWithText("This build declares the internet permission. That is unexpected for Dochai; please report it.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun retentionChoiceIsReported() {
        var chosen: HistoryRetention? = null
        settings(retention = { chosen = it })
        compose.onNodeWithText("For 30 days").performScrollTo().performClick()
        assertEquals(HistoryRetention.DAYS_30, chosen)
    }

    @Test
    fun deletingEverythingAsksFirstAndOnlyThenActs() {
        var deleted = false
        settings(deleteAll = { deleted = true })
        compose.onNodeWithText("Delete all app data").performScrollTo().performClick()
        compose.onNodeWithText("Delete all app data?").assertIsDisplayed()
        assertEquals(false, deleted)
        compose.onNodeWithText("Delete everything").performClick()
        assertEquals(true, deleted)
    }

    @Test
    fun diagnosticsShowsAFriendlyEmptyState() {
        compose.setContent { DochaiTheme { DiagnosticsScreen(DiagnosticsState.Loaded(emptyList()), SnackbarHostState(), {}, {}, {}) } }
        compose.onNodeWithText("No errors recorded").assertIsDisplayed()
    }

    @Test
    fun aboutShowsTheBuildItReallyIs() {
        compose.setContent { DochaiTheme { AboutScreen(AppInfo("0.1.0", 1, debuggable = false, requestedPermissions = emptyList()), {}) } }
        compose.onNodeWithText("0.1.0 (1)\nRelease build").assertIsDisplayed()
    }
}
