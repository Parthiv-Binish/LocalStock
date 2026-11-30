package com.localstock.app.data

import java.math.BigDecimal
import java.math.RoundingMode

object MoneyMath {
    fun rupeesToPaise(amount: Double): Long {
        require(amount.isFinite() && amount >= 0.0) { "Amount must be a valid non-negative number." }
        return BigDecimal.valueOf(amount).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    fun taxPaise(taxablePaise: Long, rateBasisPoints: Int): Long {
        require(taxablePaise >= 0) { "Taxable amount cannot be negative." }
        require(rateBasisPoints in 0..10000) { "Tax rate must be between 0% and 100%." }
        return BigDecimal.valueOf(taxablePaise).multiply(BigDecimal.valueOf(rateBasisPoints.toLong()))
            .divide(BigDecimal.valueOf(10000), 0, RoundingMode.HALF_UP).longValueExact()
    }

    fun inclusiveTaxPaise(grossPaise: Long, rateBasisPoints: Int): Long {
        require(grossPaise >= 0) { "Gross amount cannot be negative." }
        require(rateBasisPoints in 0..10000) { "Tax rate must be between 0% and 100%." }
        if (rateBasisPoints == 0) return 0
        return BigDecimal.valueOf(grossPaise).multiply(BigDecimal.valueOf(rateBasisPoints.toLong()))
            .divide(BigDecimal.valueOf(10000L + rateBasisPoints), 0, RoundingMode.HALF_UP).longValueExact()
    }

    fun percentToBasisPoints(percent: Double): Int {
        require(percent.isFinite() && percent in 0.0..100.0) { "Percentage must be between 0 and 100." }
        return BigDecimal.valueOf(percent).movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact()
    }
}
