/*
 * PulseWave — GPL-3.0
 * Rolling 500-line in-memory diagnostic logger.
 */
package io.github.omkargzp78.pulsewave.logging

import io.github.omkargzp78.pulsewave.platform.currentEpochMillis
import io.github.omkargzp78.pulsewave.platform.formatTimestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LogLevel(val tag: String) {
    DEBUG("D"),
    INFO("I"),
    WARN("W"),
    ERROR("E"),
}

data class LogEntry(
    val timestampMs: Long,
    val level: LogLevel,
    val scope: String,
    val message: String,
) {
    fun format(): String = "${formatTimestamp(timestampMs)} [${level.tag}/$scope] $message"
}

object DebugLogger {
    private const val MAX_LINES = 500
    private val buffer = ArrayDeque<LogEntry>(MAX_LINES)
    private val lock = Any()

    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun d(scope: String, message: String) = append(LogLevel.DEBUG, scope, message)
    fun i(scope: String, message: String) = append(LogLevel.INFO, scope, message)
    fun w(scope: String, message: String) = append(LogLevel.WARN, scope, message)
    fun e(scope: String, message: String, throwable: Throwable? = null) {
        val full = if (throwable != null) {
            "$message (${throwable::class.simpleName}: ${throwable.message})"
        } else {
            message
        }
        append(LogLevel.ERROR, scope, full)
    }

    private fun append(level: LogLevel, scope: String, message: String) {
        val entry = LogEntry(
            timestampMs = currentEpochMillis(),
            level = level,
            scope = scope,
            message = message.replace('\n', ' ').trim(),
        )
        val snapshot = synchronized(lock) {
            if (buffer.size >= MAX_LINES) {
                buffer.removeFirst()
            }
            buffer.addLast(entry)
            buffer.toList()
        }
        _entries.value = snapshot
    }

    fun exportText(): String = synchronized(lock) {
        if (buffer.isEmpty()) "No log entries yet."
        else buffer.joinToString("\n") { it.format() }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
        _entries.value = emptyList()
    }
}
