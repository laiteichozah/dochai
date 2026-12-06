package com.dochai.designsystem.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Simple 24dp line icons for concepts the core Material icon set lacks. Tinted by the caller. */
object DochaiIcons {
    private fun line(name: String, build: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = build,
            )
        }.build()

    val Chat: ImageVector by lazy {
        line("Chat") {
            moveTo(6f, 4f); horizontalLineTo(18f); quadTo(21f, 4f, 21f, 7f); verticalLineTo(14f)
            quadTo(21f, 17f, 18f, 17f); horizontalLineTo(11f); lineTo(6f, 21f); verticalLineTo(17f)
            quadTo(3f, 17f, 3f, 14f); verticalLineTo(7f); quadTo(3f, 4f, 6f, 4f); close()
        }
    }

    val History: ImageVector by lazy {
        line("History") {
            moveTo(12f, 4f)
            arcTo(8f, 8f, 0f, true, true, 12f, 20f)
            arcTo(8f, 8f, 0f, true, true, 12f, 4f)
            moveTo(12f, 8f); verticalLineTo(12f); lineTo(15f, 14f)
        }
    }

    val Commands: ImageVector by lazy {
        line("Commands") {
            moveTo(9f, 6f); horizontalLineTo(20f)
            moveTo(9f, 12f); horizontalLineTo(20f)
            moveTo(9f, 18f); horizontalLineTo(20f)
            moveTo(4f, 6f); horizontalLineTo(4.1f)
            moveTo(4f, 12f); horizontalLineTo(4.1f)
            moveTo(4f, 18f); horizontalLineTo(4.1f)
        }
    }

    val Copy: ImageVector by lazy {
        line("Copy") {
            moveTo(10f, 9f); horizontalLineTo(18f); quadTo(20f, 9f, 20f, 11f); verticalLineTo(18f)
            quadTo(20f, 20f, 18f, 20f); horizontalLineTo(10f); quadTo(8f, 20f, 8f, 18f); verticalLineTo(11f)
            quadTo(8f, 9f, 10f, 9f); close()
            moveTo(5f, 15f); quadTo(4f, 15f, 4f, 14f); verticalLineTo(6f); quadTo(4f, 4f, 6f, 4f); horizontalLineTo(14f)
            quadTo(15f, 4f, 15f, 5f)
        }
    }

    val Bolt: ImageVector by lazy {
        ImageVector.Builder("Bolt", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(13f, 2f); lineTo(5f, 13.5f); horizontalLineTo(11f); lineTo(10f, 22f)
                lineTo(19f, 10f); horizontalLineTo(12.5f); close()
            }
        }.build()
    }

    val Shield: ImageVector by lazy {
        line("Shield") {
            moveTo(12f, 3f); lineTo(19f, 6f); verticalLineTo(12f); quadTo(19f, 18f, 12f, 21f)
            quadTo(5f, 18f, 5f, 12f); verticalLineTo(6f); close()
            moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15f, 10f)
        }
    }
}
