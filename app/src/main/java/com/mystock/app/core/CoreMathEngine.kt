package com.mystock.app.core

import java.util.Locale

/**
 * Pure-Kotlin deterministic core math. Mirrors rust-core/src/lib.rs exactly.
 * Used automatically when the native mystock_core .so is unavailable.
 */
object CoreMathEngine {

    const val TRANSFER_OK = 0
    const val TRANSFER_INSUFFICIENT = 1
    const val TRANSFER_INVALID_ARGS = 2

    fun totalUnits(multiplier: Int, sealedBundles: Int, looseUnits: Int): Int {
        if (multiplier < 1 || sealedBundles < 0 || looseUnits < 0) return 0
        val total = sealedBundles.toLong() * multiplier.toLong() + looseUnits.toLong()
        return if (total > Int.MAX_VALUE) Int.MAX_VALUE else total.toInt()
    }

    fun decomposeUnits(totalUnits: Int, multiplier: Int): Pair<Int, Int> {
        if (totalUnits <= 0 || multiplier < 1) return 0 to 0
        return (totalUnits / multiplier) to (totalUnits % multiplier)
    }

    /** Normalizes SKUs/identifiers deterministically across devices. */
    fun normalizeSku(raw: String): String {
        return raw.trim()
            .replace(Regex("\\s+"), " ")
            .uppercase(Locale.ROOT)
    }

    /**
     * Validates EAN-13, EAN-8 and UPC-A check digits. Non-numeric QR payloads
     * used by shopkeepers are accepted when they are short printable strings.
     */
    fun isValidBarcodeChecksum(code: String): Boolean {
        val trimmed = code.trim()
        if (trimmed.isEmpty() || trimmed.length > 64) return false
        if (!trimmed.all { it.isDigit() }) {
            return trimmed.length in 2..64 && trimmed.all { !it.isISOControl() }
        }
        return when (trimmed.length) {
            8, 12, 13 -> {
                val digits = trimmed.map { it - '0' }
                val check = digits.last()
                val body = digits.dropLast(1)
                val sum = body.asReversed().mapIndexed { index, digit ->
                    if (index % 2 == 0) digit * 3 else digit
                }.sum()
                ((10 - (sum % 10)) % 10) == check
            }
            else -> true
        }
    }

    /**
     * Validates stock movement deltas against available stock.
     * Returns TRANSFER_OK / TRANSFER_INSUFFICIENT / TRANSFER_INVALID_ARGS.
     */
    fun validateTransfer(
        availableBundles: Int,
        availableLoose: Int,
        multiplier: Int,
        deltaBundles: Int,
        deltaUnits: Int,
        allowNegative: Boolean
    ): Int {
        if (multiplier < 1 || availableBundles < 0 || availableLoose < 0) return TRANSFER_INVALID_ARGS
        if (deltaBundles == 0 && deltaUnits == 0) return TRANSFER_INVALID_ARGS
        val requested = totalUnits(multiplier, kotlin.math.abs(deltaBundles), kotlin.math.abs(deltaUnits))
        val available = totalUnits(multiplier, availableBundles, availableLoose)
        if (!allowNegative && requested > available) return TRANSFER_INSUFFICIENT
        return TRANSFER_OK
    }

    /** Fast-mover heuristic: at least [threshold] outgoing base units in the window. */
    fun isFastMover(outgoingUnits: Int, threshold: Int = 10): Boolean = outgoingUnits >= threshold

    /** Dead-stock heuristic: days since last outgoing movement. */
    fun isDeadStock(daysSinceLastMove: Int, deadStockDays: Int): Boolean =
        deadStockDays > 0 && daysSinceLastMove >= deadStockDays
}
