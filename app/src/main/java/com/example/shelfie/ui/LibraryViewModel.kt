package com.example.shelfie.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shelfie.data.AppDatabase
import android.net.Uri
import com.example.shelfie.data.Book
import com.example.shelfie.data.Exporter
import com.example.shelfie.data.TitleCase
import com.example.shelfie.data.ReadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class LibraryViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.get(app).bookDao()
    private val prefs = app.getSharedPreferences("shelfie_prefs", Context.MODE_PRIVATE)

    private val _sort = MutableStateFlow(enumPref("sort", SortMode.TITLE))
    val sort: StateFlow<SortMode> = _sort

    private val _view = MutableStateFlow(enumPref("view", ViewMode.SHELF))
    val view: StateFlow<ViewMode> = _view

    private val _filter = MutableStateFlow<ReadStatus?>(null)
    val filter: StateFlow<ReadStatus?> = _filter

    // ---- Settings ----------------------------------------------------------

    private val _shelfColumns = MutableStateFlow(prefs.getInt("shelf_columns", 4).coerceIn(3, 6))
    /** How many covers sit side by side on each shelf in Bookshelf view (3–6). */
    val shelfColumns: StateFlow<Int> = _shelfColumns

    private val _titleCase = MutableStateFlow(prefs.getBoolean("title_case", false))
    /** Automatically convert book titles to Title Case when saving. */
    val titleCase: StateFlow<Boolean> = _titleCase

    private val _trimCovers = MutableStateFlow(prefs.getBoolean("trim_covers", false))
    /** Crop white borders from cover images. */
    val trimCovers: StateFlow<Boolean> = _trimCovers

    fun setShelfColumns(n: Int) {
        val v = n.coerceIn(3, 6)
        if (v == _shelfColumns.value) return
        _shelfColumns.value = v
        prefs.edit().putInt("shelf_columns", v).apply()
    }

    fun setTitleCase(on: Boolean) {
        _titleCase.value = on
        prefs.edit().putBoolean("title_case", on).apply()
    }

    fun setTrimCovers(on: Boolean) {
        _trimCovers.value = on
        prefs.edit().putBoolean("trim_covers", on).apply()
    }

    /** Converts every title in the collection to Title Case. Returns how many changed. */
    suspend fun applyTitleCaseToAll(): Int {
        val changed = dao.getAll().mapNotNull { b ->
            val t = TitleCase.apply(b.title)
            if (t.isNotEmpty() && t != b.title) b.copy(title = t) else null
        }
        if (changed.isNotEmpty()) dao.updateAll(changed)
        return changed.size
    }

    private fun Book.withTitleCase(): Book =
        if (_titleCase.value) copy(title = TitleCase.apply(title).ifEmpty { title }) else this

    // ---- Export --------------------------------------------------------------

    /** Books for an export, in the current sort order. null = whole collection. */
    suspend fun booksForExport(status: ReadStatus?): List<Book> =
        dao.getAll()
            .filter { status == null || it.status == status }
            .sortedWith(comparatorFor(_sort.value))

    suspend fun writeCsv(uri: Uri, status: ReadStatus?): Boolean = withContext(Dispatchers.IO) {
        try {
            val text = Exporter.csv(booksForExport(status))
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(text.toByteArray(Charsets.UTF_8))
            } ?: return@withContext false
            true
        } catch (e: Exception) {
            false
        }
    }

    // ---- Browsing -------------------------------------------------------------

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    /** null until the database has loaded (avoids flashing the empty state). */
    val allBooks: StateFlow<List<Book>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Filtered, searched and sorted books to display. */
    val books: StateFlow<List<Book>?> =
        combine(allBooks, _sort, _filter, _query) { all, sort, filter, q ->
            all?.asSequence()
                ?.filter { filter == null || it.status == filter }
                ?.filter { q.isBlank() || it.matches(q.trim()) }
                ?.sortedWith(comparatorFor(sort))
                ?.toList()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setSort(mode: SortMode) {
        _sort.value = mode
        prefs.edit().putString("sort", mode.name).apply()
    }

    fun setView(mode: ViewMode) {
        _view.value = mode
        prefs.edit().putString("view", mode.name).apply()
    }

    fun setFilter(status: ReadStatus?) { _filter.value = status }
    fun setQuery(q: String) { _query.value = q }

    /** Series already on the shelf, offered as choices when editing a book. */
    val seriesOptions: StateFlow<List<SeriesOption>> = allBooks.map { all ->
        all.orEmpty()
            .filter { !it.series.isNullOrBlank() }
            .groupBy { it.series!!.trim().lowercase() }
            .map { (_, group) ->
                SeriesOption(
                    // use the most common spelling
                    name = group.groupingBy { it.series!!.trim() }.eachCount().maxBy { it.value }.key,
                    highestNumber = group.mapNotNull { it.seriesNumber }.maxOrNull(),
                    count = group.size,
                )
            }
            .sortedBy { titleKey(it.name) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun bookFlow(id: Long): Flow<Book?> = dao.observe(id)

    fun setStatus(book: Book, status: ReadStatus) = viewModelScope.launch {
        dao.update(book.copy(status = status))
    }

    fun update(book: Book) = viewModelScope.launch { dao.update(book.withTitleCase()) }

    fun delete(book: Book) = viewModelScope.launch {
        dao.delete(book)
        book.photoPath?.let { withContext(Dispatchers.IO) { File(it).delete() } }
    }

    /** Adds a book the user has reviewed and saved. Returns its id. */
    suspend fun insertNew(book: Book): Long =
        dao.insert(
            book.withTitleCase().copy(id = 0, customOrder = dao.nextOrder(), dateAdded = System.currentTimeMillis())
        )

    /**
     * Saves a drag-and-drop arrangement. Works even when a filter is active:
     * the moved books swap among the positions they already occupied, so books
     * hidden by the filter keep their place.
     */
    fun saveCustomOrder(reordered: List<Book>) = viewModelScope.launch {
        var slots = reordered.map { it.customOrder }.sorted()
        if (slots.toSet().size != slots.size) slots = reordered.indices.toList()
        val changed = reordered.mapIndexedNotNull { i, b ->
            if (b.customOrder != slots[i]) b.copy(customOrder = slots[i]) else null
        }
        if (changed.isNotEmpty()) dao.updateAll(changed)
    }

    private fun Book.matches(q: String): Boolean =
        title.contains(q, true) || authors.contains(q, true) ||
            (series?.contains(q, true) == true) || (isbn?.contains(q) == true)

    private inline fun <reified T : Enum<T>> enumPref(key: String, default: T): T =
        prefs.getString(key, null)?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default
}
