package com.jianzhang.core.common

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

fun calculateCents(source: String): Long {
    val expression = source.trim().replace('×','*').replace('÷','/')
    require(expression.length in 1..100 && expression.matches(Regex("""\d{1,9}(\.\d{1,4})?(\s*[+\-*/]\s*\d{1,9}(\.\d{1,4})?)*""")))
    var total = BigDecimal.ZERO
    var part = BigDecimal.ZERO
    var op = "+"
    for (token in Regex("""\d+(?:\.\d+)?|[+\-*/]""").findAll(expression).map { it.value }) {
        if (!token[0].isDigit()) { op = token; continue }
        val value = token.toBigDecimal()
        when (op) {
            "*" -> part *= value
            "/" -> part = part.divide(value, MathContext.DECIMAL128)
            else -> { total += part; part = if (op == "-") -value else value }
        }
    }
    return (total + part).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        .also { require(it in 1..99999999999L) }
}
