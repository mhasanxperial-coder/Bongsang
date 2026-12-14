package com.example

import com.example.data.model.FormatUtils
import com.example.data.model.OknamItem
import com.example.data.model.ThursdayCalendarUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ExampleUnitTest {
    @Test
    fun thursdayCutoffAlwaysLandsOnThursday() {
        val monday = LocalDate.of(2026, 12, 14)
        val thursday = ThursdayCalendarUtils.currentThursdayDate(monday)
        assertEquals(DayOfWeek.THURSDAY, thursday.dayOfWeek)
        assertEquals("2026-12-17", ThursdayCalendarUtils.currentThursdayKey(monday))
        assertEquals("2026-12", ThursdayCalendarUtils.currentMonthKey(monday))
        assertEquals(LocalDate.of(2026, 12, 24), ThursdayCalendarUtils.nextThursdayDate("2026-12-17"))
    }

    @Test
    fun oknamItemComputesCumulativeVolumeAndPercentages() {
        val item = OknamItem(
            targetVolume = 200.0,
            previousWeekVolume = 80.0,
            currentWeekVolume = 40.0
        )
        assertEquals(120.0, item.cumulativeVolume, 0.001)
        assertEquals(40.0, item.previousPercent, 0.001)
        assertEquals(20.0, item.currentWeekPercent, 0.001)
        assertEquals(60.0, item.cumulativePercent, 0.001)
        assertTrue(FormatUtils.formatPercent(item.cumulativePercent) == "60.0%")
    }
}
