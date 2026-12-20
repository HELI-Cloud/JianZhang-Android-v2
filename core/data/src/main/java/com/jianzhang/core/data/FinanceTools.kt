package com.jianzhang.core.data

import com.jianzhang.core.common.*
import com.jianzhang.core.model.*
import java.time.LocalDate
import java.math.BigDecimal
import java.math.RoundingMode

data class Upcoming(val date: LocalDate, val rule: RecurringRule)
data class SpendingPlan(val allowed: Long, val daily: Long, val due: Long, val reserved: Long)

fun upcoming(rules: List<RecurringRule>, today: LocalDate, end: LocalDate): List<Upcoming> {
    require(end <= today.plusYears(2))
    return buildList {
        for (rule in rules.filter { it.enabled && it.type == TxnType.EXPENSE }) {
            var date = maxOf(rule.nextDate, rule.startDate)
            if (date < today) date = Dates.firstOccurrenceOnOrAfter(rule.startDate, today,
                rule.frequency.name, rule.intervalCount.coerceAtLeast(1))
            while (date <= end && (rule.endDate == null || !date.isAfter(rule.endDate))) {
                add(Upcoming(date, rule))
                val next = Dates.nextAfter(rule.startDate, date, rule.frequency.name, rule.intervalCount.coerceAtLeast(1))
                if (next <= date) break
                date = next
            }
        }
    }.sortedBy { it.date }
}

fun spendingPlan(budget: Long, spent: Long, due: Long, reserve: Long, remainingDays: Int): SpendingPlan {
    val allowed = budget - spent - due - reserve
    return SpendingPlan(allowed, allowed.coerceAtLeast(0) / remainingDays.coerceAtLeast(1), due, reserve)
}

fun convertFx(amount: String, rate: String): Long {
    require(amount.matches(Regex("""[0-9]{1,9}(\.[0-9]{1,4})?""")) &&
        rate.matches(Regex("""[0-9]{1,6}(\.[0-9]{1,8})?"""))) { "请检查金额和汇率" }
    val cents = amount.toBigDecimal().multiply(rate.toBigDecimal()).movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP).longValueExact()
    require(cents in 1..99999999999L) { "折算金额超出范围" }
    return cents
}

fun parseDrafts(raw: String, date: LocalDate, categories: List<Category>, account: Long?): List<NewTransaction> {
    val parts = raw.trim().split(Regex("""[，,；;。\n]+""")).filter { it.isNotBlank() }
    require(parts.size in 1..50) { "请输入 1 至 50 笔记录" }
    return parts.map { line ->
        val match = Regex("""^\s*([^\d+−\-]{1,40}?)\s*[¥￥]?\s*(\d{1,9}(?:\.\d{1,2})?)\s*(?:块钱|元|块)?\s*$""").matchEntire(line)
            ?: error("每笔使用「说明 金额」格式：$line")
        val desc = match.groupValues[1].trim()
        val amount = requireNotNull(Money.parseToCents(match.groupValues[2]))
        require(desc.isNotBlank() && amount > 0)
        val type = if (Regex("收入|工资|奖金|到账").containsMatchIn(desc)) TxnType.INCOME else TxnType.EXPENSE
        val hint = when {
            Regex("饭|餐|食堂|吃|面条").containsMatchIn(desc) -> "餐饮"
            Regex("公交|地铁|打车|车费").containsMatchIn(desc) -> "交通"
            Regex("瑞幸|咖啡|奶茶").containsMatchIn(desc) -> "饮品"
            else -> desc
        }
        val category = categories.firstOrNull { it.type == type && (it.name == hint || desc.contains(it.name)) }
        NewTransaction(type, amount, category?.id, account, desc, date = if ("昨天" in desc) date.minusDays(1) else date)
    }
}

fun receiptAmount(raw: String): String? {
    val token = Regex("""(?:实付|支付金额|付款金额|¥|￥)\s*[:：]?\s*[¥￥]?\s*(\d{1,9}(?:[.,]\d{3})*(?:\.\d{1,2})?)(?![\d.])""")
    return token.findAll(raw).map { it.groupValues[1].replace(",", "") }.distinct().singleOrNull()
}
