package com.bendey.restaurant.core.domain.products

import com.bendey.restaurant.core.domain.catalog.ModifierGroup

/**
 * elbraserito, 4-dic-2026: a un producto que iba en el COMBO MIX le vincularon un grupo obligatorio
 * («elige 3 anticuchos») y el combo dejó de poder venderse sin que nadie lo notara. Antes de guardar,
 * si el cambio agrega un grupo obligatorio y el producto va en combos, se avisa. Mismo texto que Tauri
 * (src/utils/comboImpact.ts).
 */
data class ComboRef(val id: Int, val name: String)

/** Un grupo «traba» la venta si es obligatorio o pide un mínimo. */
fun ModifierGroup.isBlockingGroup(): Boolean = required || minSelect > 0

/** Grupos obligatorios que se agregan al producto (estaban sin vincular y ahora sí). */
fun requiredGroupsAdded(
    beforeIds: Collection<Int>,
    afterIds: Collection<Int>,
    groups: List<ModifierGroup>,
): List<ModifierGroup> {
    val before = beforeIds.toSet()
    val after = afterIds.toSet()
    return groups.filter { it.id in after && it.id !in before && it.isBlockingGroup() }
}

private fun listNames(names: List<String>): String =
    if (names.size <= 1) names.joinToString("") else names.dropLast(1).joinToString(", ") + " y " + names.last()

/** Texto del aviso: qué combos y qué grupos. */
fun comboImpactMessage(combos: List<ComboRef>, groups: List<ModifierGroup>): String {
    val c = listNames(combos.map { it.name })
    val g = listNames(groups.map { "«${it.name}»" })
    val one = combos.size == 1
    val enCombos = if (one) "en el combo $c" else "en los combos $c"
    val esos = if (one) "ese combo" else "esos combos"
    return "Este producto va $enCombos. Desde ahora, al vender $esos el mozo también tendrá que " +
        "elegir $g; si no lo hace, la comanda no sale. ¿Guardar de todos modos?"
}
