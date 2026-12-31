package com.mystock.app

import com.mystock.app.core.CoreMathEngine
import org.junit.Assert.*
import org.junit.Test

class TransferValidationTest {

    @Test
    fun sourceRemainderPreservesSealedBundlesWhenPossible() {
        val multiplier = 12
        val sourceSealed = 3
        val sourceLoose = 5
        val transferBundles = 1
        val transferLoose = 2

        val available = CoreMathEngine.totalUnits(multiplier, sourceSealed, sourceLoose)
        val requested = CoreMathEngine.totalUnits(multiplier, transferBundles, transferLoose)
        val (remainingBundles, remainingLoose) = CoreMathEngine.decomposeUnits(available - requested, multiplier)

        assertEquals(41, available)
        assertEquals(14, requested)
        assertEquals(2, remainingBundles)
        assertEquals(3, remainingLoose)
        assertEquals(27, CoreMathEngine.totalUnits(multiplier, remainingBundles, remainingLoose))
    }

    @Test
    fun zeroOutAndNegativeOverrideRequiresPin() {
        assertEquals(
            CoreMathEngine.TRANSFER_INSUFFICIENT,
            CoreMathEngine.validateTransfer(1, 0, 12, 0, 20, false)
        )
        assertEquals(
            CoreMathEngine.TRANSFER_OK,
            CoreMathEngine.validateTransfer(1, 0, 12, 0, 20, true)
        )
    }

    @Test
    fun unrollConvertsSealedBundlesIntoLooseUnits() {
        val multiplier = 50 // ream of A4 copies
        val sealed = 2
        val loose = 15
        val unrolled = 1
        val nextSealed = sealed - unrolled
        val nextLoose = loose + unrolled * multiplier
        assertEquals(1, nextSealed)
        assertEquals(65, nextLoose)
        assertEquals(115, CoreMathEngine.totalUnits(multiplier, nextSealed, nextLoose))
    }
}
