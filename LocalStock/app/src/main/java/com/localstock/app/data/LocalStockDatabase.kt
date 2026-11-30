package com.localstock.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [Product::class, Sale::class], version = 1, exportSchema = true)
abstract class LocalStockDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
}
