package com.example.shelfie.lookup

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads a photo of a book on-device with ML Kit.
 * - If an ISBN barcode is visible (back cover), we use it: that's an exact match.
 * - Otherwise we OCR the front cover and keep the largest lines of text,
 *   which are almost always the title and the author's name.
 */
object CoverScanner {

    data class Result(val isbn: String?, val text: String)

    private val noise = listOf(
        "bestseller", "best seller", "bestselling", "best-selling", "new york times",
        "author of", "winner of", "now a major", "sunday times", "usa today",
        "praise for", "foreword by", "introduction by", "translated by", "edition",
        "a novel", "national book", "book club", "soon to be"
    )

    suspend fun scan(context: Context, uri: Uri): Result {
        val image = InputImage.fromFilePath(context, uri)

        val barcodeClient = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13).build()
        )
        val isbn = try {
            barcodeClient.process(image).await()
                .mapNotNull { it.rawValue }
                .firstOrNull { it.length == 13 && (it.startsWith("978") || it.startsWith("979")) }
        } catch (e: Exception) {
            null
        } finally {
            barcodeClient.close()
        }

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val text = try {
            recognizer.process(image).await()
        } finally {
            recognizer.close()
        }

        val bestLines = text.textBlocks
            .flatMap { it.lines }
            .map { clean(it.text) to (it.boundingBox?.height() ?: 0) }
            .filter { (t, _) ->
                t.count(Char::isLetter) >= 2 && noise.none { n -> t.lowercase().contains(n) }
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.lowercase() }
            .take(4)

        return Result(isbn, bestLines.joinToString(" ").take(120))
    }

    private fun clean(s: String): String =
        s.replace(Regex("""[^\p{L}\p{N}'&\- ]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}
