package com.auralis.offlineplayer

import com.auralis.offlineplayer.core.metadata.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {
    @Test
    fun parsesAndSortsSynchronizedLines() {
        val lines = LrcParser.parse("[00:12.50]Second\n[00:04.00]First\n")
        assertEquals(listOf("First", "Second"), lines.map { it.text })
        assertEquals(0, LrcParser.activeLineIndex(lines, 5_000L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 13_000L))
    }
}
