package com.jianzhang.core.data

import com.jianzhang.core.model.TxnType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale

data class ImportedBillRow(
    val date: LocalDate,
    val type: TxnType,
    val amountCents: Long,
    val merchant: String,
    val note: String,
    val accountLabel: String,
    val externalId: String,
    val source: String,
)

data class StatementImportResult(
    val imported: Int,
    val skipped: Int,
    val malformed: Int,
)

object BillStatementParser {
    fun decode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val candidates = listOf(
            StandardCharsets.UTF_8,
            java.nio.charset.Charset.forName("GB18030"),
        )
        candidates.forEach { charset ->
            runCatching {
                val decoder = charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                decoder.decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
            }.onSuccess { return it }
        }
        return String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
    }

    fun parse(raw: String, sourceHint: String? = null): List<ImportedBillRow> {
        val lines = raw.removePrefix("\uFEFF").lineSequence().map { it.trimEnd('\r') }.toList()
        val headerIndex = lines.indexOfFirst { line ->
            val normalized = line.replace(" ", "")
            normalized.contains("收/支") && normalized.contains("金额") ||
                normalized.contains("交易时间") && normalized.contains("金额")
        }
        if (headerIndex < 0) return emptyList()
        val headers = parseCsvLine(lines[headerIndex]).map { it.trim() }
        val source = sourceHint?.lowercase(Locale.ROOT)
            ?: if (headers.any { it.contains("交易创建时间") }) "alipay" else "wechat"
        return lines.drop(headerIndex + 1)
            .filter { it.isNotBlank() && !it.startsWith("合计") }
            .mapNotNull { parseRow(parseCsvLine(it), headers, source) }
    }

    private fun parseRow(fields: List<String>, headers: List<String>, source: String): ImportedBillRow? {
        if (fields.size < headers.size.coerceAtMost(4)) return null
        fun value(vararg names: String): String {
            val index = headers.indexOfFirst { header -> names.any { header == it } }
                .takeIf { it >= 0 }
                ?: headers.indexOfFirst { header -> names.any { header.contains(it) } }
            return fields.getOrNull(index)?.trim().orEmpty()
        }
        val date = parseDate(value("交易时间", "交易创建时间", "付款时间")) ?: return null
        val direction = value("收/支").replace(" ", "")
        val type = when {
            direction.contains("支出") -> TxnType.EXPENSE
            direction.contains("收入") -> TxnType.INCOME
            else -> return null
        }
        val amount = parseAmount(value("金额（元）", "金额(元)", "金额")) ?: return null
        val merchant = value("交易对方", "商家名称").ifBlank { value("商品", "商品名称") }
        val note = value("备注").take(80)
        val account = value("账户", "支付方式")
        val externalId = value("交易号", "交易单号", "商户订单号", "商户单号")
        return ImportedBillRow(date, type, amount, merchant, note, account, externalId, source)
    }

    private fun parseDate(value: String): LocalDate? {
        val candidate = value.trim()
        if (candidate.isBlank()) return null
        val formatters = listOf(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
            DateTimeFormatter.ISO_LOCAL_DATE,
        )
        return formatters.firstNotNullOfOrNull { formatter ->
            runCatching {
                if (formatter == DateTimeFormatter.ISO_LOCAL_DATE) {
                    LocalDate.parse(candidate, formatter)
                } else {
                    LocalDateTime.parse(candidate, formatter).toLocalDate()
                }
            }.getOrNull()
        }
    }

    private fun parseAmount(value: String): Long? {
        val normalized = value.trim()
            .replace(",", "")
            .replace("¥", "")
            .replace("￥", "")
        val decimal = normalized.toBigDecimalOrNull() ?: return null
        return decimal.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
            .takeIf { it > 0L }
    }

    private fun parseCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }
                char == '"' -> quoted = !quoted
                char == ',' && !quoted -> {
                    fields += current.toString()
                    current.clear()
                }
                else -> current.append(char)
            }
            index++
        }
        fields += current.toString()
        return fields
    }
}
