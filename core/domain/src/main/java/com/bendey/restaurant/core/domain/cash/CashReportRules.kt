package com.bendey.restaurant.core.domain.cash

import kotlin.math.abs

private val CASH_CODES = setOf("efectivo", "cash", "contado")

/**
 * Ventas de la caja por método, una sola lista: efectivo primero y los demás de mayor a menor.
 *
 * Lo no efectivo se toma de su propia lista: un servidor anterior omitía en [sales] las ventas cobradas
 * enteras con Yape, Plin o tarjeta. Con uno nuevo las dos dicen lo mismo y el resultado no cambia.
 */
fun mergeSalesByMethod(sales: List<CashMethodTotal>, nonCash: List<CashMethodTotal>): List<CashMethodTotal> {
    val fixed = nonCash.associateBy { it.method.trim().lowercase() }
    val rest = sales.filter { it.method.trim().lowercase() !in fixed }
    return (rest + nonCash).sortedWith(
        compareByDescending<CashMethodTotal> { it.method.trim().lowercase() in CASH_CODES }.thenByDescending { it.total },
    )
}

/** Métodos que dicen algo en el reporte: sin los que abrieron en cero y no se movieron. */
fun activeMethodBalances(rows: List<CashMethodBalance>): List<CashMethodBalance> = rows.filter { r ->
    r.counted != null || listOf(r.openingBalance, r.openingSuggested, r.inflows, r.outflows, r.expected).any { abs(it) > 0.004 }
}

/** Cantidad sin ceros sobrantes: 2.0 → «2», 1.50 → «1.5». */
fun reportQuantity(q: Double): String =
    if (q % 1.0 == 0.0) q.toLong().toString() else q.toString().trimEnd('0').trimEnd('.')
