package com.localstock.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        Product::class, Sale::class, Invoice::class, InvoiceLine::class,
        Payment::class, StockMovement::class, Customer::class, AppSetting::class,
        InvoiceCounter::class
    ],
    version = 2,
    exportSchema = true
)
abstract class LocalStockDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun commerceDao(): CommerceDao
}
