package com.akheeyy.spendwise.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Pure domain logic for Spend Wise. All money is whole paise (Long). No Android deps. */
object DailyLimit {

    /** Payday in [month] on [paydayDay], clamped to the month's last day. */
    fun paydayInMonth(month: YearMonth, paydayDay: Int): LocalDate {
        val day = paydayDay.coerceIn(1, month.lengthOfMonth())
        return month.atDay(day)
    }

    fun latestPaydayOnOrBefore(date: LocalDate, paydayDay: Int): LocalDate {
        val thisMonth = paydayInMonth(YearMonth.from(date), paydayDay)
        return if (!thisMonth.isAfter(date)) thisMonth
        else paydayInMonth(YearMonth.from(date).minusMonths(1), paydayDay)
    }

    fun nextPaydayOnOrAfter(date: LocalDate, paydayDay: Int): LocalDate {
        val thisMonth = paydayInMonth(YearMonth.from(date), paydayDay)
        return if (!thisMonth.isBefore(date)) thisMonth
        else paydayInMonth(YearMonth.from(date).plusMonths(1), paydayDay)
    }

    fun nextPaydayStrictlyAfter(date: LocalDate, paydayDay: Int): LocalDate {
        val thisMonth = paydayInMonth(YearMonth.from(date), paydayDay)
        return if (thisMonth.isAfter(date)) thisMonth
        else paydayInMonth(YearMonth.from(date).plusMonths(1), paydayDay)
    }

    /** Days from [from] to [to] inclusive of both ends. */
    fun daysInclusive(from: LocalDate, to: LocalDate): Long {
        val d = ChronoUnit.DAYS.between(from, to) + 1
        return if (d < 1) 1 else d
    }

    /** Next monthly date keeping the anchor day-of-month (31 Jan -> 28 Feb -> 31 Mar). */
    fun advanceMonthly(from: LocalDate, anchorDay: Int): LocalDate {
        val nextMonth = YearMonth.from(from).plusMonths(1)
        return paydayInMonth(nextMonth, anchorDay)
    }

    fun savingsStillToMove(targetPaise: Long, movedNetThisPeriodPaise: Long): Long =
        maxOf(0L, targetPaise - movedNetThisPeriodPaise)

    /**
     * Reserved = unpaid bills overdue (due <= today) plus upcoming dues before the next payday.
     * [bills] is a list of (dueDate, amountPaise) for active unpaid bills.
     */
    fun reservedBillsPaise(
        bills: List<Pair<LocalDate, Long>>,
        today: LocalDate,
        paydayDay: Int
    ): Long {
        val nextPayday = nextPaydayOnOrAfter(today, paydayDay)
        return bills.filter { (due, _) -> !due.isAfter(today) || due.isBefore(nextPayday) }
            .sumOf { it.second }
    }

    fun moneyLeftPaise(
        nonSavingsBalancesPaise: Long,
        savingsStillToMovePaise: Long,
        reservedBillsPaise: Long
    ): Long = nonSavingsBalancesPaise - savingsStillToMovePaise - reservedBillsPaise

    /** Daily limit; 0 when money left is zero or negative. */
    fun dailyLimitPaise(moneyLeftPaise: Long, daysRemainingInclusive: Long): Long {
        if (moneyLeftPaise <= 0L || daysRemainingInclusive <= 0L) return 0L
        return moneyLeftPaise / daysRemainingInclusive
    }

    /** Left today; negative means overspent today. Bill payments are not counted as spent. */
    fun leftTodayPaise(limitPaise: Long, spentTodayNonBillPaise: Long): Long =
        limitPaise - spentTodayNonBillPaise

    // ---- Money formatting / parsing (INR) ----

    private val inFormat: NumberFormat = NumberFormat.getIntegerInstance(Locale("en", "IN"))

    fun formatPaise(paise: Long): String {
        val sign = if (paise < 0) "-" else ""
        val abs = kotlin.math.abs(paise)
        val rupees = abs / 100
        val rem = abs % 100
        val grouped = inFormat.format(rupees)
        return if (rem == 0L) "$sign₹$grouped" else "$sign₹$grouped.${rem.toString().padStart(2, '0')}"
    }

    /** Parse user input like "1,250.50" to paise. Returns null if invalid. */
    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace("₹", "").replace(",", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
            bd.movePointRight(2).longValueExact()
        } catch (e: Exception) {
            null
        }
    }
}
