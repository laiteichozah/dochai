package com.dochai.data.log

import android.content.Context
import com.dochai.domain.time.ClockProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Local-only error log with rotation (Section 16). Records WHEN and WHAT KIND of failure, never user content:
 * the component name, the exception class and the first stack frame. Shared only when the user taps Share report.
 */
class LocalErrorLog(
    context: Context,
    private val clock: ClockProvider,
    private val io: CoroutineDispatcher,
    private val maxEntries: Int = MAX_ENTRIES,
) : com.dochai.domain.log.DiagnosticsLog {
    private val file = File(context.filesDir, "logs/errors.log")

    override suspend fun record(component: String, error: Throwable) = withContext(io) {
        val frame = error.stackTrace.firstOrNull()?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" } ?: "?"
        append("${clock.now()} $component ${error.javaClass.simpleName} at $frame")
    }

    override suspend fun entries(): List<String> = withContext(io) {
        if (file.exists()) file.readLines().filter { it.isNotBlank() }.asReversed() else emptyList()
    }

    override suspend fun clear() = withContext(io) { file.delete(); Unit }

    private fun append(line: String) {
        file.parentFile?.mkdirs()
        val lines = (if (file.exists()) file.readLines() else emptyList()) + line.replace('\n', ' ')
        file.writeText(lines.takeLast(maxEntries).joinToString("\n") + "\n")
    }

    companion object {
        const val MAX_ENTRIES = 50
    }
}
