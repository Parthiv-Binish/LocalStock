package com.localstock.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CommerceDao {
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertInvoice(invoice: Invoice): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertInvoiceLines(lines: List<InvoiceLine>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertPayment(payment: Payment): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertMovement(movement: StockMovement): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertMovements(movements: List<StockMovement>)

    @Query("SELECT * FROM invoices ORDER BY createdAt DESC") fun observeInvoices(): Flow<List<Invoice>>
    @Query("SELECT * FROM invoices WHERE id = :id LIMIT 1") suspend fun invoiceById(id: Long): Invoice?
    @Query("UPDATE invoices SET status = :status WHERE id = :id AND status = 'COMPLETED'") suspend fun updateInvoiceStatus(id: Long, status: String): Int
    @Query("SELECT * FROM invoice_lines WHERE invoiceId = :invoiceId ORDER BY id") suspend fun linesForInvoice(invoiceId: Long): List<InvoiceLine>
    @Query("SELECT * FROM payments WHERE invoiceId = :invoiceId ORDER BY paidAt") suspend fun paymentsForInvoice(invoiceId: Long): List<Payment>
    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY createdAt DESC") fun movementsForProduct(productId: Long): Flow<List<StockMovement>>
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE") fun observeCustomers(): Flow<List<Customer>>
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertCustomer(customer: Customer): Long
    @Query("SELECT * FROM customers WHERE phone = :phone LIMIT 1") suspend fun customerByPhone(phone: String): Customer?
    @Query("UPDATE customers SET name = :name WHERE id = :id") suspend fun updateCustomerName(id: Long, name: String)
    @Query("SELECT * FROM app_settings ORDER BY key") suspend fun allSettings(): List<AppSetting>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSetting(setting: AppSetting)
    @Query("SELECT value FROM app_settings WHERE key = :key LIMIT 1") suspend fun setting(key: String): String?
    @Query("SELECT COALESCE(MAX(lastNumber), 0) FROM invoice_counters WHERE dateKey = :dateKey") suspend fun lastInvoiceNumber(dateKey: String): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveInvoiceCounter(counter: InvoiceCounter)
    @Query("SELECT COALESCE(SUM(totalPaise), 0) FROM invoices WHERE status = 'COMPLETED' AND createdAt >= :from AND createdAt < :until") suspend fun salesTotalBetween(from: Long, until: Long): Long
    @Query("SELECT COUNT(*) FROM invoices WHERE status = 'COMPLETED' AND createdAt >= :from AND createdAt < :until") suspend fun salesCountBetween(from: Long, until: Long): Int
    @Query("SELECT paymentMethod, SUM(totalPaise) AS totalPaise, COUNT(*) AS billCount FROM invoices WHERE status = 'COMPLETED' AND createdAt >= :from AND createdAt < :until GROUP BY paymentMethod ORDER BY totalPaise DESC")
    suspend fun paymentSummary(from: Long, until: Long): List<PaymentSummary>
    @Query("SELECT l.productName AS productName, SUM(l.quantity) AS quantitySold, SUM(l.unitPricePaise * l.quantity - l.discountPaise - CASE WHEN i.taxInclusive = 1 THEN l.taxPaise ELSE 0 END) AS revenuePaise, SUM(l.unitCostPaise * l.quantity) AS costPaise FROM invoice_lines l INNER JOIN invoices i ON i.id = l.invoiceId WHERE i.status = 'COMPLETED' AND i.createdAt >= :from AND i.createdAt < :until GROUP BY l.productId, l.productName ORDER BY revenuePaise DESC LIMIT 10")
    suspend fun topProducts(from: Long, until: Long): List<ProductSalesSummary>
}
