package com.fitvault.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object StoreLinkHelper {

    fun buildStoreSearchUrl(
        storeName: String,
        rawQuery: String,
        styleGender: String = "Unisex"
    ): String {
        val defaultFallback = when (styleGender.lowercase()) {
            "women" -> "womens casual shirt"
            "men" -> "mens casual shirt"
            else -> "casual linen shirt"
        }
        val cleanQuery = rawQuery.trim().ifBlank { defaultFallback }
        val encoded = URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8.name())
        val slug = cleanQuery
            .lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .take(5)
            .joinToString("-")

        return when (storeName.trim().lowercase()) {
            "myntra" -> "https://www.myntra.com/$slug"
            "ajio" -> "https://www.ajio.com/search/?text=$encoded"
            "amazon" -> "https://www.amazon.in/s?k=$encoded"
            "h&m", "hm" -> "https://www2.hm.com/en_in/search-results.html?q=$encoded"
            "zara" -> "https://www.zara.com/in/en/search?searchTerm=$encoded"
            "uniqlo" -> "https://www.uniqlo.com/in/en/search/?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
    }

    fun openStoreSearch(
        context: Context,
        storeName: String,
        searchQuery: String,
        styleGender: String = "Unisex"
    ) {
        val url = buildStoreSearchUrl(storeName, searchQuery, styleGender)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "No browser found to open $storeName", Toast.LENGTH_SHORT).show()
        }
    }
}
