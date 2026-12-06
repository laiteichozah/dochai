package com.dochai.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dochai.ai.navigation.DochaiApp
import com.dochai.designsystem.theme.DochaiTheme
import com.dochai.designsystem.theme.ThemeMode
import com.dochai.domain.settings.ThemeChoice
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.settings.value == null }
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val current = settings ?: return@setContent
            DochaiTheme(
                themeMode = when (current.theme) {
                    ThemeChoice.SYSTEM -> ThemeMode.SYSTEM
                    ThemeChoice.DARK -> ThemeMode.DARK
                    ThemeChoice.LIGHT -> ThemeMode.LIGHT
                },
                dynamicColor = current.dynamicColor,
                hapticsEnabled = current.haptics,
            ) {
                DochaiApp()
            }
        }
    }
}
