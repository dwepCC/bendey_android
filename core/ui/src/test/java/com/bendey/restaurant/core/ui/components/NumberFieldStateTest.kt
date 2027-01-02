package com.bendey.restaurant.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberFieldStateTest {
    /** Teclea letra por letra y devuelve cada valor por el estado, como la pantalla. */
    private fun NumberFieldState.write(textToType: String, from: Double): Double {
        var value = from
        textToType.forEach { key ->
            type(text + key)?.let { value = it }
            sync(value)
        }
        return value
    }

    @Test
    fun aCostOfOneFiftyStaysOneFifty() {
        listOf("1.50", "1,50").forEach { typed ->
            val field = NumberFieldState(0.0, minDecimals = 2, blankWhenZero = true)
            assertEquals(1.5, field.write(typed, 0.0), 0.0)
            assertEquals("1.50", field.text)
        }
    }

    @Test
    fun theOneOfAComboLimitCanBeReplaced() {
        val field = NumberFieldState(1.0, allowDecimals = false, emptyValue = 1.0, minValue = 1.0)
        assertNull(field.type(""))
        assertEquals("", field.text)
        assertEquals(3.0, field.write("3", 1.0), 0.0)
        assertEquals("3", field.text)
    }

    @Test
    fun lateEchoesDoNotRewriteTheText() {
        val field = NumberFieldState(0.0)
        field.type("1")
        field.type("15")
        field.sync(1.0)
        assertEquals("15", field.text)
        field.sync(15.0)
        assertEquals("15", field.text)
    }

    @Test
    fun aChangeFromOutsideIsShown() {
        val field = NumberFieldState(1.0)
        field.sync(2.0)
        assertEquals("2", field.text)
    }

    @Test
    fun leavingAnEmptyFieldShowsItsRealValue() {
        val field = NumberFieldState(1.0, emptyValue = 1.0)
        field.type("")
        field.leave()
        assertEquals("1", field.text)
    }
}
