package com.bendey.restaurant.core.domain.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModifierGroupRulesTest {
    private val form = ModifierGroupFormInput(maxSelect = "1")

    @Test
    fun requiredAndMinimumMoveTogether() {
        assertEquals("1", form.withRequired(true).minSelect)
        assertEquals("2", form.copy(minSelect = "2").withRequired(true).minSelect)
        assertEquals("0", form.copy(minSelect = "2").withRequired(false).minSelect)
        assertTrue(form.withMinSelect(1).required)
        assertFalse(form.copy(required = true).withMinSelect(0).required)
    }

    @Test
    fun limitsMustMakeSense() {
        assertNull(form.limitsError())
        assertNotNull(form.copy(maxSelect = "3").limitsError())
        val many = form.copy(selectionMode = ModifierSelectionMode.MULTIPLE, minSelect = "2")
        assertNotNull(many.limitsError())
        assertNull(many.copy(maxSelect = "0").limitsError())
    }

    @Test
    fun `al pasar a solo una el maximo queda en uno y respeta obligatorio`() {
        val varias = ModifierGroupFormInput(selectionMode = ModifierSelectionMode.MULTIPLE, required = true, minSelect = "2", maxSelect = "4")
        val una = varias.withSelectionMode(ModifierSelectionMode.SINGLE)
        assertEquals("1", una.minSelect)
        assertEquals("1", una.maxSelect)
        assertEquals("0", una.copy(required = false).withSelectionMode(ModifierSelectionMode.MULTIPLE).maxSelect)
    }

    @Test
    fun `elegir el mismo modo no toca los limites`() {
        val varias = ModifierGroupFormInput(selectionMode = ModifierSelectionMode.MULTIPLE, minSelect = "1", maxSelect = "3")
        assertEquals(varias, varias.withSelectionMode(ModifierSelectionMode.MULTIPLE))
        assertEquals("3", varias.withSelectionMode(ModifierSelectionMode.QUANTITY).maxSelect)
    }
}
