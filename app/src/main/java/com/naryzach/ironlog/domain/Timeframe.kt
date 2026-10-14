package com.naryzach.ironlog.domain

import java.time.LocalDate

/** The date ranges history can be narrowed to. */
enum class TimeframePreset(val label: String) {
    ALL("All time"),
    DAYS_7("7 days"),
    DAYS_30("30 days"),
    MONTHS_3("3 months"),
    MONTHS_6("6 months"),
    YEAR_1("1 year"),
    THIS_YEAR("This year"),
    CUSTOM("Custom"),
}

/** A preset, or a custom range ([customStart]..[customEnd], both inclusive) when the preset is [TimeframePreset.CUSTOM]. */
data class Timeframe(
    val preset: TimeframePreset = TimeframePreset.ALL,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
) {
    /** First and last day included (null = no limit on that side). */
    fun range(today: LocalDate): Pair<LocalDate?, LocalDate?> = when (preset) {
        TimeframePreset.ALL -> null to null
        TimeframePreset.DAYS_7 -> today.minusDays(6) to today
        TimeframePreset.DAYS_30 -> today.minusDays(29) to today
        TimeframePreset.MONTHS_3 -> today.minusMonths(3).plusDays(1) to today
        TimeframePreset.MONTHS_6 -> today.minusMonths(6).plusDays(1) to today
        TimeframePreset.YEAR_1 -> today.minusYears(1).plusDays(1) to today
        TimeframePreset.THIS_YEAR -> LocalDate.of(today.year, 1, 1) to today
        TimeframePreset.CUSTOM -> {
            val a = customStart
            val b = customEnd
            // a range picked backwards still means "between these two days"
            if (a != null && b != null && b < a) b to a else a to b
        }
    }

    fun contains(date: LocalDate, today: LocalDate): Boolean {
        val (from, to) = range(today)
        return (from == null || date >= from) && (to == null || date <= to)
    }

    val isAll: Boolean get() = preset == TimeframePreset.ALL
}
