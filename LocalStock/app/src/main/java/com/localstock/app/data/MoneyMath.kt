package com.localstock.app.data

import java.math.BigDecimal
import java.math.BigInteger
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

    fun allocateDiscount(totalDiscountPaise: Long, lineGrossPaise: List<Long>): List<Long> {
        require(totalDiscountPaise >= 0) { "Discount cannot be negative." }
        require(lineGrossPaise.isNotEmpty() && lineGrossPaise.all { it >= 0L }) { "Line amounts are invalid." }
        val total = lineGrossPaise.fold(0L) { sum, value -> Math.addExact(sum, value) }
        require(totalDiscountPaise <= total) { "Discount cannot exceed the subtotal." }
        if (total == 0L) return List(lineGrossPaise.size) { 0L }
        val denominator = BigInteger.valueOf(total)
        val bases = ArrayList<Long>(lineGrossPaise.size)
        val remainders = ArrayList<BigInteger>(lineGrossPaise.size)
        lineGrossPaise.forEach { gross ->
            val parts = BigInteger.valueOf(totalDiscountPaise).multiply(BigInteger.valueOf(gross))
                .divideAndRemainder(denominator)
            bases += parts[0].longValueExact()
            remainders += parts[1]
        }
        val remaining = totalDiscountPaise - bases.sum()
        val order = lineGrossPaise.indices.sortedWith(compareByDescending<Int> { remainders[it] }.thenBy { it })
        repeat(remaining.toInt()) { index -> bases[order[index]] = Math.addExact(bases[order[index]], 1L) }
        return bases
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
