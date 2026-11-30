package com.localstock.app.data

import androidx.room.withTransaction

class RefundRepository(private val db: LocalStockDatabase) {
    suspend fun voidSale(invoiceId: Long, reason: String) {
        require(reason.isNotBlank()) { "A void reason is required." }
        db.withTransaction {
            val invoice = db.commerceDao().invoiceById(invoiceId) ?: error("Invoice not found.")
            check(invoice.status == "COMPLETED") { "Only completed invoices can be voided." }
            val lines = db.commerceDao().linesForInvoice(invoiceId)
            check(lines.isNotEmpty()) { "Invoice has no line items; cannot safely reverse stock." }
            lines.forEach { line ->
                val product = db.productDao().byId(line.productId) ?: error("A sold product is missing; stock was not reversed.")
                check(db.productDao().adjustStock(product.id, line.quantity) == 1) {
                    "Could not restore stock for ${product.name}."
                }
                db.commerceDao().insertMovement(StockMovement(
                    productId = product.id, productNameSnapshot = product.name,
                    quantityDelta = line.quantity, reason = "SALE_VOID",
                    referenceId = invoiceId, note = reason.trim()
                ))
            }
            check(db.commerceDao().updateInvoiceStatus(invoiceId, "VOIDED") == 1) {
                "Invoice status changed during void operation."
            }
        }
    }
}
