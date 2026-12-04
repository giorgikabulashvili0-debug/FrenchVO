package com.okult.voice
import org.junit.Assert.*
import org.junit.Test
class RyanChunkTest {
    @Test fun longNarrationKeepsEveryWord() {
        val text = (1..5000).joinToString(" ") { "word$it" }
        val chunks = RyanEngine.splitText(text)
        assertEquals(text, chunks.joinToString(" "))
        assertTrue(chunks.all { it.length <= 220 })
    }
    @Test fun sentencesRemainTogetherWherePossible() {
        val sentence = "Here is a complete English sentence. "
        val chunks = RyanEngine.splitText(sentence.repeat(60))
        assertTrue(chunks.dropLast(1).all { it.trimEnd().endsWith(".") })
    }
    @Test fun textWithoutSpacesAlwaysFinishes() {
        val text = "é".repeat(30000)
        val chunks = RyanEngine.splitText(text)
        assertEquals(text, chunks.joinToString(""))
        assertEquals(137, chunks.size)
    }
}
