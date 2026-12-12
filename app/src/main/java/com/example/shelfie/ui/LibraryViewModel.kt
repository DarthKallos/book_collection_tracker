package com.example.shelfie.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shelfie.data.AppDatabase
import com.example.shelfie.data.Book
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

    fun update(book: Book) = viewModelScope.launch { dao.update(book) }

    fun delete(book: Book) = viewModelScope.launch {
        dao.delete(book)
        book.photoPath?.let { withContext(Dispatchers.IO) { File(it).delete() } }
    }

    /** Adds a book the user has reviewed and saved. Returns its id. */
    suspend fun insertNew(book: Book): Long =
        dao.insert(book.copy(id = 0, customOrder = dao.nextOrder(), dateAdded = System.currentTimeMillis()))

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
