package com.dochai.designsystem.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** 4dp grid. Screen padding is 16dp compact, 24dp medium and up. */
object Spacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp

    val screenCompact = 16.dp
    val screenMedium = 24.dp

    /** Minimum touch target (Section 9). */
    val minTouch = 48.dp
    val micButton = 56.dp
}

/** Radii: 8 chips, 16 cards, 22 message bubbles (with a 6dp tail corner on the sender side). */
object Radii {
    val chip = 8.dp
    val card = 16.dp
    val bubble = 22.dp
    val bubbleTail = 6.dp
}

internal val DochaiShapes = Shapes(
    extraSmall = RoundedCornerShape(Radii.chip),
    small = RoundedCornerShape(Radii.chip),
    medium = RoundedCornerShape(Radii.card),
    large = RoundedCornerShape(Radii.bubble),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Motion tokens (7.5): 150 / 250 / 400 ms, emphasized easing in, standard easing out. */
object Motion {
    const val Short = 150
    const val Medium = 250
    const val Long = 400

    val EmphasizedIn = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val StandardOut = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    fun <T> gentleSpring() = spring<T>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
}

/** True when the user turned animations off (system "Remove animations" / animator scale 0). */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isReducedMotion(context) }
}

fun isReducedMotion(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** User toggle for haptics (Settings > General). */
val LocalHapticsEnabled = compositionLocalOf { true }
