package com.bendey.restaurant.feature.caja

data class CashMovementCategoryOption(
    val value: String,
    val label: String,
)

val incomeMovementCategories = listOf(
    CashMovementCategoryOption("ingreso_manual", "Ingreso manual"),
    CashMovementCategoryOption("venta_efectivo", "Venta (efectivo manual)"),
    CashMovementCategoryOption("devolucion", "Devolución"),
    CashMovementCategoryOption("prestamo_cobro", "Cobro de préstamo"),
    CashMovementCategoryOption("otro_ingreso", "Otro ingreso"),
)

val expenseMovementCategories = listOf(
    CashMovementCategoryOption("egreso_manual", "Gasto manual"),
    CashMovementCategoryOption("gasto", "Gasto"),
    CashMovementCategoryOption("retiro", "Retiro"),
    CashMovementCategoryOption("pago_proveedor", "Pago a proveedor"),
    CashMovementCategoryOption("prestamo_entrega", "Préstamo entregado"),
    CashMovementCategoryOption("otro_egreso", "Otro egreso"),
)

/** Códigos que pone el servidor y el usuario no elige en el formulario. */
private val systemMovementCategories = listOf(
    CashMovementCategoryOption("income", "Ingreso"),
    CashMovementCategoryOption("expense", "Gasto"),
    CashMovementCategoryOption("credit", "Ingreso"),
    CashMovementCategoryOption("debit", "Gasto"),
    CashMovementCategoryOption("venta_electronica", "Venta electrónica"),
)

fun cashMovementCategoryLabel(value: String): String =
    (incomeMovementCategories + expenseMovementCategories + systemMovementCategories)
        .firstOrNull { it.value == value }
        ?.label
        ?: value.replace('_', ' ').replaceFirstChar { it.uppercaseChar() }

/**
 * Descripción de un movimiento por Yape, Plin… para leer. Lo registrado a mano llega como
 * «Caja: egreso_manual Flete»: se muestra «Flete», o «Gasto manual» si no se escribió nada.
 */
fun bankMovementText(description: String): String {
    val text = description.trim()
    if (!text.startsWith("Caja:")) return text
    val rest = text.removePrefix("Caja:").trim()
    val code = rest.substringBefore(' ')
    val known = (incomeMovementCategories + expenseMovementCategories).any { it.value == code }
    if (!known) return rest
    return rest.removePrefix(code).trim().ifBlank { cashMovementCategoryLabel(code) }
}
