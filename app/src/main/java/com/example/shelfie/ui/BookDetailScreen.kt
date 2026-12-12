package com.example.shelfie.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** Opens a book already in the collection for editing. */
@Composable
fun BookDetailScreen(vm: LibraryViewModel, bookId: Long, onBack: () -> Unit) {
    val book by remember(bookId) { vm.bookFlow(bookId) }.collectAsState(initial = null)
    val seriesOptions by vm.seriesOptions.collectAsState()
    val b = book
    if (b == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    BookEditor(
        initial = b,
        isNew = false,
        seriesOptions = seriesOptions,
        onSave = { edited ->
            vm.update(edited)
            onBack()
        },
        onClose = onBack,
        onDelete = {
            vm.delete(b)
            onBack()
        },
    )
}
