package com.mystock.app

import com.mystock.app.core.CoreBridge
import com.mystock.app.core.CoreMathEngine
import com.mystock.app.core.MoneyFormatter
import com.mystock.app.core.SecurityUtils
import org.junit.Assert.*
import org.junit.Test

class CoreMathEngineTest {

    @Test
    fun convertsBundlesAndLooseUnits() {
        assertEquals(41, CoreMathEngine.totalUnits(12, 3, 5))
        assertEquals(3 to 5, CoreMathEngine.decomposeUnits(41, 12))
        assertEquals(50, CoreMathEngine.totalUnits(50, 1, 0))
        assertEquals(0, CoreMathEngine.totalUnits(0, 4, 9))
        assertEquals(0, CoreMathEngine.totalUnits(12, -1, 5))
        assertEquals(CoreBridge.totalUnits(12, 3, 5), CoreMathEngine.totalUnits(12, 3, 5))
    }

    @Test
    fun validatesStockTransfers() {
        assertEquals(CoreMathEngine.TRANSFER_OK, CoreMathEngine.validateTransfer(3, 5, 12, 2, 0, false))
        assertEquals(CoreMathEngine.TRANSFER_INSUFFICIENT, CoreMathEngine.validateTransfer(1, 0, 12, 2, 0, false))
        assertEquals(CoreMathEngine.TRANSFER_OK, CoreMathEngine.validateTransfer(1, 0, 12, 2, 0, true))
        assertEquals(CoreMathEngine.TRANSFER_INVALID_ARGS, CoreMathEngine.validateTransfer(3, 5, 12, 0, 0, false))
    }

    @Test
    fun normalizesSkuAndValidatesBarcodes() {
        assertEquals("NCERT MATHS CLASS-10", CoreMathEngine.normalizeSku("  ncert  maths  class-10 "))
        assertTrue(CoreMathEngine.isValidBarcodeChecksum("9788176252271"))
        assertFalse(CoreMathEngine.isValidBarcodeChecksum("9788176252275"))
        assertTrue(CoreMathEngine.isValidBarcodeChecksum("MYSTOCK-QR-42"))
        assertFalse(CoreMathEngine.isValidBarcodeChecksum(""))
    }

    @Test
    fun computesFastMoverAndDeadStock() {
        assertTrue(CoreMathEngine.isFastMover(10))
        assertFalse(CoreMathEngine.isFastMover(9))
        assertTrue(CoreMathEngine.isDeadStock(60, 60))
        assertFalse(CoreMathEngine.isDeadStock(59, 60))
        assertFalse(CoreMathEngine.isDeadStock(100, 0))
    }

    @Test
    fun formatsAndParsesPaiseWithoutRoundingErrors() {
        assertEquals("₹1,234.56", MoneyFormatter.formatPaise(123456))
        assertEquals("₹0.05", MoneyFormatter.formatPaise(5))
        assertEquals("-₹25.00", MoneyFormatter.formatPaise(-2500))
        assertEquals(2500L, MoneyFormatter.parseRupeesToPaise("25.00"))
        assertNull(MoneyFormatter.parseRupeesToPaise("-25.00"))
        assertNull(MoneyFormatter.parseRupeesToPaise("0"))
    }

    @Test
    fun hashesPinWithSalt() {
        val salt = SecurityUtils.generateSalt()
        assertEquals(32, salt.length)
        val hash = SecurityUtils.hashPin("1234", salt)
        assertTrue(SecurityUtils.verifyPin("1234", salt, hash))
        assertFalse(SecurityUtils.verifyPin("9999", salt, hash))
        assertTrue(SecurityUtils.isValidPin("1234"))
        assertFalse(SecurityUtils.isValidPin("123"))
    }
}
