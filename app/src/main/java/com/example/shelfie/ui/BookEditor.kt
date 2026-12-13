package com.example.shelfie.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.shelfie.data.Book
import com.example.shelfie.data.ReadStatus
import com.example.shelfie.data.pretty
import com.example.shelfie.data.seriesLabel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Edit
import com.example.shelfie.data.CoverFiles
import kotlin.math.floor

/** A series already on the shelf, offered as a choice when editing a book. */
data class SeriesOption(val name: String, val highestNumber: Double?, val count: Int)

/**
 * Edits a book. Nothing is written until the user taps Save. Leaving with
 * unsaved changes (or leaving a new book that hasn't been added yet) asks first.
 *
 * Used both for a book just found by a scan/search (isNew = true) and for
 * editing a book already in the collection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookEditor(
    initial: Book,
    isNew: Boolean,
    seriesOptions: List<SeriesOption>,
    onSave: (Book) -> Unit,
    onClose: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var title by rememberSaveable(initial) { mutableStateOf(initial.title) }
    var authors by rememberSaveable(initial) { mutableStateOf(initial.authors) }
    var series by rememberSaveable(initial) { mutableStateOf(initial.series.orEmpty()) }
    var seriesNo by rememberSaveable(initial) { mutableStateOf(initial.seriesNumber?.pretty().orEmpty()) }
    var isbn by rememberSaveable(initial) { mutableStateOf(initial.isbn.orEmpty()) }
    var publisher by rememberSaveable(initial) { mutableStateOf(initial.publisher.orEmpty()) }
    var published by rememberSaveable(initial) { mutableStateOf(initial.publishedDate.orEmpty()) }
    var notes by rememberSaveable(initial) { mutableStateOf(initial.notes) }
    var status by rememberSaveable(initial) { mutableStateOf(initial.status) }
    var useOwnPhoto by rememberSaveable(initial) { mutableStateOf(initial.useOwnPhoto) }
    var coverUrl by rememberSaveable(initial) { mutableStateOf(initial.coverUrl) }
    var photoPath by rememberSaveable(initial) { mutableStateOf(initial.photoPath) }
    // Photos taken on this page; removed again if they end up unused
    var newPhotos by rememberSaveable(initial) { mutableStateOf(arrayListOf<String>()) }
    var showCoverPicker by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val edited = initial.copy(
        title = title.trim(),
        authors = authors.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", "),
        series = series.trim().ifBlank { null },
        seriesNumber = seriesNo.trim().replace(',', '.').toDoubleOrNull(),
        isbn = isbn.trim().ifBlank { null },
        publisher = publisher.trim().ifBlank { null },
        publishedDate = published.trim().ifBlank { null },
        notes = notes,
        status = status,
        useOwnPhoto = useOwnPhoto,
        coverUrl = coverUrl,
        photoPath = photoPath,
    )
    val canSave = title.isNotBlank()
    val hasUnsaved = isNew || edited != initial

    fun save() {
        if (!canSave) return
        // Tidy up photos that are no longer used by this book
        newPhotos.filter { it != edited.photoPath }.forEach(CoverFiles::delete)
        if (initial.photoPath != null && initial.photoPath != edited.photoPath) CoverFiles.delete(initial.photoPath)
        onSave(edited)
    }

    fun discard() {
        newPhotos.forEach(CoverFiles::delete)
        onClose()
    }

    fun tryLeave() {
        if (hasUnsaved) confirmLeave = true else discard()
    }

    BackHandler { tryLeave() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "New book" else "Edit book") },
                navigationIcon = {
                    IconButton(onClick = { tryLeave() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    if (onDelete != null) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") }
                    }
                    Button(
                        onClick = { save() },
                        enabled = canSave && hasUnsaved,
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text("Save") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding() // keep the field being typed in above the keyboard
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isNew) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        "Check the details, then tap Save to add this book to your shelf.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }

            Header(edited, onCoverClick = { showCoverPicker = true })

            Text("Status", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ReadStatus.entries.forEachIndexed { i, s ->
                    SegmentedButton(
                        selected = status == s,
                        onClick = { status = s },
                        shape = SegmentedButtonDefaults.itemShape(i, ReadStatus.entries.size),
                        icon = {},
                    ) {
                        Text(s.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("Details", style = MaterialTheme.typography.titleSmall)
            Field("Title", title) { title = it }
            Field("Author(s)", authors, supporting = "Separate multiple authors with commas") { authors = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SeriesField(
                    value = series,
                    options = seriesOptions,
                    onValueChange = { series = it },
                    onPick = { opt ->
                        series = opt.name
                        // Suggest the next number in the series if none is set yet
                        if (seriesNo.isBlank() && opt.highestNumber != null) {
                            seriesNo = (floor(opt.highestNumber) + 1).pretty()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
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

            initial.description?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(4.dp))
                Text("About this book", style = MaterialTheme.typography.titleSmall)
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmLeave) {
        val name = title.trim().ifBlank { "This book" }
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(if (isNew) "Book not saved" else "Unsaved changes") },
            text = {
                Text(
                    if (isNew) "“$name” hasn't been added to your shelf. If you leave now, its info won't be saved."
                    else "Your changes to “$name” won't be saved if you leave now."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmLeave = false; save() }, enabled = canSave) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmLeave = false; discard() }) { Text("Don't save") }
                    TextButton(onClick = { confirmLeave = false }) { Text("Keep editing") }
                }
            },
        )
    }

    if (showCoverPicker) {
        CoverPickerSheet(
            title = title.trim(),
            authors = authors,
            isbn = isbn.trim().ifBlank { null },
            currentCoverUrl = coverUrl,
            originalCoverUrl = initial.coverUrl,
            photoPath = photoPath,
            usingPhoto = photoPath != null && (useOwnPhoto || coverUrl.isNullOrBlank()),
            onPickUrl = { url ->
                coverUrl = url
                useOwnPhoto = false
            },
            onPickPhoto = { useOwnPhoto = true },
            onNewPhoto = { path ->
                newPhotos = ArrayList(newPhotos + path)
                photoPath = path
                useOwnPhoto = true
            },
            onDismiss = { showCoverPicker = false },
        )
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove this book?") },
            text = { Text("“${initial.title}” will be removed from your collection.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** Series text field that offers the series already on the shelf. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeriesField(
    value: String,
    options: List<SeriesOption>,
    onValueChange: (String) -> Unit,
    onPick: (SeriesOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val q = value.trim()
    val matches = options.filter {
        q.isEmpty() || (it.name.contains(q, ignoreCase = true) && !it.name.equals(q, ignoreCase = true))
    }
    val showMenu = expanded && matches.isNotEmpty()

    ExposedDropdownMenuBox(
        expanded = showMenu,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text("Series") },
            placeholder = if (options.isNotEmpty()) ({ Text("Pick or type") }) else null,
            singleLine = true,
            trailingIcon = if (options.isNotEmpty()) ({ ExposedDropdownMenuDefaults.TrailingIcon(expanded = showMenu) }) else null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = showMenu, onDismissRequest = { expanded = false }) {
            matches.forEach { opt ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(opt.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val detail = buildString {
                                append("${opt.count} book${if (opt.count == 1) "" else "s"} on your shelf")
                                opt.highestNumber?.let { append(" · up to #${it.pretty()}") }
                            }
                            Text(
                                detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        onPick(opt)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

@Composable
private fun Header(b: Book, onCoverClick: () -> Unit) {
    Row {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(width = 112.dp, height = 168.dp)
                    .clickable(onClickLabel = "Change cover", onClick = onCoverClick)
            ) {
                BookCover(b, Modifier.fillMaxSize())
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                ) {
                    Icon(
                        Icons.Default.Edit, null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(6.dp).size(16.dp),
                    )
                }
            }
            TextButton(onClick = onCoverClick) { Text("Change cover") }
        }
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                b.title.ifBlank { "Untitled" },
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(b.status)
                Spacer(Modifier.width(6.dp))
                Text(b.status.label, style = MaterialTheme.typography.labelMedium, color = b.status.color())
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
