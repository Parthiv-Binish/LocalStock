package com.localstock.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ProductLookupResult(
    val barcode: String,
    val name: String,
    val brand: String,
    val category: String,
    val unit: String,
    val imageUrl: String?,
    val source: String
)

/**
 * Best-effort public catalogue lookup. Catalogue data is only a suggestion:
 * prices, stock, GST and shop-specific SKU must always be confirmed locally.
 */
class ProductLookupRepository {
    suspend fun findByBarcode(rawBarcode: String): ProductLookupResult? = withContext(Dispatchers.IO) {
        val barcode = rawBarcode.trim()
        require(barcode.matches(Regex("[0-9A-Za-z-]{4,32}"))) { "Enter a valid barcode." }
        val endpoints = listOf(
            "https://world.openfoodfacts.org" to "Open Food Facts",
            "https://world.openbeautyfacts.org" to "Open Beauty Facts",
            "https://world.openpetfoodfacts.org" to "Open Pet Food Facts",
            "https://world.openproductsfacts.org" to "Open Products Facts"
        )
        for ((base, source) in endpoints) {
            var connection: HttpURLConnection? = null
            try {
                val encoded = URLEncoder.encode(barcode, "UTF-8")
                connection = (URL("$base/api/v3/product/$encoded?product_type=all&fields=code,product_name,product_name_en,brands,categories,quantity,image_front_url").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4500
                    readTimeout = 4500
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "LocalStock/1.0 (Android retail inventory app)")
                }
                if (connection.responseCode !in 200..299) continue
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                if (root.optInt("status", 0) != 1) continue
                val product = root.optJSONObject("product") ?: continue
                val name = product.optString("product_name").ifBlank { product.optString("product_name_en") }.trim()
                if (name.isBlank()) continue
                val brand = product.optString("brands").substringBefore(',').trim()
                val category = product.optString("categories").split(',').firstOrNull()?.trim().orEmpty()
                val unit = product.optString("quantity").trim().ifBlank { "pcs" }
                val image = product.optString("image_front_url").takeIf { it.startsWith("https://") || it.startsWith("http://") }
                return@withContext ProductLookupResult(barcode, name, brand, category, unit, image, source)
            } catch (_: Exception) {
                // Continue to the next public catalogue. Manual entry always remains available.
            } finally {
                connection?.disconnect()
            }
        }
        null
    }
}
