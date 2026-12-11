package com.fitvault.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateUtils {
    private val fullDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
    private val shortDateFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val monthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun formatEpochDay(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(fullDateFmt)

    fun formatTimestampShort(timestampMillis: Long?): String {
        if (timestampMillis == null) return "Never worn"
        val date = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        return date.format(shortDateFmt)
    }

    fun formatMonthYear(date: LocalDate): String = date.format(monthYearFmt).uppercase()

    fun calculateWearStreakDays(epochDays: List<Long>, today: Long = todayEpochDay()): Int {
        if (epochDays.isEmpty()) return 0
        val distinctSet = epochDays.toSet()
        var cursor = if (distinctSet.contains(today)) today else today - 1
        var streak = 0
        while (distinctSet.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }
}
