package com.akheeyy.spendwise

import com.akheeyy.spendwise.domain.DailyLimit
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DailyLimitTest {

    @Test fun paydayClampsToMonthEnd() {
        assertEquals(LocalDate.of(2026, 2, 28), DailyLimit.paydayInMonth(java.time.YearMonth.of(2026, 2), 31))
        assertEquals(LocalDate.of(2024, 2, 29), DailyLimit.paydayInMonth(java.time.YearMonth.of(2024, 2), 31))
        assertEquals(LocalDate.of(2026, 4, 30), DailyLimit.paydayInMonth(java.time.YearMonth.of(2026, 4), 31))
        assertEquals(LocalDate.of(2026, 1, 31), DailyLimit.paydayInMonth(java.time.YearMonth.of(2026, 1), 31))
    }

    @Test fun latestPaydayOnOrBefore() {
        // March 15 with payday=31: Feb's payday clamped to Feb 28 is the latest one before it.
        assertEquals(LocalDate.of(2026, 2, 28), DailyLimit.latestPaydayOnOrBefore(LocalDate.of(2026, 3, 15), 31))
        assertEquals(LocalDate.of(2026, 1, 31), DailyLimit.latestPaydayOnOrBefore(LocalDate.of(2026, 2, 15), 31))
        assertEquals(LocalDate.of(2026, 2, 28), DailyLimit.latestPaydayOnOrBefore(LocalDate.of(2026, 2, 28), 31))
        assertEquals(LocalDate.of(2026, 1, 5), DailyLimit.latestPaydayOnOrBefore(LocalDate.of(2026, 1, 5), 5))
        assertEquals(LocalDate.of(2025, 12, 5), DailyLimit.latestPaydayOnOrBefore(LocalDate.of(2026, 1, 3), 5))
    }

    @Test fun nextPaydays() {
        assertEquals(LocalDate.of(2026, 2, 28), DailyLimit.nextPaydayOnOrAfter(LocalDate.of(2026, 2, 10), 31))
        assertEquals(LocalDate.of(2026, 2, 10), DailyLimit.nextPaydayOnOrAfter(LocalDate.of(2026, 2, 10), 10))
        assertEquals(LocalDate.of(2026, 3, 10), DailyLimit.nextPaydayStrictlyAfter(LocalDate.of(2026, 2, 10), 10))
        assertEquals(LocalDate.of(2026, 3, 31), DailyLimit.nextPaydayStrictlyAfter(LocalDate.of(2026, 2, 28), 31))
    }

    @Test fun daysInclusive() {
        assertEquals(1L, DailyLimit.daysInclusive(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 5)))
        assertEquals(10L, DailyLimit.daysInclusive(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 14)))
        assertEquals(1L, DailyLimit.daysInclusive(LocalDate.of(2026, 1, 14), LocalDate.of(2026, 1, 5)))
    }

    @Test fun advanceMonthlyKeepsAnchor() {
        assertEquals(LocalDate.of(2026, 2, 28), DailyLimit.advanceMonthly(LocalDate.of(2026, 1, 31), 31))
        assertEquals(LocalDate.of(2026, 3, 31), DailyLimit.advanceMonthly(LocalDate.of(2026, 2, 28), 31))
        assertEquals(LocalDate.of(2026, 2, 15), DailyLimit.advanceMonthly(LocalDate.of(2026, 1, 15), 15))
    }

    @Test fun savingsStillToMove() {
        assertEquals(500_00L, DailyLimit.savingsStillToMove(500_00, 0))
        assertEquals(300_00L, DailyLimit.savingsStillToMove(500_00, 200_00))
        assertEquals(0L, DailyLimit.savingsStillToMove(500_00, 700_00))
        assertEquals(0L, DailyLimit.savingsStillToMove(0, 0))
    }

    @Test fun reservedBillsOverdueAndBeforePayday() {
        val today = LocalDate.of(2026, 1, 10) // payday day = 20th
        val bills = listOf(
            LocalDate.of(2026, 1, 1) to 100_00L,   // overdue -> reserved
            LocalDate.of(2026, 1, 15) to 200_00L,  // before payday -> reserved
            LocalDate.of(2026, 1, 20) to 400_00L,  // on payday -> not reserved yet
            LocalDate.of(2026, 2, 5) to 800_00L    // after payday -> not reserved
        )
        assertEquals(300_00L, DailyLimit.reservedBillsPaise(bills, today, 20))
        // On payday itself, bills due that day become overdue/reserved.
        assertEquals(700_00L, DailyLimit.reservedBillsPaise(bills, LocalDate.of(2026, 1, 20), 20))
    }

    @Test fun moneyLeftAndDailyLimit() {
        // ₹31,000 spendable, ₹5,000 savings still to move, ₹1,000 bills -> ₹25,000 left
        val left = DailyLimit.moneyLeftPaise(3_100_000, 500_000, 100_000)
        assertEquals(2_500_000L, left)
        assertEquals(100_000L, DailyLimit.dailyLimitPaise(left, 25)) // ₹1,000/day
        assertEquals(0L, DailyLimit.dailyLimitPaise(-500L, 10))
        assertEquals(0L, DailyLimit.dailyLimitPaise(0L, 10))
        assertEquals(0L, DailyLimit.dailyLimitPaise(100_00, 0))
    }

    @Test fun leftTodayExcludesBillsByConstruction() {
        assertEquals(50_00L, DailyLimit.leftTodayPaise(100_00, 50_00))
        assertEquals(-30_00L, DailyLimit.leftTodayPaise(100_00, 130_00))
    }

    @Test fun parseAndFormatRupees() {
        assertEquals(125050L, DailyLimit.parseRupeesToPaise("1,250.50"))
        assertEquals(10000L, DailyLimit.parseRupeesToPaise("100"))
        assertEquals(10050L, DailyLimit.parseRupeesToPaise("100.5"))
        assertEquals(null, DailyLimit.parseRupeesToPaise("abc"))
        assertEquals(null, DailyLimit.parseRupeesToPaise(""))
        assertEquals("₹1,250.50", DailyLimit.formatPaise(125050))
        assertEquals("₹0", DailyLimit.formatPaise(0))
        assertEquals("-₹500", DailyLimit.formatPaise(-50000))
    }

    @Test fun largeAmounts() {
        val big = 9_000_000_000L // ₹9 crore in paise
        assertEquals(big / 30, DailyLimit.dailyLimitPaise(big, 30))
    }
}
