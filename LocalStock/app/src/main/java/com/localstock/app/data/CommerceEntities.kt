package com.localstock.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "invoices", indices = [Index(value = ["invoiceNumber"], unique = true), Index("createdAt")])
data class Invoice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val createdAt: Long = System.currentTimeMillis(),
    val customerName: String? = null,
    val customerPhone: String? = null,
    val subtotalPaise: Long,
    val discountPaise: Long = 0,
    val taxPaise: Long = 0,
    @ColumnInfo(defaultValue = "0") val taxInclusive: Boolean = false,
    val totalPaise: Long,
    val paymentMethod: String,
    val status: String = "COMPLETED",
    val notes: String? = null
)

@Entity(tableName = "invoice_lines", indices = [Index("invoiceId"), Index("productId")])
data class InvoiceLine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val productId: Long,
    val productName: String,
    val sku: String,
    val barcode: String?,
    val quantity: Int,
    val unitPricePaise: Long,
    val unitCostPaise: Long,
    val discountPaise: Long = 0,
    val taxRateBasisPoints: Int = 0,
    val taxPaise: Long = 0,
    val lineTotalPaise: Long
)

@Entity(tableName = "payments", indices = [Index("invoiceId")])
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val method: String,
    val amountPaise: Long,
    val reference: String? = null,
    val paidAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "stock_movements", indices = [Index("productId"), Index("createdAt")])
data class StockMovement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productNameSnapshot: String,
    val quantityDelta: Int,
    val reason: String,
    val referenceId: Long? = null,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "customers", indices = [Index(value = ["phone"], unique = true)])
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String? = null,
    val email: String? = null,
    val address: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSetting(@PrimaryKey val key: String, val value: String)

@Entity(tableName = "invoice_counters")
data class InvoiceCounter(@PrimaryKey val dateKey: String, val lastNumber: Int)

data class PaymentSummary(
    val paymentMethod: String,
    val totalPaise: Long,
    val billCount: Int
)

data class ProductSalesSummary(
    val productName: String,
    val quantitySold: Long,
    val revenuePaise: Long,
    val costPaise: Long
)
