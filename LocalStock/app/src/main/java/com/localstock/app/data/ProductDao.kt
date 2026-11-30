package com.localstock.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE isArchived = 0 ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE isArchived = 0 AND (name LIKE '%' || :query || '%' OR sku LIKE '%' || :query || '%' OR barcode LIKE '%' || :query || '%') ORDER BY name")
    fun search(query: String): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE barcode = :barcode LIMIT 1")
    suspend fun byBarcode(barcode: String): Product?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(product: Product): Long

    @Query("UPDATE products SET stockQty = stockQty - :qty, updatedAt = :now WHERE id = :id AND stockQty >= :qty")
    suspend fun deductStock(id: Long, qty: Int, now: Long = System.currentTimeMillis()): Int

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): Product?

    @Query("UPDATE products SET name=:name, category=:category, purchasePrice=:purchase, sellingPrice=:selling, stockQty=:qty, lowStockAt=:low WHERE id=:id")
    suspend fun updateDetails(id: Long, name: String, category: String, purchase: Double, selling: Double, qty: Int, low: Int)

    @Query("SELECT * FROM products ORDER BY id")
    suspend fun allForExport(): List<Product>

    @Query("UPDATE products SET name=:name, sku=:sku, category=:category, brand=:brand, unit=:unit, barcode=:barcode, purchasePrice=:purchase, sellingPrice=:selling, mrpPrice=:mrp, description=:description, gstRateBasisPoints=:gst, lowStockAt=:low, updatedAt=:now WHERE id=:id")
    suspend fun updateProduct(id: Long, name: String, sku: String, category: String, brand: String, unit: String, barcode: String?, purchase: Double, selling: Double, mrp: Double, description: String, gst: Int, low: Int, now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE products SET stockQty = stockQty + :delta, updatedAt = :now WHERE id = :id AND stockQty + :delta BETWEEN 0 AND 2147483647")
    suspend fun adjustStock(id: Long, delta: Int, now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE products SET isArchived = 1, updatedAt = :now WHERE id = :id")
    suspend fun archive(id: Long, now: Long = System.currentTimeMillis()): Int

    @Query("SELECT * FROM products WHERE barcode = :barcode AND isArchived = 0 LIMIT 1")
    suspend fun activeByBarcode(barcode: String): Product?
}
