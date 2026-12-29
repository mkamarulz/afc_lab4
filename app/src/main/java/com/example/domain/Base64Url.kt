package com.example.domain

/**
 * Pure-Kotlin RFC 4648 Base64 and Base64URL codec compatible with Android API 24+
 * and standalone JVM unit tests without requiring java.util.Base64 (API 26+).
 */
object Base64Url {
    private const val STD_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private const val URL_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private val STD_DECODE = IntArray(128) { -1 }.apply {
        for (i in STD_ALPHABET.indices) this[STD_ALPHABET[i].code] = i
    }
    private val URL_DECODE = IntArray(128) { -1 }.apply {
        for (i in URL_ALPHABET.indices) this[URL_ALPHABET[i].code] = i
        // Tolerate standard + and / when decoding user-pasted data
        this['+'.code] = 62
        this['/'.code] = 63
    }

    fun encodeUrlNoPadding(bytes: ByteArray): String = encodeInternal(bytes, URL_ALPHABET, pad = false)

    fun encodeStandard(bytes: ByteArray): String = encodeInternal(bytes, STD_ALPHABET, pad = true)

    fun decodeUrl(input: String): ByteArray {
        val cleaned = input.filterNot { it.isWhitespace() }.trimEnd('=')
        return decodeInternal(cleaned, URL_DECODE)
    }

    fun decodeStandard(input: String): ByteArray {
        val cleaned = input.filterNot { it.isWhitespace() }.trimEnd('=')
        return decodeInternal(cleaned, STD_DECODE)
    }

    private fun encodeInternal(bytes: ByteArray, alphabet: String, pad: Boolean): String {
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(alphabet[(triple shr 18) and 0x3F])
            out.append(alphabet[(triple shr 12) and 0x3F])
            if (i + 1 < bytes.size) {
                out.append(alphabet[(triple shr 6) and 0x3F])
            } else if (pad) {
                out.append('=')
            }
            if (i + 2 < bytes.size) {
                out.append(alphabet[triple and 0x3F])
            } else if (pad) {
                out.append('=')
            }
            i += 3
        }
        return out.toString()
    }

    private fun decodeInternal(cleaned: String, table: IntArray): ByteArray {
        if (cleaned.isEmpty()) return ByteArray(0)
        if (cleaned.length % 4 == 1) {
            throw IllegalArgumentException("Invalid Base64 length.")
        }

        val out = ByteArray((cleaned.length * 3) / 4)
        var outIdx = 0
        var i = 0
        while (i < cleaned.length) {
            val c0 = decodeChar(cleaned[i], table)
            val c1 = decodeChar(cleaned[i + 1], table)
            val hasC2 = i + 2 < cleaned.length
            val hasC3 = i + 3 < cleaned.length
            val c2 = if (hasC2) decodeChar(cleaned[i + 2], table) else 0
            val c3 = if (hasC3) decodeChar(cleaned[i + 3], table) else 0

            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            out[outIdx++] = ((triple shr 16) and 0xFF).toByte()
            if (hasC2) out[outIdx++] = ((triple shr 8) and 0xFF).toByte()
            if (hasC3) out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        return if (outIdx == out.size) out else out.copyOf(outIdx)
    }

    private fun decodeChar(ch: Char, table: IntArray): Int {
        val code = ch.code
        val value = if (code < table.size) table[code] else -1
        if (value < 0) throw IllegalArgumentException("Invalid Base64 character: $ch")
        return value
    }
}
