package io.github.takashyx.amassistantfix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogEntryTest {
    private val entry = LogEntry(1_700_000_000_000, 126, EventSource.MEDIA_KEY, ForwardResult.SENT)

    @Test
    fun `round trips`() = assertEquals(entry, LogEntry.decode(entry.encode()))

    @Test
    fun `ignores damaged lines`() {
        listOf("", "x", "1|2|3", "a|126|MEDIA_KEY|SENT", "1|126|OTHER|SENT", "1|126|MEDIA_KEY|OTHER")
            .forEach { assertNull(it, LogEntry.decode(it)) }
    }
}
