package com.example.shelfie.ui

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.shelfie.data.Book
import com.example.shelfie.data.ReadStatus
import com.example.shelfie.data.coverModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

private data class SpineShelf(val label: String?, val books: List<Pair<Book, SpineSize>>)
private data class SpineSize(val width: Dp, val height: Dp)

/**
 * Spine Mode: books stand spine-out like on a real shelf. Each spine shows as much
 * of the title as fits, plus the author. Spine thickness follows the page count when
 * it's known, and the color is taken from the book's cover.
 * Tap a spine to open the book; long-press to change its status.
 */
@Composable
fun SpineShelfView(
    books: List<Book>,
    sort: SortMode,
    onOpen: (Book) -> Unit,
    onStatus: (Book, ReadStatus) -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(wallTop, wallBottom)))
    ) {
        val sidePad = 12.dp
        val gap = 2.dp
        val usable = maxWidth - sidePad * 2

        val shelves = remember(books, sort, usable) {
            val labelled = sort == SortMode.AUTHOR || sort == SortMode.SERIES
            val groups = if (labelled) books.groupBy { groupLabel(it, sort) } else mapOf(null to books)
            groups.flatMap { (label, group) ->
                // Fill each shelf left to right until the next spine won't fit
                val rows = mutableListOf<MutableList<Pair<Book, SpineSize>>>()
                var rowWidth = 0.dp
                group.forEach { b ->
                    val size = spineSize(b)
                    if (rows.isEmpty() || rowWidth + size.width > usable) {
                        rows += mutableListOf<Pair<Book, SpineSize>>()
                        rowWidth = 0.dp
                    }
                    rows.last() += b to size
                    rowWidth += size.width + gap
                }
                rows.mapIndexed { i, row -> SpineShelf(if (i == 0) label else null, row) }
            }
        }

        LazyColumn(contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp)) {
            items(shelves) { shelf ->
                Column(Modifier.fillMaxWidth()) {
                    shelf.label?.let { Plaque(it, Modifier.padding(start = sidePad, bottom = 6.dp, top = 4.dp)) }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = sidePad),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        shelf.books.forEach { (book, size) -> Spine(book, size, onOpen, onStatus) }
                    }
                    ShelfPlank()
                }
            }
        }
    }
}

/** Thickness from page count (when known); height varies a little per book. */
private fun spineSize(b: Book): SpineSize {
    val h = abs(b.title.hashCode())
    val width = b.pageCount?.let { (16 + it / 18).coerceIn(22, 50) } ?: (24 + h % 14)
    val height = 150 + (h / 7) % 46
    return SpineSize(width.dp, height.dp)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Spine(
    book: Book,
    size: SpineSize,
    onOpen: (Book) -> Unit,
    onStatus: (Book, ReadStatus) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val base = rememberSpineColor(book)
    val ink = if (base.luminance() > 0.45f) Color(0xFF241710) else Color(0xFFF7EBD3)
    val dark = lerp(base, Color.Black, 0.35f)
    val light = lerp(base, Color.White, 0.12f)
    val author = spineAuthor(book)

    Box(
        Modifier
            .width(size.width)
            .height(size.height)
            .alpha(if (book.status == ReadStatus.WANTED) 0.5f else 1f)
            .shadow(3.dp, RoundedCornerShape(2.dp))
            // rounded-spine shading
            .background(Brush.horizontalGradient(listOf(dark, base, light, base, dark)))
            .combinedClickable(onClick = { onOpen(book) }, onLongClick = { menu = true })
    ) {
        // decorative bands near the top and bottom, like a printed spine
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                .fillMaxWidth().height(1.5.dp).background(ink.copy(alpha = 0.35f))
        )
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                .fillMaxWidth().height(1.5.dp).background(ink.copy(alpha = 0.35f))
        )
        // status band: green = read, orange = for trade, blue = wanted
        if (book.status != ReadStatus.UNREAD) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 13.dp)
                    .fillMaxWidth().height(5.dp).background(book.status.color())
            )
        }

        // Title then author, reading top to bottom like an English-language spine
        Box(Modifier.fillMaxSize().padding(top = 14.dp, bottom = 22.dp, start = 2.dp, end = 2.dp)) {
            Row(
                Modifier.vertical().rotate(90f).fillMaxSize().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val wide = size.width >= 38.dp
                Text(
                    book.title.ifBlank { "Untitled" },
                    color = ink,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (wide) 11.sp else 10.sp,
                    lineHeight = 12.sp,
                    maxLines = if (wide) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (author.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        author,
                        color = ink.copy(alpha = 0.85f),
                        fontFamily = FontFamily.Serif,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 72.dp),
                    )
                }
            }
        }

        StatusMenu(menu, book.status, onDismiss = { menu = false }, onSelect = { menu = false; onStatus(book, it) })
    }
}

/** Real spines usually show the author's surname; use the full name when it's short. */
private fun spineAuthor(b: Book): String {
    val full = b.primaryAuthor()
    return if (full.length <= 14) full else full.split(" ").lastOrNull { it.isNotBlank() }.orEmpty()
}

/** Lays a child out sideways: swaps width and height so it can be rotated 90°. */
private fun Modifier.vertical(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        Constraints(
            minWidth = constraints.minHeight,
            maxWidth = constraints.maxHeight,
            minHeight = constraints.minWidth,
            maxHeight = constraints.maxWidth,
        )
    )
    layout(placeable.height, placeable.width) {
        placeable.place(
            x = -(placeable.width - placeable.height) / 2,
            y = -(placeable.height - placeable.width) / 2,
        )
    }
}

// ---- spine color from the cover ---------------------------------------------

private val spineColorCache = ConcurrentHashMap<String, Color>()

@Composable
private fun rememberSpineColor(book: Book): Color {
    val model = book.coverModel()
    val key = model?.toString()
    val fallback = coverColorFor(book.title)
    var color by remember(key) { mutableStateOf(key?.let { spineColorCache[it] } ?: fallback) }
    val context = LocalContext.current

    LaunchedEffect(key) {
        if (key == null || spineColorCache.containsKey(key)) return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(model)
            .size(32)
            .allowHardware(false)
            .build()
        val bitmap = ((context.imageLoader.execute(request) as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
            ?: return@LaunchedEffect
        val found = withContext(Dispatchers.Default) { dominantColor(bitmap) } ?: return@LaunchedEffect
        spineColorCache[key] = found
        color = found
    }
    return color
}

/** Most common color in the image, ignoring near-white borders. */
private fun dominantColor(bmp: Bitmap): Color? {
    val w = bmp.width
    val h = bmp.height
    if (w == 0 || h == 0) return null
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    val counts = HashMap<Int, IntArray>() // bucket -> [count, rSum, gSum, bSum]
    for (c in px) {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        if (r > 235 && g > 235 && b > 235) continue
        val bucket = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
        val acc = counts.getOrPut(bucket) { IntArray(4) }
        acc[0]++; acc[1] += r; acc[2] += g; acc[3] += b
    }
    val best = counts.values.maxByOrNull { it[0] } ?: return null
    return Color(best[1] / best[0], best[2] / best[0], best[3] / best[0])
}
