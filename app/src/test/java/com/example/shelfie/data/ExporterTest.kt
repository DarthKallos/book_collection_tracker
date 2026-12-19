package com.example.shelfie.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExporterTest {

    @Test fun csvEscapesCommasQuotesAndFormulas() {
        val book = Book(
            title = "Hello, \"World\"",
            authors = "A. Writer",
            notes = "=SUM(A1)",
            status = ReadStatus.FOR_TRADE,
            dateAdded = 0,
        )
        val lines = Exporter.csv(listOf(book)).removePrefix("\uFEFF").trimEnd().split("\r\n")
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("Title,Author(s),Series"))
        assertTrue(lines[1].startsWith("\"Hello, \"\"World\"\"\",A. Writer,,,For Trade,"))
        assertTrue(lines[1].contains("\"'=SUM(A1)\""))
    }

    @Test fun textList() {
        val books = listOf(
            Book(title = "Mistborn", authors = "Brandon Sanderson", series = "Mistborn", seriesNumber = 1.0),
            Book(title = "Dune"),
        )
        assertEquals(
            "Wanted (2 books)\n\n• Mistborn by Brandon Sanderson (Mistborn #1)\n• Dune\n",
            Exporter.text(books, "Wanted"),
        )
    }
}
