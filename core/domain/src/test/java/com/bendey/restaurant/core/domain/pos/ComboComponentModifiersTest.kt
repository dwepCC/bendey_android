package com.bendey.restaurant.core.domain.pos

import com.bendey.restaurant.core.domain.catalog.ModifierGroup
import com.bendey.restaurant.core.domain.catalog.ModifierOption
import com.bendey.restaurant.core.domain.catalog.ModifierSelectionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** elbraserito 4-dic: un plato de combo con «3 anticuchos a elegir» no se podía completar. */
class ComboComponentModifiersTest {
    private val anticuchos = ModifierGroup(
        id = 4,
        name = "Promocion anticuchos",
        required = true,
        selectionMode = ModifierSelectionMode.QUANTITY,
        minSelect = 3,
        maxSelect = 3,
        options = listOf(
            ModifierOption(id = 40, name = "Corazon", extraPrice = 6.0),
            ModifierOption(id = 41, name = "Pollo"),
        ),
    )
    private val parrilla = 204
    private val groups = mapOf(parrilla to listOf(anticuchos))
    private val names = mapOf(parrilla to "PARRILLA DE RES")

    @Test
    fun `dos corazones y un pollo completan el grupo`() {
        var picked = setOptionQuantity(emptyList(), anticuchos, 40, 2)
        picked = setOptionQuantity(picked, anticuchos, 41, 1)
        assertNull(validateComboComponentModifiers(groups, mapOf(parrilla to picked), names))
        val status = modifierQuantityStatus(anticuchos, picked)!!
        assertEquals(3, status.units)
        assertTrue(status.complete)
    }

    @Test
    fun `uno de cada uno avisa en el dialogo con el texto del servidor`() {
        var picked = setOptionQuantity(emptyList(), anticuchos, 40, 1)
        picked = setOptionQuantity(picked, anticuchos, 41, 1)
        assertEquals(
            "PARRILLA DE RES: Elige al menos 3 unidades en «Promocion anticuchos»",
            validateComboComponentModifiers(groups, mapOf(parrilla to picked), names),
        )
    }

    @Test
    fun `la cantidad viaja al servidor`() {
        val picked = setOptionQuantity(emptyList(), anticuchos, 40, 2)
        assertTrue(modifiersToJson(picked).contains("\"quantity\":2"))
    }

    @Test
    fun `un plato sin grupos cargados no se valida en la app`() {
        assertNull(validateComboComponentModifiers(emptyMap(), emptyMap(), emptyMap()))
    }
}
