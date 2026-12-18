package jp.todocolor.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorUtilsTest {

    @Test
    fun parse() {
        assertEquals(0x3F51B5, ColorUtils.parse("#3f51b5"))
        assertEquals(0x3F51B5, ColorUtils.parse(" 3F51B5 "))
        assertNull(ColorUtils.parse("#FFF"))
        assertNull(ColorUtils.parse("#GGGGGG"))
    }

    @Test
    fun `lighten mixes toward white`() {
        assertEquals("#999999", ColorUtils.lighten("#000000"))
        assertEquals("#FFFFFF", ColorUtils.lighten("#FFFFFF"))
        assertEquals("#000000", ColorUtils.lighten("#000000", amount = 0f))
    }

    @Test
    fun `foreground contrasts with the background`() {
        assertEquals("#000000", ColorUtils.foreground("#F6BF26"))
        assertEquals("#FFFFFF", ColorUtils.foreground("#3F51B5"))
    }
}
