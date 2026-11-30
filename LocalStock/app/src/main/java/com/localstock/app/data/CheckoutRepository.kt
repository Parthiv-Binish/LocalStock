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
    val taxInclusive: Boolean = false,
    val paymentReference: String? = null
)
data class CheckoutResult(val invoiceId: Long, val invoiceNumber: String, val totalPaise: Long)

private data class PreparedCheckoutLine(
    val input: CheckoutLineInput,
    val product: Product,
    val unitPricePaise: Long,
    val unitCostPaise: Long,
    val discountPaise: Long,
    val effectiveTaxRateBasisPoints: Int,
    val taxPaise: Long,
    val lineTotalPaise: Long
)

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
                require(!product.isArchived) { "Archived products cannot be sold." }
                require(product.stockQty >= line.quantity) { "Insufficient stock for ${product.name}." }
                Triple(line, product, MoneyMath.rupeesToPaise(product.sellingPrice) to MoneyMath.rupeesToPaise(product.purchasePrice))
            }
            val subtotal = snapshots.sumOf { (line, _, prices) -> Math.multiplyExact(prices.first, line.quantity.toLong()) }
            require(input.discountPaise <= subtotal) { "Discount cannot exceed subtotal." }
            val taxable = subtotal - input.discountPaise
            val prepared = snapshots.map { (line, product, prices) ->
                val gross = Math.multiplyExact(prices.first, line.quantity.toLong())
                val lineDiscount = if (subtotal == 0L) 0L else BigDecimal.valueOf(input.discountPaise)
                    .multiply(BigDecimal.valueOf(gross)).divide(BigDecimal.valueOf(subtotal), 0, RoundingMode.HALF_UP).longValueExact()
                val lineTaxable = gross - lineDiscount
                // A non-zero product GST rate takes precedence; zero uses the bill's configured default.
                val effectiveRate = product.gstRateBasisPoints.takeIf { it > 0 } ?: input.taxRateBasisPoints
                val lineTax = if (input.taxInclusive) MoneyMath.inclusiveTaxPaise(lineTaxable, effectiveRate)
                    else MoneyMath.taxPaise(lineTaxable, effectiveRate)
                PreparedCheckoutLine(
                    input = line, product = product, unitPricePaise = prices.first,
                    unitCostPaise = prices.second, discountPaise = lineDiscount,
                    effectiveTaxRateBasisPoints = effectiveRate, taxPaise = lineTax,
                    lineTotalPaise = if (input.taxInclusive) lineTaxable else Math.addExact(lineTaxable, lineTax)
                )
            }
            val tax = prepared.sumOf { it.taxPaise }
            val total = if (input.taxInclusive) taxable else Math.addExact(taxable, tax)
            val now = System.currentTimeMillis()
            val dateKey = SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date(now))
            val nextNumber = db.commerceDao().lastInvoiceNumber(dateKey) + 1
            db.commerceDao().saveInvoiceCounter(InvoiceCounter(dateKey, nextNumber))
            val configuredPrefix = db.commerceDao().setting("invoice_prefix")?.trim()?.take(8)
            val prefix = configuredPrefix?.takeIf { it.matches(Regex("[A-Za-z0-9-]+")) } ?: "LS"
            val invoiceNumber = "$prefix-$dateKey-${nextNumber.toString().padStart(4, '0')}"
            val normalizedCustomerName = input.customerName?.trim()?.ifBlank { null }
            val normalizedCustomerPhone = input.customerPhone?.trim()?.ifBlank { null }
            if (normalizedCustomerName != null || normalizedCustomerPhone != null) {
                val existingCustomer = normalizedCustomerPhone?.let { db.commerceDao().customerByPhone(it) }
                if (existingCustomer != null) {
                    if (normalizedCustomerName != null) db.commerceDao().updateCustomerName(existingCustomer.id, normalizedCustomerName)
                } else {
                    db.commerceDao().insertCustomer(Customer(name = normalizedCustomerName ?: "Customer", phone = normalizedCustomerPhone))
                }
            }
            val invoiceId = db.commerceDao().insertInvoice(
                Invoice(invoiceNumber = invoiceNumber, createdAt = now,
                    customerName = normalizedCustomerName,
                    customerPhone = normalizedCustomerPhone,
                    subtotalPaise = subtotal, discountPaise = input.discountPaise,
                    taxPaise = tax, taxInclusive = input.taxInclusive,
                    totalPaise = total, paymentMethod = input.paymentMethod)
            )
            val lineRows = prepared.map { item ->
                InvoiceLine(invoiceId = invoiceId, productId = item.product.id,
                    productName = item.product.name, sku = item.product.sku, barcode = item.product.barcode,
                    quantity = item.input.quantity, unitPricePaise = item.unitPricePaise,
                    unitCostPaise = item.unitCostPaise, discountPaise = item.discountPaise,
                    taxRateBasisPoints = item.effectiveTaxRateBasisPoints, taxPaise = item.taxPaise,
                    lineTotalPaise = item.lineTotalPaise)
            }
            db.commerceDao().insertInvoiceLines(lineRows)
            db.commerceDao().insertPayment(Payment(invoiceId = invoiceId, method = input.paymentMethod,
                amountPaise = total, reference = input.paymentReference, paidAt = now))
            prepared.forEach { item ->
                check(db.productDao().deductStock(item.product.id, item.input.quantity, now) == 1) {
                    "Stock changed during checkout. No sale was saved."
                }
                db.commerceDao().insertMovement(StockMovement(productId = item.product.id,
                    productNameSnapshot = item.product.name, quantityDelta = -item.input.quantity,
                    reason = "SALE", referenceId = invoiceId, createdAt = now))
            }
            db.saleDao().insert(Sale(createdAt = now, total = total / 100.0, itemCount = input.lines.sumOf { it.quantity }))
            CheckoutResult(invoiceId, invoiceNumber, total)
        }
    }
}
