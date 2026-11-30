package com.localstock.app.data

import androidx.room.withTransaction
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CheckoutLineInput(val productId: Long, val quantity: Int)
data class CheckoutInput(
    val lines: List<CheckoutLineInput>,
    val paymentMethod: String,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val discountPaise: Long = 0,
    val taxRateBasisPoints: Int = 0,
    val paymentReference: String? = null
)
data class CheckoutResult(val invoiceId: Long, val invoiceNumber: String, val totalPaise: Long)

class CheckoutRepository(private val db: LocalStockDatabase) {
    suspend fun checkout(input: CheckoutInput): CheckoutResult {
        require(input.lines.isNotEmpty()) { "Add at least one item." }
        require(input.lines.all { it.quantity > 0 }) { "Quantity must be greater than zero." }
        require(input.lines.map { it.productId }.distinct().size == input.lines.size) { "Duplicate cart lines are not allowed." }
        require(input.discountPaise >= 0) { "Discount cannot be negative." }
        require(input.taxRateBasisPoints in 0..10000) { "Tax rate is outside the supported range." }
        require(input.paymentMethod in setOf("CASH", "UPI", "CARD", "OTHER")) { "Unsupported payment method." }

        return db.withTransaction {
            val snapshots = input.lines.map { line ->
                val product = db.productDao().byId(line.productId) ?: error("A product in this bill no longer exists.")
                require(product.stockQty >= line.quantity) { "Insufficient stock for ${product.name}." }
                Triple(line, product, rupeesToPaise(product.sellingPrice) to rupeesToPaise(product.purchasePrice))
            }
            val subtotal = snapshots.sumOf { (line, _, prices) -> Math.multiplyExact(prices.first, line.quantity.toLong()) }
            require(input.discountPaise <= subtotal) { "Discount cannot exceed subtotal." }
            val taxable = subtotal - input.discountPaise
            val tax = BigDecimal.valueOf(taxable).multiply(BigDecimal.valueOf(input.taxRateBasisPoints.toLong()))
                .divide(BigDecimal.valueOf(10000), 0, RoundingMode.HALF_UP).longValueExact()
            val total = Math.addExact(taxable, tax)
            val now = System.currentTimeMillis()
            val dateKey = SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date(now))
            val nextNumber = db.commerceDao().lastInvoiceNumber(dateKey) + 1
            db.commerceDao().saveInvoiceCounter(InvoiceCounter(dateKey, nextNumber))
            val invoiceNumber = "LS-$dateKey-${nextNumber.toString().padStart(4, '0')}"
            val invoiceId = db.commerceDao().insertInvoice(
                Invoice(invoiceNumber = invoiceNumber, createdAt = now,
                    customerName = input.customerName?.trim()?.ifBlank { null },
                    customerPhone = input.customerPhone?.trim()?.ifBlank { null },
                    subtotalPaise = subtotal, discountPaise = input.discountPaise,
                    taxPaise = tax, totalPaise = total, paymentMethod = input.paymentMethod)
            )
            val lineRows = snapshots.map { (line, product, prices) ->
                val gross = Math.multiplyExact(prices.first, line.quantity.toLong())
                val lineDiscount = if (subtotal == 0L) 0L else BigDecimal.valueOf(input.discountPaise)
                    .multiply(BigDecimal.valueOf(gross)).divide(BigDecimal.valueOf(subtotal), 0, RoundingMode.HALF_UP).longValueExact()
                val lineTaxable = gross - lineDiscount
                val lineTax = BigDecimal.valueOf(lineTaxable).multiply(BigDecimal.valueOf(input.taxRateBasisPoints.toLong()))
                    .divide(BigDecimal.valueOf(10000), 0, RoundingMode.HALF_UP).longValueExact()
                InvoiceLine(invoiceId = invoiceId, productId = product.id, productName = product.name,
                    sku = product.sku, barcode = product.barcode, quantity = line.quantity,
                    unitPricePaise = prices.first, unitCostPaise = prices.second,
                    discountPaise = lineDiscount, taxRateBasisPoints = input.taxRateBasisPoints,
                    taxPaise = lineTax, lineTotalPaise = lineTaxable + lineTax)
            }
            db.commerceDao().insertInvoiceLines(lineRows)
            db.commerceDao().insertPayment(Payment(invoiceId = invoiceId, method = input.paymentMethod,
                amountPaise = total, reference = input.paymentReference, paidAt = now))
            snapshots.forEach { (line, product, _) ->
                check(db.productDao().deductStock(product.id, line.quantity, now) == 1) {
                    "Stock changed during checkout. No sale was saved."
                }
                db.commerceDao().insertMovement(StockMovement(productId = product.id,
                    productNameSnapshot = product.name, quantityDelta = -line.quantity,
                    reason = "SALE", referenceId = invoiceId, createdAt = now))
            }
            db.saleDao().insert(Sale(createdAt = now, total = total / 100.0, itemCount = input.lines.sumOf { it.quantity }))
            CheckoutResult(invoiceId, invoiceNumber, total)
        }
    }

    private fun rupeesToPaise(value: Double): Long {
        require(value.isFinite() && value >= 0.0) { "Product prices must be valid non-negative amounts." }
        return BigDecimal.valueOf(value).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }
}
