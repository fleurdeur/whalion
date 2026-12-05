package com.whalion.deep

import com.whalion.deep.data.Achievements
import com.whalion.deep.data.DayRecord
import com.whalion.deep.data.Profile
import com.whalion.deep.data.Quests
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {
    private fun daily(day: Int, answered: Int = 7, strikes: Int = 0) = DayRecord(
        day = day,
        depth = 7000,
        points = 700,
        strikes = strikes,
        answered = answered,
    )

    @Test
    fun aFirstDiveUnlocksTheShallowBadges() {
        Profile.todayIndexCached = 916
        val profile = Profile(days = mapOf(916 to daily(916)), bestDepth = 7000)
        val unlocked = Achievements.evaluate(profile)
        assertTrue(unlocked.contains("first_dive"))
        assertTrue(unlocked.contains("depth_1000"))
        assertTrue(unlocked.contains("depth_5000"))
        assertTrue(unlocked.contains("perfect"))
    }

    @Test
    fun depthBadgesRequireTheActualDepth() {
        val profile = Profile(bestDepth = 2999)
        val unlocked = Achievements.evaluate(profile)
        assertTrue(unlocked.contains("depth_1000"))
        assertFalse(unlocked.contains("depth_3000"))
    }

    @Test
    fun modestProgressUnlocksNothingBeyondTheFirstDive() {
        Profile.todayIndexCached = 10
        val profile = Profile(days = mapOf(10 to daily(10, answered = 1, strikes = 1)), bestDepth = 100)
        val unlocked = Achievements.evaluate(profile)
        assertEquals(listOf("first_dive"), unlocked)
    }

    @Test
    fun dailyQuestsAreThreeDistinctDeterministicPrompts() {
        val first = Quests.forDay(916)
        val again = Quests.forDay(916)
        assertEquals(first, again)
        assertEquals(3, first.size)
        assertEquals(3, first.map { it.id }.distinct().size)
    }
}
