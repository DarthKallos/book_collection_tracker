package com.example.shelfie.ui

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.example.shelfie.data.pretty
import com.example.shelfie.lookup.BookCandidate
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    scanVm: ScanViewModel,
    libraryVm: LibraryViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by scanVm.state.collectAsState()
    val query by scanVm.query.collectAsState()
    val draft by scanVm.draft.collectAsState()
    val seriesOptions by libraryVm.seriesOptions.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        scanVm.onPhotoTaken(ok)
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scanVm.onImagePicked(uri)
    }

    val openCamera = {
        try {
            takePicture.launch(scanVm.preparePhoto())
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No camera app found", Toast.LENGTH_SHORT).show()
        }
    }
    val scanBarcode = {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_UPC_A)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options)
            .startScan()
            .addOnSuccessListener { code -> code.rawValue?.let { scanVm.onBarcodeScanned(it) } }
            .addOnFailureListener {
                Toast.makeText(
                    context,
                    "The barcode scanner isn't ready yet. Check your connection and try again in a moment.",
                    Toast.LENGTH_LONG,
                ).show()
            }
        Unit
    }
    val openGallery = {
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    // Review page: the book is only added when the user taps Save.
    draft?.let { book ->
        BookEditor(
            initial = book,
            isNew = true,
            seriesOptions = seriesOptions,
            onSave = { edited ->
                if (!saving) {
                    saving = true
                    scope.launch {
                        libraryVm.insertNew(edited)
                        scanVm.markSaved()
                        onSaved()
                    }
                }
            },
            onClose = { scanVm.closeDraft() },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add a book") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (val s = state) {
                ScanState.Idle -> IdleContent(scanBarcode, openCamera, openGallery, query, scanVm::search)
                is ScanState.Working -> Working(s.message)
                is ScanState.Results -> ResultsContent(
                    state = s,
                    photoPath = scanVm.photoPath,
                    query = query,
                    onQueryChange = { scanVm.query.value = it },
                    onSearch = { scanVm.search(query) },
                    onPick = { scanVm.openDraft(it, libraryVm.titleCase.value) },
                    onBarcode = scanBarcode,
                    onRetake = openCamera,
                    onManual = { scanVm.openDraft(null) },
                )
            }
        }
    }
}

@Composable
private fun IdleContent(
    onBarcode: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    query: String,
    onSearch: (String) -> Unit,
) {
    var text by remember { mutableStateOf(query) }
    Column(
        Modifier
            .fillMaxSize()
            .imePadding() // keep everything above the keyboard
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text("Search by title, author or ISBN", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        SearchField(text, { text = it }, { onSearch(text) })

        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f))
            Text(
                "  or scan it  ",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))

        Button(onClick = onBarcode, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Default.QrCodeScanner, null)
            Spacer(Modifier.width(8.dp))
            Text("Scan barcode")
        }
        Text(
            "Most accurate. Use the ISBN barcode on the back cover.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 12.dp),
        )
        FilledTonalButton(onClick = onCamera, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Default.CameraAlt, null)
            Spacer(Modifier.width(8.dp))
            Text("Photograph the cover")
        }
        Text(
            "Take a clear, straight-on photo of the front cover.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 12.dp),
        )
        OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Default.PhotoLibrary, null)
            Spacer(Modifier.width(8.dp))
            Text("Choose a photo from gallery")
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, onSearch: () -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("e.g. Project Hail Mary") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        trailingIcon = {
            IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "Search") }
        },
    )
}

@Composable
private fun Working(message: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(message, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ResultsContent(
    state: ScanState.Results,
    photoPath: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onPick: (BookCandidate) -> Unit,
    onBarcode: () -> Unit,
    onRetake: () -> Unit,
    onManual: () -> Unit,
) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (photoPath != null) {
                AsyncImage(
                    model = File(photoPath),
                    contentDescription = "Your photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 60.dp, height = 90.dp).clip(RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (state.isbn != null) "Found barcode ${state.isbn}" else "Searched for:",
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(4.dp))
                SearchField(query, onQueryChange, onSearch)
            }
        }

        state.message?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (state.candidates.isNotEmpty()) {
            Text(
                "Tap the matching book to review and save it",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.candidates) { c -> CandidateCard(c) { onPick(c) } }
        }

        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmallAction(Icons.Default.QrCodeScanner, "Barcode", onBarcode, Modifier.weight(1f))
            SmallAction(Icons.Default.CameraAlt, "Photo", onRetake, Modifier.weight(1f))
            SmallAction(Icons.Default.Edit, "Manual", onManual, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CandidateCard(c: BookCandidate, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(10.dp)) {
            Box(Modifier.size(width = 56.dp, height = 84.dp).clip(RoundedCornerShape(3.dp))) {
                val authors = c.authors.joinToString(", ")
                val coverModel = rememberCoverModel(c.coverUrl)
                if (coverModel != null) {
                    SubcomposeAsyncImage(
                        model = coverModel,
                        contentDescription = c.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = { GeneratedCover(c.title, authors, compact = true) },
                        error = { GeneratedCover(c.title, authors, compact = true) },
                    )
                } else {
                    GeneratedCover(c.title, authors, compact = true)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (c.authors.isNotEmpty()) {
                    Text(c.authors.joinToString(", "), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                c.series?.let { s ->
                    Text(
                        c.seriesNumber?.let { "$s #${it.pretty()}" } ?: s,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val meta = listOfNotNull(c.publishedDate?.take(4), c.publisher, c.source).joinToString(" · ")
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, maxLines = 1)
    }
}
