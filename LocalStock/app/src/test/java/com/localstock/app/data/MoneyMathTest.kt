package com.localstock.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MoneyMathTest {
    @Test fun convertsRupeesToPaiseWithoutFloatingPointDrift() {
        assertEquals(10005L, MoneyMath.rupeesToPaise(100.05))
        assertEquals(1L, MoneyMath.rupeesToPaise(0.01))
    }

    @Test fun roundsTaxToNearestPaise() {
        assertEquals(1800L, MoneyMath.taxPaise(10000L, 1800))
        assertEquals(1L, MoneyMath.taxPaise(1L, 5000))
    }

    @Test fun allocatesDiscountExactlyAcrossLines() {
        val allocation = MoneyMath.allocateDiscount(100L, listOf(1000L, 2000L, 3000L))
        assertEquals(100L, allocation.sum())
        assertEquals(listOf(17L, 33L, 50L), allocation)
    }

    @Test fun extractsTaxFromInclusivePrice() {
        assertEquals(1800L, MoneyMath.inclusiveTaxPaise(11800L, 1800))
        assertEquals(0L, MoneyMath.inclusiveTaxPaise(10000L, 0))
    }

    @Test fun convertsPercentageToBasisPoints() {
        assertEquals(1800, MoneyMath.percentToBasisPoints(18.0))
        assertEquals(250, MoneyMath.percentToBasisPoints(2.5))
    }

    @Test fun rejectsNegativeCurrencyAndOutOfRangeTax() {
        assertThrows(IllegalArgumentException::class.java) { MoneyMath.rupeesToPaise(-1.0) }
        assertThrows(IllegalArgumentException::class.java) { MoneyMath.taxPaise(100L, 10001) }
        assertThrows(IllegalArgumentException::class.java) { MoneyMath.percentToBasisPoints(Double.NaN) }
    }
}
