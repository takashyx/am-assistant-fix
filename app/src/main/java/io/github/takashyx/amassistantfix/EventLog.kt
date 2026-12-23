package io.github.takashyx.amassistantfix

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException

enum class EventSource { MEDIA_KEY, TEST_BUTTON }

data class LogEntry(
    val timeMillis: Long,
    val keyCode: Int,
    val source: EventSource,
    val result: ForwardResult,
) {
    fun encode(): String = listOf(timeMillis, keyCode, source.name, result.name).joinToString("|")

    companion object {
        fun decode(line: String): LogEntry? {
            val parts = line.split("|")
            if (parts.size != 4) return null
            return LogEntry(
                timeMillis = parts[0].toLongOrNull() ?: return null,
                keyCode = parts[1].toIntOrNull() ?: return null,
                source = EventSource.entries.find { it.name == parts[2] } ?: return null,
                result = ForwardResult.entries.find { it.name == parts[3] } ?: return null,
            )
        }
    }
}

/**
 * The most recent key presses, newest first. Holds only time, key, source and result.
 *
 * Kept on disk because the process usually ends soon after a key press, and in noBackupFilesDir so
 * it never leaves the device. Main thread only.
 */
object EventLog {
    const val MAX_ENTRIES = 50

    var entries by mutableStateOf(emptyList<LogEntry>())
        private set

    fun load(context: Context) {
        entries = read(context)
    }

    fun add(context: Context, keyCode: Int, source: EventSource, result: ForwardResult) {
        val entry = LogEntry(System.currentTimeMillis(), keyCode, source, result)
        entries = (listOf(entry) + read(context)).take(MAX_ENTRIES)
        write(context)
    }

    fun clear(context: Context) {
        entries = emptyList()
        write(context)
    }

    private fun file(context: Context) = File(context.noBackupFilesDir, "events.log")

    private fun read(context: Context): List<LogEntry> = try {
        file(context).readLines().mapNotNull(LogEntry::decode)
    } catch (_: IOException) {
        emptyList()
    }

    private fun write(context: Context) {
        try {
            file(context).writeText(entries.joinToString("\n") { it.encode() })
        } catch (_: IOException) {
            // The log is a debugging aid. Losing it must not affect key handling.
        }
    }
}
