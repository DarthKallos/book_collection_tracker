package com.example.shelfie.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleCaseTest {

    private fun check(input: String, expected: String) = assertEquals(expected, TitleCase.apply(input))

    @Test fun lowercaseTitle() =
        check("the lord of the rings: the fellowship of the ring", "The Lord of the Rings: The Fellowship of the Ring")

    @Test fun allCapsTitle() =
        check("HARRY POTTER AND THE PRISONER OF AZKABAN", "Harry Potter and the Prisoner of Azkaban")

    @Test fun keepsDeliberateCasing() =
        check("steve jobs and the iPhone at NASA", "Steve Jobs and the iPhone at NASA")

    @Test fun lastWordCapitalized() = check("what dreams are made of", "What Dreams Are Made Of")

    @Test fun hyphenated() = check("the self-help guide to out-of-body travel", "The Self-Help Guide to Out-of-Body Travel")

    @Test fun romanNumerals() = check("rocky ii: the novel part iv", "Rocky II: The Novel Part IV")

    @Test fun allCapsRoman() = check("WORLD WAR II", "World War II")

    @Test fun apostrophesAndQuotes() =
        check("\"don't panic\" and the hitchhiker's guide", "\"Don't Panic\" and the Hitchhiker's Guide")

    @Test fun pronounI() = check("i, robot", "I, Robot")

    @Test fun numbers() = check("1984", "1984")

    @Test fun extraSpaces() = check("  a   tale of  two cities ", "A Tale of Two Cities")

    @Test fun empty() = check("   ", "")
}
