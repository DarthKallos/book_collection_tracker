package com.example.shelfie.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.shelfie.data.Book
import com.example.shelfie.data.ReadStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    vm: LibraryViewModel,
    onAddBook: () -> Unit,
    onOpenBook: (Long) -> Unit,
) {
    val all by vm.allBooks.collectAsState()
    val books by vm.books.collectAsState()
    val sort by vm.sort.collectAsState()
    val view by vm.view.collectAsState()
    val filter by vm.filter.collectAsState()
    val query by vm.query.collectAsState()

    var searching by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(searching) { if (searching) focus.requestFocus() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = vm::setQuery,
                            placeholder = { Text("Title, author, series…") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    } else {
                        Column {
                            Text("My Bookshelf")
                            all?.let {
                                Text(
                                    "${it.size} book${if (it.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        searching = !searching
                        if (!searching) vm.setQuery("")
                    }) {
                        Icon(if (searching) Icons.Default.Close else Icons.Default.Search, "Search")
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, "Sort")
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            Text(
                                "Sort by",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            SortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    trailingIcon = if (mode == sort) ({ Icon(Icons.Default.Check, null) }) else null,
                                    onClick = { vm.setSort(mode); sortMenu = false },
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        vm.setView(if (view == ViewMode.LIST) ViewMode.SHELF else ViewMode.LIST)
                    }) {
                        if (view == ViewMode.LIST) Icon(Icons.Default.GridView, "Bookshelf view")
                        else Icon(Icons.AutoMirrored.Filled.ViewList, "List view")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddBook,
                icon = { Icon(Icons.Default.CameraAlt, null) },
                text = { Text("Add book") },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            StatusFilterRow(all.orEmpty(), filter, vm::setFilter)
            val list = books
            when {
                list == null -> Unit // still loading
                all.isNullOrEmpty() -> EmptyState(
                    "Your shelf is empty",
                    "Tap “Add book” and take a photo of a cover. Shelfie will look up the details for you.",
                )
                list.isEmpty() -> EmptyState("No matches", "Try a different filter or search.")
                view == ViewMode.SHELF -> BookshelfView(
                    list, sort,
                    onOpen = { onOpenBook(it.id) },
                    onStatus = { b, s -> vm.setStatus(b, s) },
                )
                else -> BookListView(
                    list, sort,
                    onOpen = { onOpenBook(it.id) },
                    onStatus = { b, s -> vm.setStatus(b, s) },
                    onReorder = { vm.saveCustomOrder(it) },
                )
            }
        }
    }
}

@Composable
private fun StatusFilterRow(all: List<Book>, selected: ReadStatus?, onSelect: (ReadStatus?) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("All (${all.size})") },
        )
        ReadStatus.entries.forEach { s ->
            FilterChip(
                selected = selected == s,
                onClick = { onSelect(if (selected == s) null else s) },
                label = { Text("${s.label} (${all.count { it.status == s }})") },
                leadingIcon = { StatusDot(s) },
            )
        }
    }
}
