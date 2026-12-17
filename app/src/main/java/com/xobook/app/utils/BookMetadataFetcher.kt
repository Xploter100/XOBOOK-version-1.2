package com.xobook.app.utils

import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class BookInfo(val author: String?, val description: String?)

object BookMetadataFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(bookTitle: String): BookInfo? = withContext(Dispatchers.IO) {
        try {
            val clean = bookTitle.replace(".pdf", "", ignoreCase = true)
                .replace("_", " ")
                .trim()
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url = "https://www.googleapis.com/books/v1/volumes?q=$encoded&maxResults=1"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val items = JSONObject(body).optJSONArray("items") ?: return@withContext null
                if (items.length() == 0) return@withContext null
                val vi = items.getJSONObject(0).optJSONObject("volumeInfo")
                    ?: return@withContext null

                val rawDesc = vi.optString("description")
                val desc = if (rawDesc.isNotBlank())
                    Html.fromHtml(rawDesc, Html.FROM_HTML_MODE_LEGACY).toString().trim()
                else null

                val authorsArr = vi.optJSONArray("authors")
                val author = if (authorsArr != null && authorsArr.length() > 0) {
                    (0 until authorsArr.length()).joinToString(", ") { authorsArr.getString(it) }
                } else null

                if (desc == null && author == null) null else BookInfo(author, desc)
            }
        } catch (_: Exception) {
            null
        }
    }
}
