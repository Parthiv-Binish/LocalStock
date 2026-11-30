package com.localstock.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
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
    val updatedAt: Long = System.currentTimeMillis()
)
