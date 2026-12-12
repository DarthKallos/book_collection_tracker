package com.example.shelfie.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.File

enum class ReadStatus(val label: String) {
    UNREAD("Unread"),
    READ("Read"),
    FOR_TRADE("For Trade"),
    WANTED("Wanted"),
}

@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Comma-separated, e.g. "Neil Gaiman, Terry Pratchett" */
    val authors: String = "",
    val series: String? = null,
    val seriesNumber: Double? = null,
    val isbn: String? = null,
    val publisher: String? = null,
    val publishedDate: String? = null,
    val pageCount: Int? = null,
    val description: String? = null,
    /** Cover image found online */
    val coverUrl: String? = null,
    /** The photo the user took of the cover */
    val photoPath: String? = null,
    val useOwnPhoto: Boolean = false,
    val status: ReadStatus = ReadStatus.UNREAD,
    /** Position used by the "Custom" sort */
    val customOrder: Int = 0,
    val notes: String = "",
    val dateAdded: Long = System.currentTimeMillis(),
)

/** What to show as the cover: the online image, or the user's own photo. */
fun Book.coverModel(): Any? = when {
    photoPath != null && (useOwnPhoto || coverUrl.isNullOrBlank()) && File(photoPath).exists() -> File(photoPath)
    !coverUrl.isNullOrBlank() -> coverUrl
    else -> null
}

fun Book.seriesLabel(): String? {
    val s = series?.takeIf { it.isNotBlank() } ?: return null
    return seriesNumber?.let { "$s #${it.pretty()}" } ?: s
}

fun Double.pretty(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()
