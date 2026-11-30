package com.localstock.app.documents

import android.content.Context
import android.net.Uri
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.localstock.app.data.Invoice
import com.localstock.app.data.InvoiceLine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InvoicePdf {
    /** Writes a self-contained A4 or 80 mm receipt PDF to a SAF-provided URI. */
    fun write(context: Context, uri: Uri, invoice: Invoice, lines: List<InvoiceLine>, shopName: String, shopPhone: String? = null, shopAddress: String? = null, receipt: Boolean = false) {
        require(lines.isNotEmpty()) { "An invoice must contain at least one line." }
        val width = if (receipt) 226 else 595
        val height = if (receipt) maxOf(520, 260 + lines.size * 48) else 842
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
            val canvas = page.canvas
            val regular = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = if (receipt) 9f else 12f }
            val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = if (receipt) 12f else 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val smallBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = if (receipt) 9f else 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val left = if (receipt) 12f else 42f
            val right = width - left
            var y = 48f
            fun line(text: String, paint: Paint = regular, x: Float = left) {
                canvas.drawText(text.take(if (receipt) 34 else 78), x, y, paint)
                y += if (receipt) 17f else 24f
            }
            fun divider() {
                canvas.drawLine(left, y, right, y, regular)
                y += 14f
            }
            line(shopName.ifBlank { "LocalStock Store" }, bold)
            shopAddress?.takeIf { it.isNotBlank() }?.let { line(it) }
            shopPhone?.takeIf { it.isNotBlank() }?.let { line("Phone: $it") }
            line("TAX INVOICE", smallBold)
            line("Invoice: ${invoice.invoiceNumber}")
            line("Date: ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(invoice.createdAt))}")
            invoice.customerName?.let { line("Customer: $it") }
            invoice.customerPhone?.let { line("Phone: $it") }
            divider()
            lines.forEach { item ->
                line("${item.productName}  x${item.quantity}", smallBold)
                val amount = "₹%.2f".format(Locale("en", "IN"), item.lineTotalPaise / 100.0)
                line("${"₹%.2f".format(Locale("en", "IN"), item.unitPricePaise / 100.0)} each", regular)
                canvas.drawText(amount, right - regular.measureText(amount), y - 17f, regular)
            }
            divider()
            line("Subtotal: ₹%.2f".format(Locale("en", "IN"), invoice.subtotalPaise / 100.0))
            line("Discount: ₹%.2f".format(Locale("en", "IN"), invoice.discountPaise / 100.0))
            line("Tax: ₹%.2f".format(Locale("en", "IN"), invoice.taxPaise / 100.0))
            line("TOTAL: ₹%.2f".format(Locale("en", "IN"), invoice.totalPaise / 100.0), bold)
            line("Paid by: ${invoice.paymentMethod}")
            line("Thank you!")
            document.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { document.writeTo(it) }
                ?: error("Could not open the selected PDF destination.")
        } finally {
            document.close()
        }
    }
}
