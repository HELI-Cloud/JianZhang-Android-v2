package com.jianzhang.app

import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.math.RoundingMode
import org.json.JSONArray

internal data class FxQuote(val rate:String,val date:LocalDate)

internal fun parseQuote(code:String,body:String):FxQuote {
    val row=JSONArray(body).getJSONObject(0)
    require(row.getString("base")==code && row.getString("quote")=="CNY")
    val rate=row.getString("rate").toBigDecimal().setScale(8,RoundingMode.HALF_UP).stripTrailingZeros()
    require(rate.signum()>0 && rate<1000000.toBigDecimal())
    return FxQuote(rate.toPlainString(),LocalDate.parse(row.getString("date")))
}

internal fun latestQuote(code:String):FxQuote {
    require(code.matches(Regex("[A-Z]{3}")))
    if(code=="CNY") return FxQuote("1",LocalDate.now())
    val conn=URL("https://api.frankfurter.dev/v2/rates?base=$code&quotes=CNY").openConnection() as HttpURLConnection
    try {
        conn.connectTimeout=8000;conn.readTimeout=8000
        conn.instanceFollowRedirects=false
        require(conn.responseCode==200)
        val json=conn.inputStream.bufferedReader().use { reader->
            buildString {
                while(length<8192) {
                    val next=reader.read()
                    if(next<0) break
                    append(next.toChar())
                }
            }
        }
        return parseQuote(code,json)
    } finally {conn.disconnect()}
}
