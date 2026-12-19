package com.example.shelfie.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Turns a list of books into a spreadsheet (CSV) or a plain-text list to share. */
object Exporter {

    private val header = listOf(
        "Title", "Author(s)", "Series", "Series #", "Status", "ISBN",
        "Publisher", "Published", "Pages", "Notes", "Date Added",
    )

    fun csv(books: List<Book>): String {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val rows = books.map { b ->
            listOf(
                b.title,
                b.authors,
                b.series.orEmpty(),
                b.seriesNumber?.pretty().orEmpty(),
                b.status.label,
                b.isbn.orEmpty(),
                b.publisher.orEmpty(),
                b.publishedDate.orEmpty(),
                b.pageCount?.toString().orEmpty(),
                b.notes,
                date.format(Date(b.dateAdded)),
            )
        }
        // Byte-order mark so Excel opens accented characters correctly
        return "\uFEFF" + (listOf(header) + rows).joinToString("\r\n") { row ->
            row.joinToString(",") { escape(it) }
        } + "\r\n"
    }

    fun text(books: List<Book>, listName: String): String = buildString {
        append(listName).append(" (").append(books.size).append(if (books.size == 1) " book)" else " books)")
        append("\n\n")
        books.forEach { b ->
            append("• ").append(b.title)
            if (b.authors.isNotBlank()) append(" by ").append(b.authors)
            b.seriesLabel()?.let { append(" (").append(it).append(")") }
            append('\n')
        }
    }

    private fun escape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        // Stop spreadsheet apps from treating text starting with = + - @ as a formula
        val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@')) "'$value" else value
        return if (needsQuotes || safe != value) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
