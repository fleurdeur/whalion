package com.whalion.deep

import com.whalion.deep.data.DayRecord
import com.whalion.deep.data.Schedule
import com.whalion.deep.data.computeStreak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakTest {
    private fun record(day: Int, answered: Int = 1) = DayRecord(
        day = day,
        depth = 700,
        points = 70,
        strikes = 0,
        answered = answered,
    )

    @Test
    fun countsBackFromTodayWhenTodayPlayed() {
        val days = mapOf(914 to record(914), 915 to record(915), 916 to record(916))
        assertEquals(3, computeStreak(days, 916))
    }

    @Test
    fun keepsStreakAliveBeforeDivingToday() {
        val days = mapOf(914 to record(914), 915 to record(915))
        assertEquals(2, computeStreak(days, 916))
    }

    @Test
    fun breaksOnAGap() {
        val days = mapOf(912 to record(912), 915 to record(915), 916 to record(916))
        assertEquals(2, computeStreak(days, 916))
    }

    @Test
    fun emptyProfileHasNoStreak() {
        assertEquals(0, computeStreak(emptyMap(), 916))
    }

    @Test
    fun anUntouchedRecordDoesNotCount() {
        val days = mapOf(915 to record(915, answered = 0), 916 to record(916))
        assertEquals(1, computeStreak(days, 916))
    }

    @Test
    fun scheduleIndexesFromLaunchDate() {
        Schedule.configure("2024-06-01", 2555)
        assertEquals(0, Schedule.dayIndexFor(java.time.LocalDate.of(2024, 6, 1)))
        assertEquals(1, Schedule.dayIndexFor(java.time.LocalDate.of(2024, 6, 2)))
        assertEquals(916, Schedule.dayIndexFor(java.time.LocalDate.of(2026, 12, 4)))
    }

    @Test
    fun availabilityRespectsTodayAndScheduleEnd() {
        Schedule.configure("2024-06-01", 10)
        val today = Schedule.todayIndex()
        assertTrue(Schedule.isAvailable(0))
        assertFalse(Schedule.isAvailable(-1))
        if (today > 9) assertFalse(Schedule.isAvailable(10))
    }

    @Test
    fun countdownFormatting() {
        assertEquals("00:30", Schedule.countdownLabel(30))
        assertEquals("05:00", Schedule.countdownLabel(300))
        assertEquals("1:00:05", Schedule.countdownLabel(3605))
    }
}
