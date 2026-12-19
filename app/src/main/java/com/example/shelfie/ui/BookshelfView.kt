package com.example.shelfie.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shelfie.data.Book
import com.example.shelfie.data.ReadStatus
import kotlin.math.abs

private data class Shelf(val label: String?, val books: List<Book>)

internal val wallTop = Color(0xFF4A3227)
internal val wallBottom = Color(0xFF2E1F18)
private val plankColors = listOf(Color(0xFFB08968), Color(0xFF8B5E3C), Color(0xFF5E3B22))
private val brass = Color(0xFFD8B46A)

/**
 * Books stand on wooden shelves, cover-out. When sorted by author or series,
 * each author/series starts a new shelf with a little brass label.
 * Tap a book to open it; long-press to change its status.
 */
@Composable
fun BookshelfView(
    books: List<Book>,
    sort: SortMode,
    columns: Int,
    onOpen: (Book) -> Unit,
    onStatus: (Book, ReadStatus) -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(wallTop, wallBottom)))
    ) {
        val sidePad = 14.dp
        val gap = 8.dp
        val usable = maxWidth - sidePad * 2
        val perRow = columns.coerceIn(3, 6)
        val bookWidth = (usable - gap * (perRow - 1)) / perRow

        val shelves = remember(books, sort, perRow) {
            val labelled = sort == SortMode.AUTHOR || sort == SortMode.SERIES
            val groups = if (labelled) books.groupBy { groupLabel(it, sort) } else mapOf(null to books)
            groups.flatMap { (label, group) ->
                group.chunked(perRow).mapIndexed { i, row -> Shelf(if (i == 0) label else null, row) }
            }
        }

        LazyColumn(contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp)) {
            items(shelves) { shelf ->
                ShelfRow(shelf, bookWidth, gap, sidePad, onOpen, onStatus)
            }
        }
    }
}

@Composable
private fun ShelfRow(
    shelf: Shelf,
    bookWidth: Dp,
    gap: Dp,
    sidePad: Dp,
    onOpen: (Book) -> Unit,
    onStatus: (Book, ReadStatus) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        shelf.label?.let { Plaque(it, Modifier.padding(start = sidePad, bottom = 6.dp, top = 4.dp)) }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = sidePad)
                .height(bookWidth * 1.5f + 6.dp),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.Bottom,
        ) {
            shelf.books.forEach { book ->
                // Slight height variation so the shelf looks natural
                val scale = 0.9f + (abs(book.title.hashCode()) % 10) / 100f
                ShelfBook(
                    book,
                    Modifier.width(bookWidth).height(bookWidth * 1.5f * scale),
                    onOpen,
                    onStatus,
                )
            }
        }
        ShelfPlank()
    }
}

/** A wooden plank with its shadow on the wall. */
@Composable
internal fun ShelfPlank() {
    Box(Modifier.fillMaxWidth().height(14.dp).background(Brush.verticalGradient(plankColors)))
    Box(
        Modifier.fillMaxWidth().height(8.dp).background(
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))
        )
    )
    Spacer(Modifier.height(10.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfBook(
    book: Book,
    modifier: Modifier,
    onOpen: (Book) -> Unit,
    onStatus: (Book, ReadStatus) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box(
        modifier
            .shadow(6.dp, RoundedCornerShape(3.dp))
            .combinedClickable(onClick = { onOpen(book) }, onLongClick = { menu = true })
    ) {
        // Wanted books aren't owned yet, so they appear faded on the shelf
        BookCover(
            book,
            Modifier.fillMaxSize().then(
                if (book.status == ReadStatus.WANTED) Modifier.alpha(0.5f) else Modifier
            ),
        )

        when (book.status) {
            ReadStatus.READ -> Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(18.dp)
                    .background(ReadStatus.READ.color(), CircleShape)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Check, "Read", tint = Color.White, modifier = Modifier.size(12.dp))
            }
            ReadStatus.FOR_TRADE, ReadStatus.WANTED -> Text(
                if (book.status == ReadStatus.WANTED) "WANTED" else "FOR TRADE",
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(book.status.color().copy(alpha = 0.92f))
                    .padding(vertical = 2.dp),
                textAlign = TextAlign.Center,
            )
            ReadStatus.UNREAD -> Unit
        }

        StatusMenu(menu, book.status, onDismiss = { menu = false }, onSelect = { menu = false; onStatus(book, it) })
    }
}

@Composable
internal fun Plaque(text: String, modifier: Modifier = Modifier) {
    Surface(color = brass, shape = RoundedCornerShape(3.dp), shadowElevation = 2.dp, modifier = modifier) {
        Text(
            text,
            color = Color(0xFF3B2414),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}
