package com.dochai.ai.navigation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.dochai.designsystem.icons.DochaiIcons
import com.dochai.feature.assistant.AssistantRoute
import com.dochai.feature.assistant.CommandsRoute
import com.dochai.feature.assistant.HistoryRoute
import com.dochai.feature.settings.AboutRoute
import com.dochai.feature.settings.DiagnosticsRoute
import com.dochai.feature.settings.SettingsRoute
import kotlin.reflect.KClass
import com.dochai.feature.assistant.R as AssistantR

private enum class TopLevel(val route: Any, val type: KClass<*>, val label: Int, val icon: ImageVector) {
    ASSISTANT(AssistantDestination(), AssistantDestination::class, AssistantR.string.nav_assistant, DochaiIcons.Chat),
    HISTORY(HistoryDestination, HistoryDestination::class, AssistantR.string.nav_history, DochaiIcons.History),
    COMMANDS(CommandsDestination, CommandsDestination::class, AssistantR.string.nav_commands, DochaiIcons.Commands),
}

/** Below this width the app uses a bottom bar; at or above it, a rail (phones in landscape, tablets, foldables). */
private const val RAIL_MIN_WIDTH_DP = 600

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DochaiApp() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val current = TopLevel.entries.firstOrNull { top -> destination?.hasRoute(top.type) == true }
    val widthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val wide = widthDp >= RAIL_MIN_WIDTH_DP.dp
    val keyboardOpen = WindowInsets.isImeVisible

    fun goTop(target: TopLevel) {
        navController.navigate(target.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = target != TopLevel.ASSISTANT }
            launchSingleTop = true
            restoreState = target != TopLevel.ASSISTANT
        }
    }

    fun openConversation(id: Long = 0L, command: String? = null) {
        navController.navigate(AssistantDestination(id, command)) {
            popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
            launchSingleTop = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (current != null && !wide && !keyboardOpen) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TopLevel.entries.forEach { item ->
                        NavigationBarItem(
                            selected = item == current,
                            onClick = { goTop(item) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (current != null && wide) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TopLevel.entries.forEach { item ->
                        NavigationRailItem(
                            selected = item == current,
                            onClick = { goTop(item) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
            NavHost(navController, startDestination = AssistantDestination(), modifier = Modifier.weight(1f)) {
                composable<AssistantDestination> {
                    AssistantRoute(
                        onOpenSettings = { navController.navigate(SettingsDestination) { launchSingleTop = true } },
                        onOpenCommands = { goTop(TopLevel.COMMANDS) },
                    )
                }
                composable<HistoryDestination> {
                    HistoryRoute(
                        onOpenConversation = { openConversation(id = it) },
                        onStartConversation = { openConversation() },
                    )
                }
                composable<CommandsDestination> {
                    CommandsRoute(onTry = { openConversation(command = it) })
                }
                composable<SettingsDestination> {
                    SettingsRoute(
                        onBack = { navController.popBackStack() },
                        onOpenAbout = { navController.navigate(AboutDestination) { launchSingleTop = true } },
                        onOpenDiagnostics = { navController.navigate(DiagnosticsDestination) { launchSingleTop = true } },
                    )
                }
                composable<AboutDestination> { AboutRoute(onBack = { navController.popBackStack() }) }
                composable<DiagnosticsDestination> { DiagnosticsRoute(onBack = { navController.popBackStack() }) }
            }
        }
    }
}
