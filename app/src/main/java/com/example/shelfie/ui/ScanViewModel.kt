package com.example.shelfie.ui

import android.app.Application
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.shelfie.data.Book
import com.example.shelfie.data.TitleCase
import com.example.shelfie.lookup.BookCandidate
import com.example.shelfie.lookup.BookLookup
import com.example.shelfie.lookup.CoverScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ScanState {
    data object Idle : ScanState
    data class Working(val message: String) : ScanState
    data class Results(
        val candidates: List<BookCandidate>,
        val isbn: String?,
        val message: String?,
    ) : ScanState
}

class ScanViewModel(
    private val app: Application,
    private val handle: SavedStateHandle,
) : AndroidViewModel(app) {

    val state = MutableStateFlow<ScanState>(ScanState.Idle)

    /** The book being reviewed before it's saved. Nothing is in the database until Save. */
    val draft = MutableStateFlow<Book?>(null)
    val query = MutableStateFlow("")
    private var job: Job? = null

    /** The cover photo for the book being added (kept in app-private storage). */
    var photoPath: String?
        get() = handle["photoPath"]
        private set(value) { handle["photoPath"] = value }

    // Survives the app being killed while the camera app is open.
    private var pendingPath: String?
        get() = handle["pendingPath"]
        set(value) { handle["pendingPath"] = value }

    /** Creates a file for the camera app to write into and returns a shareable Uri for it. */
    fun preparePhoto(): Uri {
        val file = newCoverFile()
        pendingPath = file.absolutePath
        return FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    }

    fun onPhotoTaken(success: Boolean) {
        val path = pendingPath ?: return
        pendingPath = null
        val file = File(path)
        if (!success || !file.exists() || file.length() == 0L) {
            file.delete()
            return
        }
        replacePhoto(path)
        analyze(Uri.fromFile(file))
    }

    fun onImagePicked(uri: Uri) {
        job?.cancel()
        job = viewModelScope.launch {
            state.value = ScanState.Working("Loading photo…")
            val file = withContext(Dispatchers.IO) {
                newCoverFile().also { out ->
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        out.outputStream().use { input.copyTo(it) }
                    }
                }
            }
            replacePhoto(file.absolutePath)
            analyze(Uri.fromFile(file))
        }
    }

    /** Result from the live barcode scanner. */
    fun onBarcodeScanned(raw: String) {
        val digits = raw.filter(Char::isDigit)
        // A barcode scan replaces any earlier cover photo, which belonged to a different attempt
        photoPath?.let { File(it).delete() }
        photoPath = null
        job?.cancel()
        job = viewModelScope.launch {
            query.value = digits
            val isIsbn = digits.length == 13 && (digits.startsWith("978") || digits.startsWith("979"))
            if (!isIsbn) {
                state.value = ScanState.Results(emptyList(), null,
                    "That barcode ($digits) isn't an ISBN. Look for one starting with 978 or 979. " +
                        "On some paperbacks it's inside the front cover. Or search by title.")
                return@launch
            }
            state.value = ScanState.Working("Looking up ISBN $digits…")
            val hits = BookLookup.byIsbn(digits)
            state.value = ScanState.Results(
                hits, digits,
                if (hits.isEmpty()) "No book found for ISBN $digits. Check your connection, or search by title." else null,
            )
        }
    }

    fun search(text: String) {
        query.value = text
        if (text.isBlank()) return
        job?.cancel()
        job = viewModelScope.launch { runSearch(text) }
    }

    private fun analyze(uri: Uri) {
        job?.cancel()
        job = viewModelScope.launch {
            state.value = ScanState.Working("Reading the cover…")
            val scan = runCatching { CoverScanner.scan(app, uri) }.getOrNull()
            if (scan == null) {
                state.value = ScanState.Results(emptyList(), null,
                    "Couldn't read that photo. If the app was just installed, the cover reader " +
                        "may still be downloading. Try again in a minute, or type the title below.")
                return@launch
            }

            if (scan.isbn != null) {
                query.value = scan.isbn
                state.value = ScanState.Working("Found barcode ${scan.isbn}. Looking it up…")
                val hits = BookLookup.byIsbn(scan.isbn)
                if (hits.isNotEmpty()) {
                    state.value = ScanState.Results(hits, scan.isbn, null)
                    return@launch
                }
            }

            query.value = scan.text
            if (scan.text.isBlank()) {
                state.value = ScanState.Results(emptyList(), null,
                    "No text found on the cover. Type the title below.")
                return@launch
            }
            runSearch(scan.text)
        }
    }

    private suspend fun runSearch(text: String) {
        state.value = ScanState.Working("Searching for “$text”…")
        val digits = text.filter(Char::isDigit)
        val isIsbn = (digits.length == 10 || digits.length == 13) && text.count(Char::isLetter) <= 1
        val hits = if (isIsbn) BookLookup.byIsbn(text) else BookLookup.search(text)
        state.value = ScanState.Results(
            hits,
            null,
            if (hits.isEmpty()) "No matches. Check your connection, or try just the title." else null,
        )
    }

    /** Opens the review screen for a search result, or a blank book for manual entry. */
    fun openDraft(candidate: BookCandidate?, titleCase: Boolean = false) {
        draft.value = if (candidate != null) {
            Book(
                title = if (titleCase) TitleCase.apply(candidate.title).ifEmpty { candidate.title } else candidate.title,
                authors = candidate.authors.joinToString(", "),
                series = candidate.series,
                seriesNumber = candidate.seriesNumber,
                isbn = candidate.isbn,
                publisher = candidate.publisher,
                publishedDate = candidate.publishedDate,
                pageCount = candidate.pageCount,
                description = candidate.description,
                coverUrl = candidate.coverUrl,
                photoPath = photoPath,
            )
        } else {
            val text = query.value
            val digits = text.filter(Char::isDigit)
            val isIsbn = (digits.length == 10 || digits.length == 13) && text.count(Char::isLetter) <= 1
            Book(
                title = if (isIsbn) "" else text.trim(),
                isbn = if (isIsbn) digits else null,
                photoPath = photoPath,
                useOwnPhoto = photoPath != null,
            )
        }
    }

    /** Back to the search results without saving. */
    fun closeDraft() { draft.value = null }

    private var saved = false

    /** Call once the book has been added, so the photo is kept. */
    fun markSaved() { saved = true }

    /** Clean up the photo if the user backed out without adding a book. */
    override fun onCleared() {
        if (!saved) photoPath?.let { File(it).delete() }
    }

    private fun replacePhoto(newPath: String) {
        photoPath?.takeIf { it != newPath }?.let { File(it).delete() }
        photoPath = newPath
    }

    private fun newCoverFile(): File {
        val dir = File(app.filesDir, "covers").apply { mkdirs() }
        return File(dir, "cover_${System.currentTimeMillis()}.jpg")
    }
}
