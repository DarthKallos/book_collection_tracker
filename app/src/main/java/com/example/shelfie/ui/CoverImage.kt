package com.example.shelfie.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import coil.size.Size
import coil.transform.Transformation

/** Whether covers should have their white borders trimmed (set from Settings). */
val LocalTrimCovers = compositionLocalOf { false }

/** Wraps a cover image source so the white-border trim is applied when it's turned on. */
@Composable
fun rememberCoverModel(model: Any?): Any? {
    val trim = LocalTrimCovers.current
    val context = LocalContext.current
    return remember(model, trim) {
        if (model == null || !trim) model
        else ImageRequest.Builder(context)
            .data(model)
            .transformations(TrimWhitespace)
            .build()
    }
}

/**
 * Crops white (or transparent) margins from around a cover image. Many scanned or
 * publisher covers arrive with a white border that looks odd on the shelf.
 * It leaves the image alone if trimming would remove more than half of it,
 * which protects covers that are mostly white by design.
 */
object TrimWhitespace : Transformation {
    override val cacheKey: String = "trim-whitespace-v1"

    private const val LIGHT = 232      // channel value above which a pixel counts as "white"
    private const val ROW_SHARE = 0.985 // share of a row/column that must be white to trim it

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        if (w < 8 || h < 8) return input
        val px = IntArray(w * h)
        input.getPixels(px, 0, w, 0, 0, w, h)

        fun blank(c: Int): Boolean =
            AndroidColor.alpha(c) < 16 ||
                (AndroidColor.red(c) > LIGHT && AndroidColor.green(c) > LIGHT && AndroidColor.blue(c) > LIGHT)

        fun rowBlank(y: Int): Boolean {
            var n = 0
            val base = y * w
            for (x in 0 until w) if (blank(px[base + x])) n++
            return n >= w * ROW_SHARE
        }

        fun colBlank(x: Int, top: Int, bottom: Int): Boolean {
            var n = 0
            for (y in top..bottom) if (blank(px[y * w + x])) n++
            return n >= (bottom - top + 1) * ROW_SHARE
        }

        var top = 0
        while (top < h - 1 && rowBlank(top)) top++
        var bottom = h - 1
        while (bottom > top && rowBlank(bottom)) bottom--
        var left = 0
        while (left < w - 1 && colBlank(left, top, bottom)) left++
        var right = w - 1
        while (right > left && colBlank(right, top, bottom)) right--

        val newW = right - left + 1
        val newH = bottom - top + 1
        if (newW == w && newH == h) return input
        if (newW < w / 2 || newH < h / 2) return input
        return Bitmap.createBitmap(input, left, top, newW, newH)
    }
}
