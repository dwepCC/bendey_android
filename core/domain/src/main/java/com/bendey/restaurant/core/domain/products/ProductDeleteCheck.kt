package com.bendey.restaurant.core.domain.products

/** Combos y recetas que usan un producto: mientras existan, eliminarlo los dejaría incompletos. */
data class ProductDeleteCheck(
    val combos: List<String> = emptyList(),
    val recipes: List<String> = emptyList(),
) {
    /** null = se puede eliminar. */
    fun blockedMessage(): String? {
        val uses = listOfNotNull(describe("combos", combos), describe("recetas", recipes))
        if (uses.isEmpty()) return null
        return "No se puede eliminar porque se usa en:\n${uses.joinToString("\n")}\n\n" +
            "Quítalo primero de ahí. Si solo quieres dejar de venderlo, desactívalo."
    }

    private fun describe(kind: String, names: List<String>): String? {
        if (names.isEmpty()) return null
        val more = names.size - SHOWN
        return "• ${kind.replaceFirstChar(Char::uppercase)}: ${names.take(SHOWN).joinToString()}" +
            if (more > 0) " y $more más" else ""
    }

    private companion object { const val SHOWN = 3 }
}
