package com.example.domain

import java.util.Calendar
import java.util.Locale

data class StudyDate(val year: Int, val month: Int, val day: Int) : Comparable<StudyDate> {

    override fun compareTo(other: StudyDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toIsoString(): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toDisplayString(): String {
        val monthNames = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        val mLabel = monthNames.getOrElse(month - 1) { "" }
        return "$day $mLabel $year"
    }

    fun plusDays(days: Int): StudyDate {
        val cal = toCalendar()
        cal.add(Calendar.DAY_OF_MONTH, days)
        return fromCalendar(cal)
    }

    fun minusDays(days: Int): StudyDate = plusDays(-days)

    fun toEpochDay(): Long {
        val cal = toCalendar()
        return cal.timeInMillis / MILLIS_PER_DAY
    }

    private fun toCalendar(): Calendar = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 12) // noon avoids DST midnight boundary drift
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L

        fun today(): StudyDate = fromCalendar(Calendar.getInstance())

        fun fromEpochMillis(millis: Long): StudyDate {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return fromCalendar(cal)
        }

        private fun fromCalendar(cal: Calendar): StudyDate = StudyDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )

        fun parse(iso: String): StudyDate? {
            val parts = iso.trim().split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (y !in 1970..2100 || m !in 1..12 || d !in 1..31) return null
            val cal = Calendar.getInstance().apply {
                isLenient = false
                clear()
                set(Calendar.YEAR, y)
                set(Calendar.MONTH, m - 1)
                set(Calendar.DAY_OF_MONTH, d)
            }
            return runCatching {
                cal.time
                StudyDate(y, m, d)
            }.getOrNull()
        }

        fun daysBetween(start: StudyDate, end: StudyDate): Int =
            ((end.toEpochDay() - start.toEpochDay())).toInt()
    }
}
