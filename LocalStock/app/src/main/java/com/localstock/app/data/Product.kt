package com.localstock.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "products", indices = [Index(value = ["sku"], unique = true), Index(value = ["barcode"], unique = true)])
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val barcode: String? = null,
    val sku: String,
    val name: String,
    val category: String = "",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double,
    val stockQty: Int,
    val lowStockAt: Int = 5,
    val updatedAt: Long = System.currentTimeMillis(),
    val brand: String = "",
    val unit: String = "pcs",
    val mrpPrice: Double = 0.0,
    val description: String = "",
    val gstRateBasisPoints: Int = 0,
    val isArchived: Boolean = false
)
