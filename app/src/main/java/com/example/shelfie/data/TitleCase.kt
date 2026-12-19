package com.example.shelfie.data

/**
 * Converts titles to Title Case: "the lord of the rings" -> "The Lord of the Rings".
 *
 * - Small words (a, of, the, in…) stay lowercase unless they start or end the
 *   title or follow a colon or dash.
 * - Words with deliberate capitals (iPhone, McDonald, NASA) are left alone,
 *   unless the whole title is in capitals, which is common in book databases.
 * - Roman numerals stay uppercase (Book II).
 */
object TitleCase {

    private val smallWords = setOf(
        "a", "an", "the", "and", "but", "or", "nor", "for", "so", "yet",
        "as", "at", "by", "in", "of", "off", "on", "per", "to", "up", "via", "vs", "v",
    )
    private val roman = Regex("^(?=[ivxlc]+$)c{0,3}(xc|xl|l?x{0,3})(ix|iv|v?i{0,3})$")

    fun apply(text: String): String {
        val clean = text.trim().replace(Regex("""\s+"""), " ")
        if (clean.isEmpty()) return ""
        val letters = clean.filter(Char::isLetter)
        val allCaps = letters.length > 1 && letters.all(Char::isUpperCase)

        val words = clean.split(" ")
        return words.mapIndexed { i, raw ->
            val word = if (allCaps) raw.lowercase() else raw
            val core = word.lowercase().trim { !it.isLetterOrDigit() }
            val startsPhrase = i == 0 || words[i - 1].let { it.endsWith(":") || it == "-" || it == "—" || it == "–" }
            val endsTitle = i == words.lastIndex

            when {
                // Roman numerals (II, IV, XII) and the pronoun "I"
                core.isNotEmpty() && roman.matches(core) && (core.length > 1 || core == "i") ->
                    word.uppercase()
                // Deliberate internal capitals (iPhone, McDonald, NASA): keep as written
                !allCaps && word.drop(1).any(Char::isUpperCase) -> word
                !startsPhrase && !endsTitle && core in smallWords -> word.lowercase()
                // Hyphenated words: capitalize each part except small words inside (Out-of-Body)
                else -> word.split("-").mapIndexed { j, part ->
                    val partCore = part.lowercase().trim { !it.isLetterOrDigit() }
                    if (j > 0 && partCore in smallWords) part.lowercase() else capitalizeFirstLetter(part)
                }.joinToString("-")
            }
        }.joinToString(" ")
    }

    private fun capitalizeFirstLetter(part: String): String {
        val idx = part.indexOfFirst(Char::isLetter)
        if (idx < 0) return part
        return part.substring(0, idx) + part[idx].uppercaseChar() + part.substring(idx + 1)
    }
}
