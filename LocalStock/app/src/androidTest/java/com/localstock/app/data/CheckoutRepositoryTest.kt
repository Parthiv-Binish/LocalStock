package com.localstock.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CheckoutRepositoryTest {
    private lateinit var db: LocalStockDatabase

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LocalStockDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After fun tearDown() { db.close() }

    @Test fun checkoutWritesInvoicePaymentAndStockMovementAtomically() = runBlocking {
        val productId = db.productDao().insert(Product(
            sku = "TEST-1", name = "Test item", purchasePrice = 50.0,
            sellingPrice = 100.0, stockQty = 4, lowStockAt = 1
        ))
        val result = CheckoutRepository(db).checkout(CheckoutInput(
            lines = listOf(CheckoutLineInput(productId, 2)),
            paymentMethod = "CASH",
            taxRateBasisPoints = 1800
        ))
        assertEquals(20000L, result.totalPaise)
        assertEquals(2, db.productDao().byId(productId)?.stockQty)
        assertEquals(1, db.commerceDao().linesForInvoice(result.invoiceId).size)
        assertEquals(1, db.commerceDao().paymentsForInvoice(result.invoiceId).size)
        assertEquals(-2, db.commerceDao().movementsForProduct(productId).firstValue().quantityDelta)
    }

    @Test fun insufficientStockDoesNotCreateInvoiceOrChangeStock() = runBlocking {
        val productId = db.productDao().insert(Product(
            sku = "TEST-2", name = "Limited item", sellingPrice = 10.0, stockQty = 1
        ))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                CheckoutRepository(db).checkout(CheckoutInput(
                    lines = listOf(CheckoutLineInput(productId, 2)),
                    paymentMethod = "UPI"
                ))
            }
        }
        assertEquals(1, db.productDao().byId(productId)?.stockQty)
        assertEquals(null, db.commerceDao().invoiceById(1))
    }

    @Test fun voidRestoresStockAndKeepsInvoiceAudit() = runBlocking {
        val productId = db.productDao().insert(Product(
            sku = "TEST-3", name = "Refund item", sellingPrice = 25.0, stockQty = 3
        ))
        val result = CheckoutRepository(db).checkout(CheckoutInput(
            lines = listOf(CheckoutLineInput(productId, 1)), paymentMethod = "UPI"
        ))
        RefundRepository(db).voidSale(result.invoiceId, "Test cancellation")
        assertEquals(3, db.productDao().byId(productId)?.stockQty)
        assertEquals("VOIDED", db.commerceDao().invoiceById(result.invoiceId)?.status)
    }

    private suspend fun Flow<StockMovement>.firstValue(): StockMovement = kotlinx.coroutines.flow.first(this)
}
