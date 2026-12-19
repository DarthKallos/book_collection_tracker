package com.example.shelfie.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.shelfie.data.Book
import com.example.shelfie.data.ReadStatus
import com.example.shelfie.data.coverModel
import kotlin.math.abs

fun ReadStatus.color(): Color = when (this) {
    ReadStatus.READ -> Color(0xFF2E7D32)
    ReadStatus.UNREAD -> Color(0xFF607D8B)
    ReadStatus.FOR_TRADE -> Color(0xFFE08A00)
    ReadStatus.WANTED -> Color(0xFF1E88E5)
}

private val coverPalette = listOf(
    Color(0xFF6D3B2E), Color(0xFF2F4858), Color(0xFF3F5E3A), Color(0xFF5B3A6E),
    Color(0xFF8A5A1F), Color(0xFF2E3A59), Color(0xFF7A2E3B), Color(0xFF3B5B5B),
)

fun coverColorFor(title: String): Color = coverPalette[abs(title.hashCode()) % coverPalette.size]

/** The book's cover image, or a generated cloth-bound cover if there isn't one. */
@Composable
fun BookCover(book: Book, modifier: Modifier = Modifier, compact: Boolean = false) {
    val model = rememberCoverModel(book.coverModel())
    Box(modifier.clip(RoundedCornerShape(3.dp))) {
        if (model == null) {
            GeneratedCover(book.title, book.authors, compact)
        } else {
            SubcomposeAsyncImage(
                model = model,
                contentDescription = book.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { GeneratedCover(book.title, book.authors, compact) },
                error = { GeneratedCover(book.title, book.authors, compact) },
            )
        }
    }
}

@Composable
fun GeneratedCover(title: String, authors: String, compact: Boolean = false) {
    val base = coverColorFor(title)
    Row(Modifier.fillMaxSize().background(base)) {
        // binding stripe
        Box(Modifier.fillMaxHeight().width(if (compact) 3.dp else 6.dp).background(Color.Black.copy(alpha = 0.25f)))
        Column(
            Modifier.fillMaxSize().padding(if (compact) 3.dp else 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                color = Color(0xFFF7E7C6),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 8.sp else 13.sp,
                lineHeight = if (compact) 9.sp else 15.sp,
                textAlign = TextAlign.Center,
                maxLines = if (compact) 4 else 5,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact && authors.isNotBlank()) {
                Spacer(Modifier.size(6.dp))
                Text(
                    authors.substringBefore(","),
                    color = Color(0xFFF7E7C6).copy(alpha = 0.8f),
                    fontFamily = FontFamily.Serif,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun StatusDot(status: ReadStatus, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(status.color()))
}

/** A small pill showing Read / Unread / For Trade; tap to change. */
@Composable
fun StatusPill(status: ReadStatus, onChange: (ReadStatus) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            shape = RoundedCornerShape(50),
            color = status.color().copy(alpha = 0.14f),
        ) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(status)
                Spacer(Modifier.width(6.dp))
                Text(status.label, style = MaterialTheme.typography.labelMedium, color = status.color())
            }
        }
        StatusMenu(open, status, onDismiss = { open = false }, onSelect = { open = false; onChange(it) })
    }
}

@Composable
fun StatusMenu(
    expanded: Boolean,
    current: ReadStatus,
    onDismiss: () -> Unit,
    onSelect: (ReadStatus) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        ReadStatus.entries.forEach { s ->
            DropdownMenuItem(
                text = { Text(s.label) },
                leadingIcon = { StatusDot(s, 10) },
                trailingIcon = if (s == current) ({ Icon(Icons.Default.Check, null) }) else null,
                onClick = { onSelect(s) },
            )
        }
    }
}

@Composable
fun EmptyState(title: String, message: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.MenuBook, null,
            Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
        )
        Spacer(Modifier.size(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
