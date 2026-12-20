package com.jianzhang.core.data

import java.io.InputStream
import java.io.OutputStream

internal const val MAX_LOCAL_FONT_BYTES = 24 * 1024 * 1024
private const val SFNT_HEADER_SIZE = 12

/** Bounded streaming copy. The platform font parser handles deeper format validation. */
internal fun copySfntFont(
    input: InputStream,
    output: OutputStream,
    maxBytes: Int = MAX_LOCAL_FONT_BYTES,
    checkpoint: () -> Unit = {},
) {
    val header = ByteArray(SFNT_HEADER_SIZE)
    var offset = 0
    while (offset < header.size) {
        checkpoint()
        val count = input.read(header, offset, header.size - offset)
        if (count <= 0) throw IllegalArgumentException("字体文件不完整。")
        offset += count
    }
    val magic = header.copyOfRange(0, 4)
    // The container signature, not the provider's MIME or extension, determines the format.
    val supported = magic.contentEquals(byteArrayOf(0, 1, 0, 0)) ||
        magic.contentEquals("true".toByteArray(Charsets.US_ASCII)) ||
        magic.contentEquals("OTTO".toByteArray(Charsets.US_ASCII))
    require(supported) { "请选择单字体 TTF 或 OTF 文件。" }
    require(maxBytes >= header.size) { "字体文件超过大小限制。" }
    val tableCount = (header[4].toInt() and 255) * 256 + (header[5].toInt() and 255)
    require(tableCount in 1..4096) { "字体文件不完整或已损坏。" }

    output.write(header)
    var written = header.size
    val buffer = ByteArray(64 * 1024)
    while (true) {
        checkpoint()
        val count = input.read(buffer)
        if (count == -1) break
        require(count in 1..(maxBytes - written)) { "字体文件超过大小限制（24 MiB）。" }
        output.write(buffer, 0, count)
        written += count
    }
    require(written > header.size + tableCount * 16) { "字体文件不完整或已损坏。" }
}
