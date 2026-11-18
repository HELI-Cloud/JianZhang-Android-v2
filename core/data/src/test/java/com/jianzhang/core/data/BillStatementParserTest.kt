package com.jianzhang.core.data

import com.google.common.truth.Truth.assertThat
import com.jianzhang.core.model.TxnType
import org.junit.Test
import java.nio.charset.Charset

class BillStatementParserTest {
    @Test
    fun `parses alipay csv rows and skips balance rows`() {
        val csv = """
            支付宝交易记录明细查询,,,,,,,,,,,,,,,
            交易号,商家订单号,交易创建时间,付款时间,交易来源地,类型,交易对方,商品名称,收/支,金额（元）,账户,交易状态,服务费（元）,成功订单,备注
            202601010001,order-1,2026-01-01 12:30:00,2026-01-01 12:30:02,中国大陆,消费,便利店,早餐,支出,12.50,余额,交易成功,0,是,早餐
            202601010002,order-2,2026-01-01 13:00:00,2026-01-01 13:00:02,中国大陆,转账,朋友,转账,,20.00,余额,交易成功,0,是,
        """.trimIndent()

        val rows = BillStatementParser.parse(csv, sourceHint = "alipay")

        assertThat(rows).hasSize(1)
        assertThat(rows.single().type).isEqualTo(TxnType.EXPENSE)
        assertThat(rows.single().amountCents).isEqualTo(1_250)
        assertThat(rows.single().merchant).isEqualTo("便利店")
        assertThat(rows.single().accountLabel).isEqualTo("余额")
    }

    @Test
    fun `parses wechat income and quoted commas`() {
        val csv = """
            微信支付账单明细,,,,,,,,,,
            交易时间,交易类型,交易对方,商品,收/支,金额(元),支付方式,当前状态,交易单号,商户单号,备注
            2026-02-03 08:10:00,商户消费,"咖啡店,中心",拿铁,支出,18.00,零钱,支付成功,wx-1,m-1,"早餐,工作日"
            2026-02-03 18:10:00,转账,朋友,还款,收入,50.00,零钱,已收款,wx-2,m-2,
        """.trimIndent()

        val rows = BillStatementParser.parse(csv, sourceHint = "wechat")

        assertThat(rows).hasSize(2)
        assertThat(rows[0].merchant).isEqualTo("咖啡店,中心")
        assertThat(rows[0].note).isEqualTo("早餐,工作日")
        assertThat(rows[1].type).isEqualTo(TxnType.INCOME)
        assertThat(rows[1].amountCents).isEqualTo(5_000)
    }

    @Test
    fun `decodes legacy gb18030 alipay export`() {
        val csv = """
            支付宝交易记录明细查询
            交易号,商家订单号,交易创建时间,付款时间,交易来源地,类型,交易对方,商品名称,收/支,金额（元）,账户,交易状态,服务费（元）,成功订单,备注
            202601010001,order-1,2026-01-01 12:30:00,2026-01-01 12:30:02,中国大陆,消费,便利店,早餐,支出,12.50,余额,交易成功,0,是,早餐
        """.trimIndent()
        val bytes = csv.toByteArray(Charset.forName("GB18030"))

        val rows = BillStatementParser.parse(BillStatementParser.decode(bytes), sourceHint = "alipay")

        assertThat(rows).hasSize(1)
        assertThat(rows.single().amountCents).isEqualTo(1_250)
        assertThat(rows.single().note).isEqualTo("早餐")
    }
}
