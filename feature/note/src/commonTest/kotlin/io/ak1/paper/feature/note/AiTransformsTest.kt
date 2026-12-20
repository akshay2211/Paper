package io.ak1.paper.feature.note

import io.ak1.paper.feature.note.editor.cleanTitle
import io.ak1.paper.feature.note.editor.parseActionItems
import io.ak1.paper.feature.note.editor.summaryLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AiTransformsTest {

    @Test
    fun actionItemsStripBulletsNumbersAndCheckboxes() {
        val parsed = parseActionItems(
            """
            - Buy milk
            * Call Sam
            1. Book flights
            2) Pack bags
            [ ] Water plants
            """.trimIndent(),
        )
        assertEquals(listOf("Buy milk", "Call Sam", "Book flights", "Pack bags", "Water plants"), parsed)
    }

    @Test
    fun actionItemsDropNoneAndBlanksAndCapAtTen() {
        assertTrue(parseActionItems("NONE").isEmpty())
        assertTrue(parseActionItems("  \n\n").isEmpty())
        val many = (1..15).joinToString("\n") { "item $it" }
        assertEquals(10, parseActionItems(many).size)
    }

    @Test
    fun titleCleansQuotesHashesAndTakesFirstLine() {
        assertEquals("Weekend trip", cleanTitle("\"Weekend trip\"\nextra"))
        assertEquals("Trip plan", cleanTitle("# Trip plan"))
        assertEquals("", cleanTitle("   \n "))
    }

    @Test
    fun summarySplitsIntoNonBlankLines() {
        assertEquals(
            listOf("First sentence.", "Second one."),
            summaryLines("First sentence.\n\n  Second one.  \n"),
        )
    }
}
