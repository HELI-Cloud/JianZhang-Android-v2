package com.jianzhang.core.data

import com.jianzhang.core.common.calculateCents
import com.jianzhang.core.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FinanceToolsTest {
    private val day = LocalDate.of(2026,12,19)
    @Test fun calculator() {
        assertEquals(1790L, calculateCents("15+12.9-5×2"))
        assertEquals(3200L, calculateCents("128÷4"))
        assertTrue(runCatching { calculateCents("1/0") }.isFailure)
    }
    @Test fun foreign() {
        assertEquals(7225L, convertFx("10","7.225"))
        assertEquals(101L, convertFx("1","1.005"))
    }
    @Test fun due() {
        val r = RecurringRule(1, TxnType.EXPENSE, 100, frequency = RecurrenceFrequency.WEEKLY, startDate = day, nextDate = day)
        assertEquals(2, upcoming(listOf(r,r.copy(enabled=false)),day,day.plusDays(8)).size)
        assertEquals(0, upcoming(listOf(r.copy(endDate=day)),day.plusDays(1),day.plusDays(9)).size)
        assertEquals(50L,spendingPlan(2000,850,150,300,14).daily)
        assertEquals(0L,spendingPlan(100,200,0,0,1).daily)
    }
    @Test fun drafts() {
        val d = parseDrafts("昨天午餐15，收入工资2000；瑞幸12.90", day, emptyList(), 1)
        assertEquals(day.minusDays(1), d.first().date)
        assertEquals(TxnType.INCOME, d[1].type)
        assertEquals(1290L, d.last().amountCents)
        assertTrue(runCatching { parseDrafts("支付 20 30",day,emptyList(),null) }.isFailure)
        assertEquals("12.50",receiptAmount("付款成功 ￥12.50"))
        assertNull(receiptAmount("￥100 ￥200"))
    }
}
