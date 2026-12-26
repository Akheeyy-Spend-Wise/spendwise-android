package com.akheeyy.spendwise.domain

import com.akheeyy.spendwise.data.Txn
import com.akheeyy.spendwise.data.TxnType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class ReportPeriod { DAY, WEEK, MONTH, YEAR, CUSTOM }

data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    fun contains(d: LocalDate): Boolean = !d.isBefore(start) && !d.isAfter(endInclusive)
    val days: Long get() = ChronoUnit.DAYS.between(start, endInclusive) + 1
}

data class ReportBucket(val label: String, val incomePaise: Long, val expensePaise: Long)

/** Pure report/period math. Unit-tested. */
object Reports {

    fun rangeFor(period: ReportPeriod, anchor: LocalDate, firstDayOfWeek: Int = 1): DateRange = when (period) {
        ReportPeriod.DAY -> DateRange(anchor, anchor)
        ReportPeriod.WEEK -> {
            val dow = DayOfWeek.of(firstDayOfWeek.coerceIn(1, 7))
            val start = anchor.with(TemporalAdjusters.previousOrSame(dow))
            DateRange(start, start.plusDays(6))
        }
        ReportPeriod.MONTH -> {
            val ym = YearMonth.from(anchor)
            DateRange(ym.atDay(1), ym.atEndOfMonth())
        }
        ReportPeriod.YEAR -> DateRange(LocalDate.of(anchor.year, 1, 1), LocalDate.of(anchor.year, 12, 31))
        ReportPeriod.CUSTOM -> DateRange(anchor, anchor)
    }

    fun shift(period: ReportPeriod, anchor: LocalDate, steps: Int): LocalDate = when (period) {
        ReportPeriod.DAY -> anchor.plusDays(steps.toLong())
        ReportPeriod.WEEK -> anchor.plusWeeks(steps.toLong())
        ReportPeriod.MONTH -> anchor.plusMonths(steps.toLong())
        ReportPeriod.YEAR -> anchor.plusYears(steps.toLong())
        ReportPeriod.CUSTOM -> anchor
    }

    fun isExpense(t: Txn): Boolean = t.txnType == TxnType.EXPENSE || t.txnType == TxnType.BILL_PAYMENT
    fun isIncome(t: Txn): Boolean = t.txnType == TxnType.INCOME

    fun incomeIn(txns: List<Txn>, range: DateRange): Long =
        txns.filter { isIncome(it) && range.contains(it.date) }.sumOf { it.amountPaise }

    fun expenseIn(txns: List<Txn>, range: DateRange): Long =
        txns.filter { isExpense(it) && range.contains(it.date) }.sumOf { it.amountPaise }

    fun buckets(txns: List<Txn>, range: DateRange, period: ReportPeriod): List<ReportBucket> {
        fun dayBucket(d: LocalDate): ReportBucket {
            val day = txns.filter { it.date == d }
            return ReportBucket(
                label = d.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)),
                incomePaise = day.filter { isIncome(it) }.sumOf { it.amountPaise },
                expensePaise = day.filter { isExpense(it) }.sumOf { it.amountPaise }
            )
        }
        fun monthBucket(ym: YearMonth): ReportBucket {
            val inMonth = txns.filter { YearMonth.from(it.date) == ym }
            return ReportBucket(
                label = ym.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)),
                incomePaise = inMonth.filter { isIncome(it) }.sumOf { it.amountPaise },
                expensePaise = inMonth.filter { isExpense(it) }.sumOf { it.amountPaise }
            )
        }
        return when (period) {
            ReportPeriod.DAY -> listOf(dayBucket(range.start))
            ReportPeriod.WEEK -> (0..6).map { dayBucket(range.start.plusDays(it.toLong())) }
            ReportPeriod.MONTH -> {
                val ym = YearMonth.from(range.start)
                (1..ym.lengthOfMonth()).map { dayBucket(ym.atDay(it)) }
            }
            ReportPeriod.YEAR -> (1..12).map { monthBucket(YearMonth.of(range.start.year, it)) }
            ReportPeriod.CUSTOM -> {
                if (range.days <= 62) {
                    generateSequence(range.start) { it.plusDays(1) }
                        .takeWhile { !it.isAfter(range.endInclusive) }.map { dayBucket(it) }.toList()
                } else {
                    val months = mutableListOf<YearMonth>()
                    var ym = YearMonth.from(range.start)
                    val endYm = YearMonth.from(range.endInclusive)
                    while (!ym.isAfter(endYm)) { months.add(ym); ym = ym.plusMonths(1) }
                    months.map { monthBucket(it) }
                }
            }
        }
    }

    fun monthKey(date: LocalDate): String = "%04d-%02d".format(date.year, date.monthValue)

    /** Settings date formats: DMY_TEXT = 26 Dec 2026, DMY_SLASH = 26/12/2026, YMD = 2026-12-26. */
    fun formatDate(date: LocalDate, key: String): String {
        val pattern = when (key) {
            "DMY_SLASH" -> "dd/MM/yyyy"
            "YMD" -> "yyyy-MM-dd"
            else -> "d MMM yyyy"
        }
        return date.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    }
}
