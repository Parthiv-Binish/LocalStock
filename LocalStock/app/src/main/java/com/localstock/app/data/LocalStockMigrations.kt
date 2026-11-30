package com.localstock.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE products ADD COLUMN brand TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE products ADD COLUMN unit TEXT NOT NULL DEFAULT 'pcs'")
        db.execSQL("ALTER TABLE products ADD COLUMN mrpPrice REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE products ADD COLUMN description TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE products ADD COLUMN gstRateBasisPoints INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE products ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE products SET sku = sku || '-DUP-' || id WHERE id NOT IN (SELECT MIN(id) FROM products GROUP BY sku)")
        db.execSQL("UPDATE products SET barcode = NULL WHERE barcode IS NOT NULL AND id NOT IN (SELECT MIN(id) FROM products WHERE barcode IS NOT NULL GROUP BY barcode)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_products_sku ON products(sku)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_products_barcode ON products(barcode)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS invoices (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, invoiceNumber TEXT NOT NULL,
            createdAt INTEGER NOT NULL, customerName TEXT, customerPhone TEXT,
            subtotalPaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL, taxPaise INTEGER NOT NULL,
            totalPaise INTEGER NOT NULL, paymentMethod TEXT NOT NULL, status TEXT NOT NULL, notes TEXT)""")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_invoices_invoiceNumber ON invoices(invoiceNumber)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_invoices_createdAt ON invoices(createdAt)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS invoice_lines (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, invoiceId INTEGER NOT NULL, productId INTEGER NOT NULL,
            productName TEXT NOT NULL, sku TEXT NOT NULL, barcode TEXT, quantity INTEGER NOT NULL,
            unitPricePaise INTEGER NOT NULL, unitCostPaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL,
            taxRateBasisPoints INTEGER NOT NULL, taxPaise INTEGER NOT NULL, lineTotalPaise INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_invoice_lines_invoiceId ON invoice_lines(invoiceId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_invoice_lines_productId ON invoice_lines(productId)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS payments (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, invoiceId INTEGER NOT NULL, method TEXT NOT NULL,
            amountPaise INTEGER NOT NULL, reference TEXT, paidAt INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_invoiceId ON payments(invoiceId)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS stock_movements (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, productId INTEGER NOT NULL, productNameSnapshot TEXT NOT NULL,
            quantityDelta INTEGER NOT NULL, reason TEXT NOT NULL, referenceId INTEGER, note TEXT, createdAt INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_movements_productId ON stock_movements(productId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_movements_createdAt ON stock_movements(createdAt)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS customers (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, phone TEXT, email TEXT, address TEXT,
            createdAt INTEGER NOT NULL)""")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_customers_phone ON customers(phone)")
        db.execSQL("CREATE TABLE IF NOT EXISTS app_settings (key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS invoice_counters (dateKey TEXT NOT NULL PRIMARY KEY, lastNumber INTEGER NOT NULL)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE invoices ADD COLUMN taxInclusive INTEGER NOT NULL DEFAULT 0")
    }
}
