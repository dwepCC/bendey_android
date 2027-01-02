package com.bendey.restaurant.core.domain.production

/** Por qué no se puede usar la receta tal como está, o null. El servidor no admite insumos repetidos. */
fun recipeRowsError(rows: List<Pair<Int?, String>>, nameOf: (Int) -> String?): String? {
    if (rows.isEmpty()) return "La receta debe tener al menos un ingrediente"
    val used = mutableSetOf<Int>()
    rows.forEachIndexed { index, (productId, quantity) ->
        if (productId == null) return "Elige el insumo del ingrediente ${index + 1} o quítalo"
        val name = nameOf(productId) ?: "ingrediente ${index + 1}"
        val amount = quantity.replace(",", ".").toDoubleOrNull() ?: 0.0
        if (amount <= 0) return "Escribe una cantidad mayor a 0 para «$name»"
        if (!used.add(productId)) return "«$name» está repetido: déjalo una sola vez con la cantidad total"
    }
    return null
}
