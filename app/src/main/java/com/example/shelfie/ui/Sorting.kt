package com.example.shelfie.ui

import com.example.shelfie.data.Book

enum class SortMode(val label: String) {
    TITLE("Title"),
    AUTHOR("Author"),
    SERIES("Series"),
    CUSTOM("Custom"),
}

enum class ViewMode { LIST, SHELF, SPINE }

private val leadingArticle = Regex("""^(the|a|an)\s+""", RegexOption.IGNORE_CASE)
private val nameSuffixes = setOf("jr", "sr", "ii", "iii", "iv", "phd", "md")
private const val LAST = "￿"

/** "The Hobbit" sorts under H. */
fun titleKey(title: String): String = title.trim().replace(leadingArticle, "").lowercase()

fun Book.primaryAuthor(): String = authors.split(",").firstOrNull()?.trim().orEmpty()

/** Sort authors by last name: "Ursula K. Le Guin" -> "guin", "Martin Luther King Jr." -> "king". */
fun Book.authorKey(): String =
    primaryAuthor().split(" ")
        .filter { it.isNotBlank() && it.trimEnd('.').lowercase() !in nameSuffixes }
        .lastOrNull()?.lowercase().orEmpty()

fun comparatorFor(sort: SortMode): Comparator<Book> = when (sort) {
    SortMode.TITLE -> compareBy<Book>(
        { titleKey(it.title) },
        { it.authorKey() },
    )
    SortMode.AUTHOR -> compareBy<Book>(
        { it.authorKey().ifEmpty { LAST } },
        { it.primaryAuthor().lowercase() },
        { it.series?.takeIf(String::isNotBlank)?.let(::titleKey) ?: LAST },
        { it.seriesNumber ?: Double.MAX_VALUE },
        { titleKey(it.title) },
    )
    SortMode.SERIES -> compareBy<Book>(
        { it.series.isNullOrBlank() },
        { it.series?.let(::titleKey) ?: "" },
        { it.seriesNumber ?: Double.MAX_VALUE },
        { titleKey(it.title) },
    )
    SortMode.CUSTOM -> compareBy<Book>(
        { it.customOrder },
        { it.dateAdded },
    )
}

/** Section header used in the list (and shelf labels in bookshelf view). */
fun groupLabel(book: Book, sort: SortMode): String? = when (sort) {
    SortMode.TITLE -> titleKey(book.title).firstOrNull()?.takeIf { it.isLetter() }?.uppercase() ?: "#"
    SortMode.AUTHOR -> book.primaryAuthor().ifBlank { "Unknown author" }
    SortMode.SERIES -> book.series?.trim()?.takeIf { it.isNotEmpty() } ?: "Standalone"
    SortMode.CUSTOM -> null
}
