package com.example.shelfie.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.shelfie.BuildConfig
import com.example.shelfie.data.Exporter
import com.example.shelfie.data.ReadStatus
import com.example.shelfie.update.UpdateViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: LibraryViewModel, updateVm: UpdateViewModel, onBack: () -> Unit) {
    val columns by vm.shelfColumns.collectAsState()
    val titleCase by vm.titleCase.collectAsState()
    val trimCovers by vm.trimCovers.collectAsState()
    val allBooks by vm.allBooks.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var exportList by remember { mutableStateOf<ReadStatus?>(null) }
    var confirmTitleCase by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var sliderValue by remember(columns) { mutableIntStateOf(columns) }

    fun listName(status: ReadStatus?) = status?.label ?: "All books"

    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = vm.writeCsv(uri, exportList)
                Toast.makeText(
                    context,
                    if (ok) "Saved ${listName(exportList)}" else "Couldn't save the file",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // ---- Display -------------------------------------------------------
            Section("Display") {
                Text("Books per shelf", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "How many covers sit side by side in Bookshelf view: $sliderValue",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = sliderValue.toFloat(),
                    onValueChange = { sliderValue = it.roundToInt() },
                    onValueChangeFinished = { vm.setShelfColumns(sliderValue) },
                    valueRange = 3f..6f,
                    steps = 2,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    (3..6).forEach { Text("$it", style = MaterialTheme.typography.labelSmall) }
                }
                Spacer(Modifier.height(12.dp))
                SwitchRow(
                    title = "Trim white borders from covers",
                    detail = "Crops the white margins some cover images come with.",
                    checked = trimCovers,
                    onChange = vm::setTrimCovers,
                )
            }

            // ---- Adding books ----------------------------------------------------
            Section("Titles") {
                SwitchRow(
                    title = "Use Title Case for titles",
                    detail = "“the name of the wind” becomes “The Name of the Wind” when a book is saved.",
                    checked = titleCase,
                    onChange = vm::setTitleCase,
                )
                if (titleCase && !allBooks.isNullOrEmpty()) {
                    OutlinedButton(onClick = { confirmTitleCase = true }) {
                        Text("Apply to books already on my shelf")
                    }
                }
            }

            // ---- Export ----------------------------------------------------------
            Section("Export") {
                Text(
                    "Save a list as a spreadsheet file, or share it as text (handy for sending your For Trade list).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val books = allBooks.orEmpty()
                    FilterChip(
                        selected = exportList == null,
                        onClick = { exportList = null },
                        label = { Text("All (${books.size})") },
                    )
                    ReadStatus.entries.forEach { s ->
                        FilterChip(
                            selected = exportList == s,
                            onClick = { exportList = s },
                            label = { Text("${s.label} (${books.count { it.status == s }})") },
                            leadingIcon = { StatusDot(s) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        saveCsv.launch("Shelfie - ${listName(exportList)}.csv")
                    }) {
                        Icon(Icons.Default.Save, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save CSV")
                    }
                    OutlinedButton(onClick = {
                        scope.launch {
                            val list = vm.booksForExport(exportList)
                            if (list.isEmpty()) {
                                Toast.makeText(context, "That list is empty", Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "My books: ${listName(exportList)}")
                                putExtra(Intent.EXTRA_TEXT, Exporter.text(list, listName(exportList)))
                            }
                            context.startActivity(Intent.createChooser(send, "Share list"))
                        }
                    }) {
                        Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share as text")
                    }
                }
            }

            // ---- About -----------------------------------------------------------
            Section("About") {
                Text("Shelfie", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        enabled = !checking && BuildConfig.GITHUB_REPO.isNotBlank(),
                        onClick = {
                            scope.launch {
                                checking = true
                                val found = updateVm.checkNow()
                                checking = false
                                if (!found) {
                                    Toast.makeText(context, "No newer version found", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    ) {
                        if (checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.SystemUpdate, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check for updates")
                    }
                    if (BuildConfig.GITHUB_REPO.isNotBlank()) {
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.GITHUB_REPO}"))
                                )
                            }
                        }) {
                            Icon(Icons.Default.Code, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Source")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Book details from Google Books and Open Library. Covers and barcodes are read on your " +
                        "phone with Google ML Kit. Your collection is stored only on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmTitleCase) {
        AlertDialog(
            onDismissRequest = { confirmTitleCase = false },
            title = { Text("Change existing titles?") },
            text = { Text("Every title on your shelf will be converted to Title Case. This can't be undone automatically.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmTitleCase = false
                    scope.launch {
                        val n = vm.applyTitleCaseToAll()
                        Toast.makeText(
                            context,
                            if (n == 0) "All titles were already in Title Case" else "Updated $n title${if (n == 1) "" else "s"}",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }) { Text("Convert") }
            },
            dismissButton = { TextButton(onClick = { confirmTitleCase = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(12.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    Column(content = content)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider()
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
