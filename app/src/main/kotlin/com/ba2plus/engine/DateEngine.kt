package com.ba2plus.engine

import java.time.LocalDate
import java.time.DayOfWeek
import kotlin.math.abs

data class CalcDate(val month: Int, val day: Int, val year: Int)

enum class DayCountBasis { ACTUAL, THIRTY_360 }

class DateEngine {

    companion object {
        private const val MIN_YEAR = 1950
        private const val MAX_YEAR = 2099
    }

    /**
     * Validate that a [CalcDate] represents a real calendar date
     * within the supported range 1950-2099.
     */
    fun isValid(date: CalcDate): Boolean {
        if (date.year < MIN_YEAR || date.year > MAX_YEAR) return false
        if (date.month < 1 || date.month > 12) return false
        if (date.day < 1) return false
        return try {
            // LocalDate.of will reject invalid day-of-month (including leap-year logic)
            LocalDate.of(date.year, date.month, date.day)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Compute the number of days between two dates under the given [basis].
     *
     * For [DayCountBasis.ACTUAL]: uses real calendar day count via [LocalDate].
     * For [DayCountBasis.THIRTY_360]: uses the NASD 30/360 convention.
     *
     * The result is signed: positive when [d2] is after [d1].
     *
     * @throws CalcException with [CalculatorError.DOMAIN_ERROR] if either date is invalid.
     */
    fun daysBetween(d1: CalcDate, d2: CalcDate, basis: DayCountBasis): Int {
        validateOrThrow(d1)
        validateOrThrow(d2)

        return when (basis) {
            DayCountBasis.ACTUAL -> actualDaysBetween(d1, d2)
            DayCountBasis.THIRTY_360 -> days30_360(d1, d2)
        }
    }

    /**
     * Add a number of (actual calendar) days to [date] and return the resulting
     * date together with its day of week (1 = Monday .. 7 = Sunday, ISO convention).
     *
     * [days] may be negative.
     *
     * @throws CalcException with [CalculatorError.DOMAIN_ERROR] if the input date is
     *   invalid or the result falls outside the supported range.
     */
    fun addDays(date: CalcDate, days: Int): Pair<CalcDate, Int> {
        validateOrThrow(date)

        val ld = toLocalDate(date).plusDays(days.toLong())

        if (ld.year < MIN_YEAR || ld.year > MAX_YEAR) {
            throw CalcException(CalculatorError.DOMAIN_ERROR)
        }

        val result = fromLocalDate(ld)
        val dow = isoDayOfWeek(ld) // 1=Mon..7=Sun
        return Pair(result, dow)
    }

    // -------- internal helpers --------

    private fun validateOrThrow(date: CalcDate) {
        if (!isValid(date)) throw CalcException(CalculatorError.DOMAIN_ERROR)
    }

    private fun toLocalDate(d: CalcDate): LocalDate = LocalDate.of(d.year, d.month, d.day)

    private fun fromLocalDate(ld: LocalDate): CalcDate = CalcDate(ld.monthValue, ld.dayOfMonth, ld.year)

    /**
     * ISO day-of-week: 1 = Monday .. 7 = Sunday.
     */
    private fun isoDayOfWeek(ld: LocalDate): Int = ld.dayOfWeek.value

    /**
     * Actual (real calendar) day count between two dates.
     */
    private fun actualDaysBetween(d1: CalcDate, d2: CalcDate): Int {
        val ld1 = toLocalDate(d1)
        val ld2 = toLocalDate(d2)
        return (ld2.toEpochDay() - ld1.toEpochDay()).toInt()
    }

    /**
     * NASD 30/360 day count.
     *
     * Rules (US / NASD convention):
     *   1. If D1 == 31, set D1 = 30.
     *   2. If D2 == 31 and D1 (after adjustment) is 30 or 31, set D2 = 30.
     *
     * Day count = 360*(Y2 - Y1) + 30*(M2 - M1) + (D2 - D1)
     */
    private fun days30_360(d1: CalcDate, d2: CalcDate): Int {
        var dd1 = d1.day
        var dd2 = d2.day
        val m1 = d1.month
        val m2 = d2.month
        val y1 = d1.year
        val y2 = d2.year

        // NASD adjustments
        if (dd1 == 31) dd1 = 30
        if (dd2 == 31 && dd1 >= 30) dd2 = 30

        return 360 * (y2 - y1) + 30 * (m2 - m1) + (dd2 - dd1)
    }
}
