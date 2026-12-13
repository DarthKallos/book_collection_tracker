package com.example.shelfie.lookup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** A cover image: a small version for the picker grid and the full version to save. */
data class CoverOption(val thumbUrl: String, val fullUrl: String)

/**
 * Finds alternative cover images for a book: every edition Google Books and
 * Open Library know about, so the user can pick the one that matches their copy.
 */
object CoverFinder {

    suspend fun find(title: String, authors: String, isbn: String?): List<CoverOption> =
        withContext(Dispatchers.IO) {
            val author = authors.substringBefore(",").trim()
            coroutineScope {
                val byIsbn = async { if (isbn.isNullOrBlank()) emptyList() else isbnCovers(isbn) }
                val google = async { if (title.isBlank()) emptyList() else googleCovers(title, author) }
                val openLib = async { if (title.isBlank()) emptyList() else openLibraryEditionCovers(title, author) }
                (byIsbn.await() + google.await() + openLib.await())
                    .distinctBy { it.fullUrl }
                    .take(48)
            }
        }

    private fun isbnCovers(isbn: String): List<CoverOption> {
        val clean = isbn.filter { it.isDigit() || it == 'X' || it == 'x' }
        val results = mutableListOf(
            // ?default=false makes Open Library return an error (hidden in the picker) instead of a blank image
            CoverOption(
                "https://covers.openlibrary.org/b/isbn/$clean-M.jpg?default=false",
                "https://covers.openlibrary.org/b/isbn/$clean-L.jpg?default=false",
            )
        )
        results += googleQuery("isbn:$clean")
        return results
    }

    private fun googleCovers(title: String, author: String): List<CoverOption> {
        val q = buildString {
            append("intitle:\"").append(title).append('"')
            if (author.isNotBlank()) append(" inauthor:\"").append(author).append('"')
        }
        return googleQuery(q)
    }

    private fun googleQuery(q: String): List<CoverOption> {
        val url = "https://www.googleapis.com/books/v1/volumes?q=${enc(q)}&maxResults=40&printType=books"
        val items = getJson(url)?.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { i ->
            val links = items.optJSONObject(i)?.optJSONObject("volumeInfo")?.optJSONObject("imageLinks")
                ?: return@mapNotNull null
            val thumb = links.optString("thumbnail").ifBlank { links.optString("smallThumbnail") }
            if (thumb.isBlank()) return@mapNotNull null
            val clean = thumb.replace("http://", "https://").replace("&edge=curl", "")
            CoverOption(clean, clean)
        }
    }

    private fun openLibraryEditionCovers(title: String, author: String): List<CoverOption> {
        val search = buildString {
            append("https://openlibrary.org/search.json?title=").append(enc(title))
            if (author.isNotBlank()) append("&author=").append(enc(author))
            append("&limit=1&fields=key")
        }
        val workKey = getJson(search)?.optJSONArray("docs")?.optJSONObject(0)?.optString("key")
            ?.takeIf { it.startsWith("/works/") } ?: return emptyList()
        val entries = getJson("https://openlibrary.org$workKey/editions.json?limit=60")
            ?.optJSONArray("entries") ?: return emptyList()

        val ids = LinkedHashSet<Long>()
        for (i in 0 until entries.length()) {
            val covers = entries.optJSONObject(i)?.optJSONArray("covers") ?: continue
            for (j in 0 until covers.length()) {
                val id = covers.optLong(j, -1)
                if (id > 0) ids += id
            }
        }
        return ids.map {
            CoverOption(
                "https://covers.openlibrary.org/b/id/$it-M.jpg",
                "https://covers.openlibrary.org/b/id/$it-L.jpg",
            )
        }
    }

    private fun getJson(url: String): JSONObject? = try {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.setRequestProperty("User-Agent", "Shelfie/1.0 (Android book collection app)")
        try {
            if (conn.responseCode !in 200..299) null
            else JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        null
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
