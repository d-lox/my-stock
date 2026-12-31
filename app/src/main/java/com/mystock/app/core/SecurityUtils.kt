package com.mystock.app.core

import java.security.MessageDigest
import java.security.SecureRandom
import java.text.NumberFormat
import java.util.Locale

object SecurityUtils {
    private val hex = "0123456789abcdef".toCharArray()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8)).toHex()
    }

    fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
        val actual = hashPin(pin, salt).toByteArray(Charsets.UTF_8)
        val expected = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    fun isValidPin(pin: String): Boolean = pin.length in 4..6 && pin.all { it.isDigit() }

    private fun ByteArray.toHex(): String = buildString(size * 2) {
        for (byte in this@toHex) {
            val value = byte.toInt() and 0xff
            append(hex[value ushr 4])
            append(hex[value and 0x0f])
        }
    }
}

object MoneyFormatter {
    /** Formats integer paise into Indian Rupee notation without floating-point drift. */
    fun formatPaise(paise: Long): String {
        val negative = paise < 0
        val abs = kotlin.math.abs(paise)
        val rupees = abs / 100
        val remainder = abs % 100
        val grouped = NumberFormat.getIntegerInstance(Locale("en", "IN")).format(rupees)
        return (if (negative) "-₹" else "₹") + grouped + "." + String.format(Locale.ROOT, "%02d", remainder)
    }

    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split(".")
        if (parts.size > 2) return null
        val rupees = parts[0].toLongOrNull() ?: return null
        val paise = if (parts.size == 2) {
            if (parts[1].length > 2) return null
            parts[1].padEnd(2, '0').toLongOrNull() ?: return null
        } else 0L
        val total = rupees * 100 + paise
        return if (total > 0) total else null
    }
}
