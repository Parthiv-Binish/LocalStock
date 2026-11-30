package com.localstock.app.data

import androidx.room.withTransaction

class InventoryRepository(private val db: LocalStockDatabase) {
    suspend fun createProduct(product: Product): Long {
        require(product.name.isNotBlank()) { "Product name is required." }
        require(product.sku.isNotBlank()) { "SKU is required." }
        require(product.purchasePrice.isFinite() && product.purchasePrice >= 0.0) { "Purchase price must be zero or more." }
        require(product.sellingPrice.isFinite() && product.sellingPrice >= 0.0) { "Selling price must be zero or more." }
        require(product.mrpPrice.isFinite() && product.mrpPrice >= 0.0) { "MRP must be zero or more." }
        require(product.stockQty >= 0 && product.lowStockAt >= 0) { "Stock and low-stock threshold cannot be negative." }
        require(product.gstRateBasisPoints in 0..10000) { "GST rate is invalid." }
        return db.withTransaction {
            val id = db.productDao().insert(product.copy(
                barcode = product.barcode?.trim()?.ifBlank { null },
                sku = product.sku.trim(), name = product.name.trim()
            ))
            if (product.stockQty > 0) {
                db.commerceDao().insertMovement(StockMovement(
                    productId = id, productNameSnapshot = product.name.trim(),
                    quantityDelta = product.stockQty, reason = "OPENING_STOCK"
                ))
            }
            id
        }
    }

    suspend fun adjustStock(productId: Long, delta: Int, reason: String, note: String? = null) {
        require(delta != 0) { "Enter a non-zero stock adjustment." }
        require(reason in setOf("PURCHASE", "DAMAGE", "CORRECTION", "RETURN", "OTHER")) { "Invalid stock adjustment reason." }
        db.withTransaction {
            val product = db.productDao().byId(productId) ?: error("Product not found.")
            check(db.productDao().adjustStock(productId, delta) == 1) {
                "Adjustment would make stock negative."
            }
            db.commerceDao().insertMovement(StockMovement(
                productId = productId, productNameSnapshot = product.name,
                quantityDelta = delta, reason = reason, note = note?.trim()?.ifBlank { null }
            ))
        }
    }

    suspend fun archiveProduct(productId: Long) {
        check(db.productDao().archive(productId) == 1) { "Product could not be archived." }
    }
}
