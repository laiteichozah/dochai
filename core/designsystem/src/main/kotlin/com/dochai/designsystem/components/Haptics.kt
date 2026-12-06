package com.dochai.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.dochai.designsystem.theme.LocalHapticsEnabled

/** Subtle haptics (7.6), switched off by the user's Settings > General toggle. */
class DochaiHaptics internal constructor(private val feedback: HapticFeedback, private val enabled: Boolean) {
    fun tick() { if (enabled) feedback.performHapticFeedback(HapticFeedbackType.ContextClick) }
    fun confirm() { if (enabled) feedback.performHapticFeedback(HapticFeedbackType.Confirm) }
    fun reject() { if (enabled) feedback.performHapticFeedback(HapticFeedbackType.Reject) }
}

@Composable
fun rememberDochaiHaptics(): DochaiHaptics {
    val feedback = LocalHapticFeedback.current
    val enabled = LocalHapticsEnabled.current
    return remember(feedback, enabled) { DochaiHaptics(feedback, enabled) }
}
