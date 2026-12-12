package com.example.shelfie.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.shelfie.data.Book
import com.example.shelfie.data.ReadStatus
import com.example.shelfie.data.pretty
import com.example.shelfie.data.seriesLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(vm: LibraryViewModel, bookId: Long, onBack: () -> Unit) {
    val book by remember(bookId) { vm.bookFlow(bookId) }.collectAsState(initial = null)
    val b = book
    if (b == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    var title by rememberSaveable(b.id) { mutableStateOf(b.title) }
    var authors by rememberSaveable(b.id) { mutableStateOf(b.authors) }
    var series by rememberSaveable(b.id) { mutableStateOf(b.series.orEmpty()) }
    var seriesNo by rememberSaveable(b.id) { mutableStateOf(b.seriesNumber?.pretty().orEmpty()) }
    var isbn by rememberSaveable(b.id) { mutableStateOf(b.isbn.orEmpty()) }
    var publisher by rememberSaveable(b.id) { mutableStateOf(b.publisher.orEmpty()) }
    var published by rememberSaveable(b.id) { mutableStateOf(b.publishedDate.orEmpty()) }
    var notes by rememberSaveable(b.id) { mutableStateOf(b.notes) }
    var confirmDelete by remember { mutableStateOf(false) }

    val edited = b.copy(
        title = title.trim().ifBlank { b.title },
        authors = authors.trim(),
        series = series.trim().ifBlank { null },
        seriesNumber = seriesNo.trim().replace(',', '.').toDoubleOrNull(),
        isbn = isbn.trim().ifBlank { null },
        publisher = publisher.trim().ifBlank { null },
        publishedDate = published.trim().ifBlank { null },
        notes = notes,
    )
    val dirty = edited != b
    val saveAndLeave = {
        if (dirty) vm.update(edited)
        onBack()
    }
    BackHandler(onBack = saveAndLeave)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Book details") },
                navigationIcon = {
                    IconButton(onClick = saveAndLeave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") }
                    TextButton(onClick = { vm.update(edited) }, enabled = dirty) { Text("Save") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(b)

            if (b.photoPath != null && !b.coverUrl.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Use my photo as the cover", Modifier.weight(1f))
                    Switch(checked = b.useOwnPhoto, onCheckedChange = { vm.update(b.copy(useOwnPhoto = it)) })
                }
            }

            Text("Status", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ReadStatus.entries.forEachIndexed { i, s ->
                    SegmentedButton(
                        selected = b.status == s,
                        onClick = { vm.setStatus(b, s) },
                        shape = SegmentedButtonDefaults.itemShape(i, ReadStatus.entries.size),
                        icon = { StatusDot(s) },
                    ) { Text(s.label) }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("Details", style = MaterialTheme.typography.titleSmall)
            Field("Title", title) { title = it }
            Field("Author(s)", authors, supporting = "Separate multiple authors with commas") { authors = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Series", series, Modifier.weight(1f)) { series = it }
                Field("#", seriesNo, Modifier.width(84.dp), KeyboardType.Decimal) { seriesNo = it }
            }
            Field("ISBN", isbn, keyboard = KeyboardType.Number) { isbn = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Publisher", publisher, Modifier.weight(1f)) { publisher = it }
                Field("Published", published, Modifier.width(120.dp)) { published = it }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (condition, who borrowed it, trade terms…)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )

            b.description?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(4.dp))
                Text("About this book", style = MaterialTheme.typography.titleSmall)
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove this book?") },
            text = { Text("“${b.title}” will be removed from your collection.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(b)
                    onBack()
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Header(b: Book) {
    Row {
        BookCover(b, Modifier.size(width = 112.dp, height = 168.dp))
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                b.title,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
            )
            if (b.authors.isNotBlank()) Text(b.authors, style = MaterialTheme.typography.bodyLarge)
            b.seriesLabel()?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
            val meta = listOfNotNull(
                b.publishedDate?.take(4),
                b.pageCount?.let { "$it pages" },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboard: KeyboardType = KeyboardType.Text,
    supporting: String? = null,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier,
        supportingText = if (supporting != null) ({ Text(supporting) }) else null,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
    )
}
