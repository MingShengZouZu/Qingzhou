package com.smbbrowser.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ThemeFlowEngineTest {

    @Test
    fun `default diurnal schedule flips precisely at 06_30 and 18_30`() {
        val schedule = DayNightSchedule()
        assertEquals(DayPhase.NIGHT, schedule.resolvePhase(6 * 60 + 29))
        assertEquals(DayPhase.DAY, schedule.resolvePhase(6 * 60 + 30))
        assertEquals(DayPhase.DAY, schedule.resolvePhase(12 * 60))
        assertEquals(DayPhase.DAY, schedule.resolvePhase(18 * 60 + 29))
        assertEquals(DayPhase.NIGHT, schedule.resolvePhase(18 * 60 + 30))
        assertEquals(DayPhase.NIGHT, schedule.resolvePhase(0))
        assertFalse(DayPhase.DAY.isDark)
        assertTrue(DayPhase.NIGHT.isDark)
    }

    @Test
    fun `inverted night-wrap schedule handles midnight crossing cleanly`() {
        val schedule = DayNightSchedule(dayStartMinute = 20 * 60, nightStartMinute = 4 * 60)
        assertEquals(DayPhase.DAY, schedule.resolvePhase(23 * 60 + 30))
        assertEquals(DayPhase.DAY, schedule.resolvePhase(2 * 60))
        assertEquals(DayPhase.NIGHT, schedule.resolvePhase(4 * 60))
        assertEquals(DayPhase.NIGHT, schedule.resolvePhase(15 * 60))
    }

    @Test
    fun `millisUntilNextTransition calculates exact wait to next boundary`() {
        val tz = TimeZone.getTimeZone("UTC")
        val schedule = DayNightSchedule(dayStartMinute = 6 * 60 + 30, nightStartMinute = 18 * 60 + 30)

        val calBeforeDay = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 17, 6, 20, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(10 * 60 * 1000L, schedule.millisUntilNextTransition(calBeforeDay.timeInMillis, tz))

        val calLateNight = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 17, 23, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(7 * 3600 * 1000L, schedule.millisUntilNextTransition(calLateNight.timeInMillis, tz))
    }

    @Test
    fun `formatMinuteOfDay and stepMinuteOfDay wrap cleanly around 24 hours`() {
        assertEquals("06:30", formatMinuteOfDay(6 * 60 + 30))
        assertEquals("00:00", formatMinuteOfDay(0))
        assertEquals("23:30", formatMinuteOfDay(stepMinuteOfDay(0, -30)))
        assertEquals("00:00", formatMinuteOfDay(stepMinuteOfDay(23 * 60 + 30, 30)))
    }
}
