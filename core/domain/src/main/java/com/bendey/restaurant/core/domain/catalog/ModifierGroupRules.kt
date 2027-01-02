package com.bendey.restaurant.core.domain.catalog

/**
 * «Obligatorio» y «Mínimo» dicen lo mismo: el servidor solo mira el mínimo cuando hay algún límite.
 * Se mueven juntos para que lo que se ve sea lo que se guarda.
 */
fun ModifierGroupFormInput.withRequired(value: Boolean): ModifierGroupFormInput = copy(
    required = value,
    minSelect = when {
        !value -> "0"
        (minSelect.toIntOrNull() ?: 0) < 1 -> "1"
        else -> minSelect
    },
)

fun ModifierGroupFormInput.withMinSelect(value: Int): ModifierGroupFormInput =
    copy(minSelect = value.toString(), required = value > 0)

/** Siempre queda al menos una fila donde escribir. */
fun ModifierGroupFormInput.withoutOption(index: Int): ModifierGroupFormInput =
    copy(options = options.filterIndexed { i, _ -> i != index }.ifEmpty { listOf(ModifierOption(name = "")) })

/** «Solo una» no necesita límites; al pasar a «Varias» el máximo 1 dejaría elegir una sola. */
fun ModifierGroupFormInput.withSelectionMode(mode: ModifierSelectionMode): ModifierGroupFormInput = when {
    mode == selectionMode -> this
    mode == ModifierSelectionMode.SINGLE -> copy(selectionMode = mode, minSelect = if (required) "1" else "0", maxSelect = "1")
    selectionMode == ModifierSelectionMode.SINGLE -> copy(selectionMode = mode, maxSelect = "0")
    else -> copy(selectionMode = mode)
}

fun ComboSlot.withSelectionMode(mode: ModifierSelectionMode): ComboSlot =
    if (mode == ModifierSelectionMode.SINGLE && mode != selectionMode) copy(selectionMode = mode, minPick = 1, maxPick = 1)
    else copy(selectionMode = mode)

fun ModifierGroupFormInput.limitsError(): String? {
    val min = minSelect.toIntOrNull() ?: 0
    val max = maxSelect.toIntOrNull() ?: 0
    return when {
        selectionMode == ModifierSelectionMode.SINGLE && (min > 1 || max > 1) ->
            "Con «${ModifierSelectionMode.SINGLE.label}» el cliente no puede elegir más. Cambia a «${ModifierSelectionMode.MULTIPLE.label}»"
        max in 1 until min -> "El máximo no puede ser menor que el mínimo"
        else -> null
    }
}
