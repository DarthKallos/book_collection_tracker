package com.example.shelfie.lookup

import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class BookCandidate(
    val title: String,
    val authors: List<String>,
    val series: String?,
    val seriesNumber: Double?,
    val isbn: String?,
    val publisher: String?,
    val publishedDate: String?,
    val pageCount: Int?,
    val description: String?,
    val coverUrl: String?,
    val source: String,
)

/**
 * Looks books up in Google Books, with Open Library as a second source.
 * Both are free and need no account. Google Books allows a modest number of
 * anonymous requests per day; paste an API key below if you hit the limit.
 */
object BookLookup {

    private const val GOOGLE_BOOKS_API_KEY = "" // optional

    suspend fun byIsbn(isbn: String): List<BookCandidate> = withContext(Dispatchers.IO) {
        val clean = isbn.filter { it.isDigit() || it == 'X' || it == 'x' }
        val results = googleBooks("isbn:$clean").ifEmpty { openLibrary("isbn=$clean") }
        results.map { if (it.isbn == null) it.copy(isbn = clean) else it }
    }

    suspend fun search(query: String): List<BookCandidate> = withContext(Dispatchers.IO) {
        val q = query.trim()
        coroutineScope {
            val google = async { googleBooks(q) }
            val openLib = async { openLibrary("q=${enc(q)}") }
            merge(google.await(), openLib.await())
        }
    }

    // ---- Google Books -------------------------------------------------------

    private fun googleBooks(query: String): List<BookCandidate> {
        val key = if (GOOGLE_BOOKS_API_KEY.isNotBlank()) "&key=$GOOGLE_BOOKS_API_KEY" else ""
        val url = "https://www.googleapis.com/books/v1/volumes?q=${enc(query)}&maxResults=15&printType=books$key"
        val items = getJson(url)?.optJSONArray("items") ?: return emptyList()

        return (0 until items.length()).mapNotNull { i ->
            val info = items.optJSONObject(i)?.optJSONObject("volumeInfo") ?: return@mapNotNull null
            val rawTitle = info.optStringOrNull("title") ?: return@mapNotNull null
            val parsed = SeriesParser.parse(rawTitle, info.optStringOrNull("subtitle"))
            val ids = info.optJSONArray("industryIdentifiers")
            val images = info.optJSONObject("imageLinks")
            val cover = (images?.optStringOrNull("thumbnail") ?: images?.optStringOrNull("smallThumbnail"))
                ?.replace("http://", "https://")
                ?.replace("&edge=curl", "")

            BookCandidate(
                title = parsed.title,
                authors = info.optJSONArray("authors").strings(),
                series = parsed.series,
                seriesNumber = parsed.number,
                isbn = ids.identifier("ISBN_13") ?: ids.identifier("ISBN_10"),
                publisher = info.optStringOrNull("publisher"),
                publishedDate = info.optStringOrNull("publishedDate"),
                pageCount = info.optInt("pageCount", 0).takeIf { it > 0 },
                description = info.optStringOrNull("description")?.let {
                    HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
                },
                coverUrl = cover,
                source = "Google Books",
            )
        }
    }

    // ---- Open Library -------------------------------------------------------

    private fun openLibrary(params: String): List<BookCandidate> {
        val fields = "title,subtitle,author_name,first_publish_year,isbn,publisher,number_of_pages_median,cover_i"
        val url = "https://openlibrary.org/search.json?$params&limit=10&fields=$fields"
        val docs = getJson(url)?.optJSONArray("docs") ?: return emptyList()

        return (0 until docs.length()).mapNotNull { i ->
            val d = docs.optJSONObject(i) ?: return@mapNotNull null
            val rawTitle = d.optStringOrNull("title") ?: return@mapNotNull null
            val parsed = SeriesParser.parse(rawTitle, d.optStringOrNull("subtitle"))
            val isbns = d.optJSONArray("isbn").strings()
            val coverId = d.optInt("cover_i", 0)

            BookCandidate(
                title = parsed.title,
                authors = d.optJSONArray("author_name").strings(),
                series = parsed.series,
                seriesNumber = parsed.number,
                isbn = isbns.firstOrNull { it.length == 13 } ?: isbns.firstOrNull(),
                publisher = d.optJSONArray("publisher").strings().firstOrNull(),
                publishedDate = d.optInt("first_publish_year", 0).takeIf { it > 0 }?.toString(),
                pageCount = d.optInt("number_of_pages_median", 0).takeIf { it > 0 },
                description = null,
                coverUrl = if (coverId > 0) "https://covers.openlibrary.org/b/id/$coverId-L.jpg" else null,
                source = "Open Library",
            )
        }
    }

    // ---- helpers ------------------------------------------------------------

    private fun merge(a: List<BookCandidate>, b: List<BookCandidate>): List<BookCandidate> {
        val seen = HashSet<String>()
        return (a + b).filter {
            val key = it.title.lowercase().filter(Char::isLetterOrDigit) + "|" +
                (it.authors.firstOrNull()?.lowercase()?.filter(Char::isLetter) ?: "")
            seen.add(key)
        }.take(20)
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

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList()
        else (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }

    private fun JSONArray?.identifier(type: String): String? {
        if (this == null) return null
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            if (o.optString("type") == type) return o.optStringOrNull("identifier")
        }
        return null
    }
}

/**
 * Book APIs rarely have a clean "series" field, but titles and subtitles
 * often carry it: "The Way of Kings (The Stormlight Archive, #1)",
 * "Book 2 of the Expanse", "A Discworld Novel", etc.
 * Anything this misses can be filled in on the book's detail screen.
 */
object SeriesParser {
    data class Parsed(val title: String, val series: String?, val number: Double?)

    private val parenHash = Regex("""\s*\(([^()#]+?),?\s*#\s*(\d+(?:\.\d+)?)\)\s*$""")
    private val parenBook = Regex("""(?i)\s*\(([^()]+?),?\s+(?:book|vol\.?|volume)\s+(\d+(?:\.\d+)?)\)\s*$""")
    private val subBookOf = Regex("""(?i)^(?:book|volume|vol\.?)\s+(\d+(?:\.\d+)?)\s+(?:of|in)\s+(?:the\s+)?(.+?)(?:\s+(?:series|trilogy))?$""")
    private val subSeriesBook = Regex("""(?i)^(?:the\s+)?(.+?)(?:\s+series)?,?\s+(?:book|vol\.?|volume|#)\s*(\d+(?:\.\d+)?)$""")
    private val subANovel = Regex("""(?i)^an?\s+(.+?)\s+(?:novel|book|mystery|thriller)$""")
    private val genreWords = setOf(
        "thriller", "romance", "fantasy", "mystery", "suspense", "graphic", "love", "crime",
        "horror", "historical", "literary", "short", "young adult", "new", "first",
        "psychological", "gripping", "cozy", "picture", "children's", "novel"
    )

    fun parse(title: String, subtitle: String?): Parsed {
        parenHash.find(title)?.let { m ->
            return Parsed(title.removeRange(m.range).trim(), m.groupValues[1].trim(), m.groupValues[2].toDoubleOrNull())
        }
        parenBook.find(title)?.let { m ->
            return Parsed(title.removeRange(m.range).trim(), m.groupValues[1].trim(), m.groupValues[2].toDoubleOrNull())
        }
        val sub = subtitle?.trim().orEmpty()
        if (sub.isNotEmpty()) {
            subBookOf.matchEntire(sub)?.let { m ->
                return Parsed(title.trim(), m.groupValues[2].trim(), m.groupValues[1].toDoubleOrNull())
            }
            subSeriesBook.matchEntire(sub)?.let { m ->
                return Parsed(title.trim(), m.groupValues[1].trim(), m.groupValues[2].toDoubleOrNull())
            }
            subANovel.matchEntire(sub)?.let { m ->
                val s = m.groupValues[1].trim()
                if (s.lowercase() !in genreWords) return Parsed(title.trim(), s, null)
            }
        }
        return Parsed(title.trim(), null, null)
    }
}
