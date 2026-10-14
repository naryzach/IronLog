package com.naryzach.ironlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TimeframeTest {
    private val today = LocalDate.of(2026, 10, 12)

    @Test fun `all time has no limits`() {
        assertEquals(null to null, Timeframe().range(today))
        assertTrue(Timeframe().contains(LocalDate.of(2017, 1, 1), today))
    }

    @Test fun `the last 7 and 30 days include today and count back`() {
        val week = Timeframe(TimeframePreset.DAYS_7)
        assertTrue(week.contains(today, today))
        assertTrue(week.contains(today.minusDays(6), today))
        assertFalse(week.contains(today.minusDays(7), today))
        assertTrue(Timeframe(TimeframePreset.DAYS_30).contains(today.minusDays(29), today))
        assertFalse(Timeframe(TimeframePreset.DAYS_30).contains(today.minusDays(30), today))
    }

    @Test fun `months and years are calendar based`() {
        val three = Timeframe(TimeframePreset.MONTHS_3)
        assertTrue(three.contains(LocalDate.of(2026, 7, 13), today))
        assertFalse(three.contains(LocalDate.of(2026, 7, 12), today))
        val year = Timeframe(TimeframePreset.YEAR_1)
        assertTrue(year.contains(LocalDate.of(2025, 10, 13), today))
        assertFalse(year.contains(LocalDate.of(2025, 10, 12), today))
    }

    @Test fun `this year starts on January first`() {
        val t = Timeframe(TimeframePreset.THIS_YEAR)
        assertTrue(t.contains(LocalDate.of(2026, 1, 1), today))
        assertFalse(t.contains(LocalDate.of(2025, 12, 31), today))
    }

    @Test fun `a custom range is inclusive and tolerates being picked backwards`() {
        val t = Timeframe(TimeframePreset.CUSTOM, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31))
        assertTrue(t.contains(LocalDate.of(2026, 3, 1), today))
        assertTrue(t.contains(LocalDate.of(2026, 3, 31), today))
        assertFalse(t.contains(LocalDate.of(2026, 4, 1), today))
        val backwards = Timeframe(TimeframePreset.CUSTOM, LocalDate.of(2026, 3, 31), LocalDate.of(2026, 3, 1))
        assertEquals(t.range(today), backwards.range(today))
    }

    @Test fun `an unfinished custom range limits only the side that is set`() {
        val t = Timeframe(TimeframePreset.CUSTOM, LocalDate.of(2026, 3, 1), null)
        assertNull(t.range(today).second)
        assertTrue(t.contains(today, today))
        assertFalse(t.contains(LocalDate.of(2026, 2, 28), today))
    }
}
