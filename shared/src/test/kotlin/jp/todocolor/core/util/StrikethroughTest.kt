package jp.todocolor.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class StrikethroughTest {

    @Test
    fun `strikes every character but whitespace`() {
        assertEquals("a̶ b̶", "a b".strikethrough())
    }

    @Test
    fun `keeps surrogate pairs intact`() {
        assertEquals("😀̶", "😀".strikethrough())
    }
}
