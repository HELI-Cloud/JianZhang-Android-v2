package com.jianzhang.core.common

import java.net.URI

object ChatEndpoint {
    fun normalize(raw: String): String {
        val value = raw.trim()
        val uri = runCatching { URI(value) }.getOrNull()
        require(uri != null && !uri.host.isNullOrBlank() && uri.port in -1..65535 && uri.port != 0) {
            "小简接口地址或端口无效"
        }
        require(uri.scheme.equals("https",true)) { "请使用 HTTPS 地址保护 API Key 和对话" }
        require(uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null) {
            "接口地址不能包含账号、查询参数或片段，密钥请单独填写"
        }
        val base=value.trimEnd('/')
        return if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
    }
}
