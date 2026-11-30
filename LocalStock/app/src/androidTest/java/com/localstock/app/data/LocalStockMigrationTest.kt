package com.localstock.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalStockMigrationTest {
    @Test fun upgradesV1DatabaseAndPreservesExistingProducts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration-test.db")
        file.parentFile?.mkdirs()
        context.deleteDatabase("migration-test.db")
        val legacy = SQLiteDatabase.openOrCreateDatabase(file.absolutePath, null)
        legacy.execSQL("""CREATE TABLE products (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, barcode TEXT, sku TEXT NOT NULL,
            name TEXT NOT NULL, category TEXT NOT NULL, purchasePrice REAL NOT NULL,
            sellingPrice REAL NOT NULL, stockQty INTEGER NOT NULL, lowStockAt INTEGER NOT NULL,
            updatedAt INTEGER NOT NULL)""")
        legacy.execSQL("""CREATE TABLE sales (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, createdAt INTEGER NOT NULL,
            total REAL NOT NULL, itemCount INTEGER NOT NULL)""")
        legacy.execSQL("""INSERT INTO products
            (id, barcode, sku, name, category, purchasePrice, sellingPrice, stockQty, lowStockAt, updatedAt)
            VALUES (1, '0000123', 'SKU-1', 'Tea', 'Grocery', 10.0, 15.0, 5, 2, 100)""")
        legacy.version = 1
        legacy.close()

        val migrated = Room.databaseBuilder(context, LocalStockDatabase::class.java, "migration-test.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
        try {
            val product = migrated.productDao().byId(1)!!
            assertEquals("0000123", product.barcode)
            assertEquals("SKU-1", product.sku)
            assertEquals("Tea", product.name)
            assertEquals("pcs", product.unit)
            assertEquals(false, product.isArchived)
            assertEquals(5, product.stockQty)
            migrated.commerceDao().putSetting(AppSetting("migration-check", "ok"))
            assertEquals("ok", migrated.commerceDao().setting("migration-check"))
        } finally {
            migrated.close()
            context.deleteDatabase("migration-test.db")
        }
    }
}
