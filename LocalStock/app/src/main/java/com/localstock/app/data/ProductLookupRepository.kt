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
    val source: String,
    val confidence: String = "catalogue-match"
)

/** Uses the fixed LocalStock Render API; never accepts a user-supplied URL. */
class ProductLookupRepository(
    private val apiBase: String = "https://localstock-catalog-api.onrender.com"
) {
    suspend fun findByBarcode(rawBarcode: String): ProductLookupResult? = withContext(Dispatchers.IO) {
        val barcode = rawBarcode.trim()
        require(barcode.matches(Regex("[0-9]{8,14}"))) { "Enter a valid 8–14 digit barcode." }
        var connection: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(barcode, "UTF-8")
            connection = (URL("$apiBase/v1/lookup?barcode=$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 12000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "LocalStock-Android/1.0")
            }
            val status = connection.responseCode
            if (status == 429) throw IllegalStateException("Too many lookups. Please wait a minute and try again.")
            if (status !in 200..299) throw IllegalStateException("Catalogue service is temporarily unavailable.")
            val root = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            if (!root.optBoolean("found", false)) return@withContext null
            val name = root.optString("name").trim()
            if (name.isBlank()) return@withContext null
            ProductLookupResult(
                barcode = barcode,
                name = name,
                brand = root.optString("brand").takeUnless { it == "null" } ?: "",
                category = root.optString("category").takeUnless { it == "null" } ?: "",
                unit = "pcs",
                imageUrl = root.optString("image_url").takeIf { it.startsWith("https://") },
                source = root.optString("source", "Catalogue"),
                confidence = root.optString("confidence", "catalogue-match")
            )
        } finally {
            connection?.disconnect()
        }
    }
}
