package com.bendey.restaurant.core.domain.products

import com.bendey.restaurant.core.domain.catalog.ModifierGroup
import com.bendey.restaurant.core.domain.catalog.ModifierSelectionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComboImpactTest {
    private fun g(id: Int, name: String, required: Boolean, minSelect: Int = 0) =
        ModifierGroup(id, name, required, ModifierSelectionMode.SINGLE, minSelect, 0, emptyList())

    private val salsas = g(1, "SALSAS", false)
    private val anticuchos = g(4, "Promocion anticuchos", true, 3)
    private val termino = g(5, "Término", false, 1)

    @Test
    fun soloCuentaLosObligatoriosQueSeAgregan() {
        assertEquals(listOf(4, 5), requiredGroupsAdded(listOf(1), listOf(1, 4, 5), listOf(salsas, anticuchos, termino)).map { it.id })
    }

    @Test
    fun unObligatorioQueYaEstabaNoVuelveAAvisar() {
        assertEquals(emptyList<ModifierGroup>(), requiredGroupsAdded(listOf(4), listOf(4, 1), listOf(salsas, anticuchos)))
    }

    @Test
    fun elTextoNombraCombosYGrupos() {
        assertEquals(
            "Este producto va en el combo COMBO MIX. Desde ahora, al vender ese combo el mozo también tendrá que " +
                "elegir «Promocion anticuchos»; si no lo hace, la comanda no sale. ¿Guardar de todos modos?",
            comboImpactMessage(listOf(ComboRef(1, "COMBO MIX")), listOf(anticuchos)),
        )
        assertTrue(
            comboImpactMessage(listOf(ComboRef(1, "COMBO MIX"), ComboRef(2, "FAMILIAR")), listOf(anticuchos, termino))
                .contains("en los combos COMBO MIX y FAMILIAR. Desde ahora, al vender esos combos"),
        )
    }
}
