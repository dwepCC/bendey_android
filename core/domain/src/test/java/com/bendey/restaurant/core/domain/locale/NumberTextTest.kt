package com.bendey.restaurant.core.domain.locale

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NumberTextTest {
    @Test
    fun keepsWhatIsTyped() {
        listOf("", "1", "1.", "1.5", "1.50", "0.", ".5").forEach { assertEquals(it, NumberText.accept(it)) }
        assertEquals("1.50", NumberText.accept("1,50"))
    }

    @Test
    fun rejectsWhatIsNotANumber() {
        listOf("1.2.3", "-1", "a", "1e5").forEach { assertNull(NumberText.accept(it)) }
        assertNull(NumberText.accept("1.5", allowDecimals = false))
    }

    @Test
    fun parses() {
        assertEquals(1.5, NumberText.parse("1,50"))
        assertEquals(1.0, NumberText.parse("1."))
        assertNull(NumberText.parse(""))
        assertNull(NumberText.parse("."))
    }

    @Test
    fun formats() {
        assertEquals("1.50", NumberText.format(1.5, minDecimals = 2))
        assertEquals("100", NumberText.format(100.0))
        assertEquals("0", NumberText.format(0.0))
        assertEquals("0.0045", NumberText.format(0.0045, minDecimals = 2))
    }
}
