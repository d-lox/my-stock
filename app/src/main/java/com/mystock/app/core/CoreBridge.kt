package com.mystock.app.core

/** Deterministic math facade: native Rust when present, pure Kotlin otherwise. */
object CoreBridge {
    const val TRANSFER_OK = CoreMathEngine.TRANSFER_OK
    const val TRANSFER_INSUFFICIENT = CoreMathEngine.TRANSFER_INSUFFICIENT
    const val TRANSFER_INVALID_ARGS = CoreMathEngine.TRANSFER_INVALID_ARGS

    val engineLabel: String
        get() = if (NativeCore.available) "Rust (mystock_core)" else "Kotlin fallback (CoreMathEngine)"

    fun totalUnits(multiplier: Int, sealedBundles: Int, looseUnits: Int): Int =
        if (NativeCore.available) {
            NativeCore.nativeTotalUnits(multiplier, sealedBundles, looseUnits)
        } else {
            CoreMathEngine.totalUnits(multiplier, sealedBundles, looseUnits)
        }

    fun decomposeUnits(totalUnits: Int, multiplier: Int): Pair<Int, Int> =
        if (NativeCore.available) {
            val result = NativeCore.nativeDecomposeTotal(totalUnits, multiplier)
            result[0] to result[1]
        } else {
            CoreMathEngine.decomposeUnits(totalUnits, multiplier)
        }

    fun normalizeSku(raw: String): String =
        if (NativeCore.available) NativeCore.nativeNormalizeSku(raw) else CoreMathEngine.normalizeSku(raw)

    fun isValidBarcodeChecksum(code: String): Boolean =
        if (NativeCore.available) NativeCore.nativeChecksumValid(code) else CoreMathEngine.isValidBarcodeChecksum(code)

    fun validateTransfer(
        availableBundles: Int,
        availableLoose: Int,
        multiplier: Int,
        deltaBundles: Int,
        deltaUnits: Int,
        allowNegative: Boolean
    ): Int =
        if (NativeCore.available) {
            NativeCore.nativeValidateTransfer(
                availableBundles, availableLoose, multiplier, deltaBundles, deltaUnits, allowNegative
            )
        } else {
            CoreMathEngine.validateTransfer(
                availableBundles, availableLoose, multiplier, deltaBundles, deltaUnits, allowNegative
            )
        }

    fun isFastMover(outgoingUnits: Int, threshold: Int = 10): Boolean =
        CoreMathEngine.isFastMover(outgoingUnits, threshold)

    fun isDeadStock(daysSinceLastMove: Int, deadStockDays: Int): Boolean =
        CoreMathEngine.isDeadStock(daysSinceLastMove, deadStockDays)
}
