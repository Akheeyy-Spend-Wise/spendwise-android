package com.akheeyy.spendwise

import com.akheeyy.spendwise.data.Txn
import com.akheeyy.spendwise.data.TxnType
import com.akheeyy.spendwise.domain.DateRange
import com.akheeyy.spendwise.domain.ReportPeriod
import com.akheeyy.spendwise.domain.Reports
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReportsTest {

    private fun txn(type: TxnType, amount: Long, date: LocalDate, accountId: Long = 1) = Txn(
        type = type.name, amountPaise = amount, accountId = accountId, dateEpochDay = date.toEpochDay()
    )

    @Test fun monthRange() {
        val r = Reports.rangeFor(ReportPeriod.MONTH, LocalDate.of(2026, 2, 10))
        assertEquals(LocalDate.of(2026, 2, 1), r.start)
        assertEquals(LocalDate.of(2026, 2, 28), r.endInclusive)
    }

    @Test fun weekRangeMondayAndSundayStarts() {
        val mon = Reports.rangeFor(ReportPeriod.WEEK, LocalDate.of(2026, 12, 26), firstDayOfWeek = 1)
        assertEquals(LocalDate.of(2026, 12, 21), mon.start)
        assertEquals(LocalDate.of(2026, 12, 27), mon.endInclusive)
        val sun = Reports.rangeFor(ReportPeriod.WEEK, LocalDate.of(2026, 12, 26), firstDayOfWeek = 7)
        assertEquals(LocalDate.of(2026, 12, 20), sun.start)
        assertEquals(LocalDate.of(2026, 12, 26), sun.endInclusive)
    }

    @Test fun yearRangeAndShift() {
        val r = Reports.rangeFor(ReportPeriod.YEAR, LocalDate.of(2026, 6, 15))
        assertEquals(LocalDate.of(2026, 1, 1), r.start)
        assertEquals(LocalDate.of(2026, 12, 31), r.endInclusive)
        assertEquals(LocalDate.of(2027, 6, 15), Reports.shift(ReportPeriod.YEAR, LocalDate.of(2026, 6, 15), 1))
        assertEquals(LocalDate.of(2026, 1, 31), Reports.shift(ReportPeriod.MONTH, LocalDate.of(2026, 2, 28), -1))
    }

    @Test fun incomeExpenseSumsRespectRangeAndType() {
        val txns = listOf(
            txn(TxnType.INCOME, 100_00, LocalDate.of(2026, 12, 1)),
            txn(TxnType.EXPENSE, 30_00, LocalDate.of(2026, 12, 15)),
            txn(TxnType.BILL_PAYMENT, 20_00, LocalDate.of(2026, 12, 20)),
            txn(TxnType.TRANSFER, 50_00, LocalDate.of(2026, 12, 10)),
            txn(TxnType.EXPENSE, 999_00, LocalDate.of(2026, 11, 30))
        )
        val dec = DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        assertEquals(100_00L, Reports.incomeIn(txns, dec))
        assertEquals(50_00L, Reports.expenseIn(txns, dec)) // expense + bill payment, transfer excluded
    }

    @Test fun monthBucketsAreDaily() {
        val buckets = Reports.buckets(emptyList(), Reports.rangeFor(ReportPeriod.MONTH, LocalDate.of(2026, 2, 10)), ReportPeriod.MONTH)
        assertEquals(28, buckets.size)
    }

    @Test fun yearBucketsAreMonthly() {
        val txns = listOf(
            txn(TxnType.EXPENSE, 10_00, LocalDate.of(2026, 3, 5)),
            txn(TxnType.INCOME, 70_00, LocalDate.of(2026, 3, 6))
        )
        val buckets = Reports.buckets(txns, Reports.rangeFor(ReportPeriod.YEAR, LocalDate.of(2026, 6, 1)), ReportPeriod.YEAR)
        assertEquals(12, buckets.size)
        assertEquals(10_00L, buckets[2].expensePaise)
        assertEquals(70_00L, buckets[2].incomePaise)
    }

    @Test fun dateFormats() {
        val d = LocalDate.of(2026, 12, 26)
        assertEquals("26 Dec 2026", Reports.formatDate(d, "DMY_TEXT"))
        assertEquals("26/12/2026", Reports.formatDate(d, "DMY_SLASH"))
        assertEquals("2026-12-26", Reports.formatDate(d, "YMD"))
        assertTrue(Reports.formatDate(d, "unknown").contains("2026"))
    }
}
