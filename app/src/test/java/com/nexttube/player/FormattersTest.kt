package com.nexttube.player

import com.nexttube.player.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {
    @Test
    fun formatDuration_formatsMinutesAndHoursCorrectly() {
        assertEquals("0:00", Formatters.formatDuration(0L))
        assertEquals("0:45", Formatters.formatDuration(45_000L))
        assertEquals("2:05", Formatters.formatDuration(125_000L))
        assertEquals("1:01:05", Formatters.formatDuration(3_665_000L))
    }

    @Test
    fun formatSpeed_formatsCleanly() {
        assertEquals("1.0x", Formatters.formatSpeed(1.0f))
        assertEquals("2.0x", Formatters.formatSpeed(2.0f))
        assertEquals("1.25x", Formatters.formatSpeed(1.25f))
        assertEquals("1.5x", Formatters.formatSpeed(1.5f))
    }
}
