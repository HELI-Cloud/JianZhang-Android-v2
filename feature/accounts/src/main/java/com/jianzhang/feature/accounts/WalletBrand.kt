package com.jianzhang.feature.accounts

import androidx.compose.ui.graphics.Color

internal data class WalletBrand(val aliases:List<String>,val mark:String,val color:Color)
internal val walletBrands=listOf(
    WalletBrand(listOf("招商银行","招行"),"招",Color(0xFFBB1637)),
    WalletBrand(listOf("建设银行","建行"),"建",Color(0xFF15519D)),
    WalletBrand(listOf("工商银行","工行"),"工",Color(0xFFAE1934)),
    WalletBrand(listOf("农业银行","农行"),"农",Color(0xFF087665)),
    WalletBrand(listOf("中国银行","中行"),"中",Color(0xFF941836)),
    WalletBrand(listOf("交通银行","交行"),"交",Color(0xFF174087)),
    WalletBrand(listOf("邮储","邮政储蓄"),"邮",Color(0xFF176C47)),
    WalletBrand(listOf("中信银行"),"信",Color(0xFF952A30)),
    WalletBrand(listOf("平安银行"),"平",Color(0xFFAC4F11)),
    WalletBrand(listOf("浦发银行"),"浦",Color(0xFF1C4270)),
    WalletBrand(listOf("兴业银行"),"兴",Color(0xFF3157AB)),
    WalletBrand(listOf("民生银行"),"民",Color(0xFF1A5E75)),
    WalletBrand(listOf("光大银行"),"光",Color(0xFF663B7B)),
    WalletBrand(listOf("广发银行"),"广",Color(0xFF952330)),
    WalletBrand(listOf("支付宝","Alipay"),"支",Color(0xFF1058BD)),
    WalletBrand(listOf("微信","WeChat"),"微",Color(0xFF00764B)),
    WalletBrand(listOf("云闪付"),"云",Color(0xFFA12936))
)
internal fun walletBrand(name:String)=walletBrands.firstOrNull {it.aliases.any {alias->name.contains(alias,true)}}
