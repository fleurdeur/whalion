package com.whalion.deep.data

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

object Schedule {
    val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    var launchDate: LocalDate = LocalDate.of(2024, 6, 1)
        private set
    var maxDay: Int = 2554
        private set

    fun configure(launch: String?, scheduleDays: Int?) {
        launchDate = try { LocalDate.parse(launch) } catch (t: Throwable) { LocalDate.of(2024, 6, 1) }
        maxDay = (scheduleDays ?: 2555) - 1
    }

    fun dayIndexFor(date: LocalDate): Int = ChronoUnit.DAYS.between(launchDate, date).toInt()

    fun todayIndex(): Int = dayIndexFor(ZonedDateTime.now(NEW_YORK).toLocalDate())

    fun dateFor(day: Int): LocalDate = launchDate.plusDays(day.toLong())

    fun isAvailable(day: Int): Boolean = day in 0..todayIndex() && day <= maxDay

    fun secondsUntilReset(now: ZonedDateTime = ZonedDateTime.now(NEW_YORK)): Long {
        val next = now.toLocalDate().plusDays(1).atStartOfDay(NEW_YORK)
        return Duration.between(now, next).seconds.coerceAtLeast(0)
    }

    fun countdownLabel(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }
}
