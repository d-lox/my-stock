package com.mystock.app.core

/**
 * JNI bridge to the native Rust crate `mystock_core`.
 * Never call external methods without checking [available] first: on CI runners
 * without the Android NDK/Rust toolchain the .so is absent and the Kotlin
 * fallback in [CoreBridge] takes over transparently.
 */
object NativeCore {
    val available: Boolean = runCatching {
        System.loadLibrary("mystock_core")
        true
    }.getOrDefault(false)

    external fun nativeTotalUnits(multiplier: Int, sealedBundles: Int, looseUnits: Int): Int
    external fun nativeDecomposeTotal(totalUnits: Int, multiplier: Int): IntArray
    external fun nativeNormalizeSku(raw: String): String
    external fun nativeChecksumValid(code: String): Boolean
    external fun nativeValidateTransfer(
        availableBundles: Int,
        availableLoose: Int,
        multiplier: Int,
        deltaBundles: Int,
        deltaUnits: Int,
        allowNegative: Boolean
    ): Int
}
