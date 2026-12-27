package com.mohamedbenzraidi.proconnect.ui.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatAnswerTest {

    /** Texte affiché, avec les passages en gras entre crochets. */
    private fun shown(text: String): String {
        val answer = formatAnswer(text)
        val result = StringBuilder(answer.text)
        answer.spanStyles.sortedByDescending { it.start }.forEach {
            assertTrue("style en gras", (it.item.fontWeight?.weight ?: 0) >= 600)
            result.insert(it.end, ']').insert(it.start, '[')
        }
        return result.toString()
    }

    @Test
    fun headingsAreBoldWithoutTheirMarks() {
        assertEquals("[Vos atouts]", shown("# Vos atouts"))
        assertEquals("[Vos atouts]\nTexte", shown("### Vos atouts\nTexte"))
        assertEquals("#Kotlin", shown("#Kotlin"))
        assertEquals("C# et Java", shown("C# et Java"))
    }

    @Test
    fun bulletsKeepTheirIndentation() {
        assertEquals("Liste :\n• un\n• deux\n  • trois\n• quatre", shown("Liste :\n* un\n- deux\n  - trois\n+ quatre"))
        assertEquals("1. un\n2. deux", shown("1. un\n2. deux"))
        assertEquals("-5 degrés", shown("-5 degrés"))
    }

    @Test
    fun boldWorksInsideAnyLine() {
        assertEquals("Un [point fort] et [un autre].", shown("Un **point fort** et **un autre**."))
        assertEquals("• [Kotlin] : à approfondir", shown("*   **Kotlin** : à approfondir"))
        assertEquals("[Entretien] : préparez-vous", shown("**Entretien** : préparez-vous"))
    }

    @Test
    fun inlineCodeAndItalicsLoseTheirMarks() {
        assertEquals("Lancez git status puis lisez", shown("Lancez `git status` puis lisez"))
        assertEquals("a*b*c", shown("`a*b*c`"))
        assertEquals("C'est vraiment utile", shown("C'est *vraiment* utile"))
    }

    @Test
    fun separatorsAreRemoved() {
        for (rule in listOf("---", "***", "___", "* * *", " ----- ")) assertEquals(rule, "Avant\nAprès", shown("Avant\n$rule\nAprès"))
        assertEquals("Avant\n--\nAprès", shown("Avant\n--\nAprès"))
    }

    @Test
    fun loneMarksAreKept() {
        for (text in listOf("2 * 3 = 6", "2 * 3 * 4", "2*3*4", "snake_case_name et __init__", "note*", "un ` seul", "Un **gras jamais fermé")) {
            assertEquals(text, shown(text))
        }
    }

    @Test
    fun unclosedBoldDoesNotSpreadToTheNextLine() = assertEquals("Un **début\nfin** ici", shown("Un **début\nfin** ici"))

    @Test
    fun surroundingBlankLinesAreRemovedButParagraphsAreKept() {
        assertEquals("Un\n\nDeux", shown("\n\nUn\r\n\r\nDeux\n\n"))
        assertEquals("", shown("  \n"))
    }

    @Test
    fun marksInsideBoldAreRemoved() {
        assertEquals("[Utilisez git]", shown("**Utilisez `git`**"))
        assertEquals("[important]", shown("***important***"))
    }
}
