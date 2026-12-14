package com.bendey.restaurant.core.domain.cash

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

/*
 * Movimientos de la sesión de caja: efectivo + Yape/Plin/tarjeta/transferencia, y el aviso de posible
 * duplicado (fase 2, 13-dic-2026). Misma regla que el ERP y el escritorio (sessionMovements.ts).
 *
 * Un gasto con Plin va a la cuenta del método y no a la gaveta, así que «Últimos movimientos» (que lee
 * la gaveta) no lo mostraba: la cajera no lo encontraba y lo registraba otra vez (doucheese, 10 y
 * 12-dic). La lista ahora suma los movimientos MANUALES no efectivo de la sesión, marcados con su
 * método; no cambian el efectivo.
 */

/** Ventana del aviso: un reintento ocurre en segundos; diez minutos cubren la duda de la cajera. */
const val DUPLICATE_WINDOW_MS: Long = 10 * 60 * 1000

private val LIMA: ZoneId = ZoneId.of("America/Lima")

/** Une las dos listas, más reciente primero. */
fun mergeSessionMovements(cash: List<CashMovement>, other: List<CashMovement>): List<CashMovement> =
    (cash + other).sortedByDescending { movementEpochMillis(it.createdAt) ?: 0L }

/** efectivo, cash, contado y vacío son la misma familia; el resto es su propio código. */
fun cashMethodFamily(code: String?): String {
    val v = code.orEmpty().trim().lowercase()
    return if (v.isEmpty() || v == "cash" || v == "efectivo" || v == "contado") "efectivo" else v
}

private fun counterparty(titular: String?, reference: String?): String =
    (titular.orEmpty().trim().ifEmpty { reference.orEmpty().trim() }).lowercase()

/**
 * El movimiento vigente de la sesión que se parece al que se va a guardar, o null.
 *
 * Igual tipo, monto y método, dentro de la ventana. A quién (titular, o la referencia si no hay) solo
 * DESCARTA: si los dos lo tienen y es distinto, no es el mismo gasto. Es un aviso, no un bloqueo.
 */
fun findPossibleDuplicate(
    input: AddCashMovementInput,
    list: List<CashMovement>,
    nowMillis: Long = System.currentTimeMillis(),
): CashMovement? {
    val cents = Math.round(kotlin.math.abs(input.amount) * 100)
    if (cents <= 0) return null
    val method = cashMethodFamily(input.paymentMethod)
    val who = counterparty(input.titular, input.reference)
    return list.firstOrNull { m ->
        if (m.cancelled || m.type != input.type) return@firstOrNull false
        if (Math.round(kotlin.math.abs(m.amount) * 100) != cents) return@firstOrNull false
        if (cashMethodFamily(m.paymentMethod) != method) return@firstOrNull false
        val t = movementEpochMillis(m.createdAt) ?: return@firstOrNull false
        if (kotlin.math.abs(nowMillis - t) > DUPLICATE_WINDOW_MS) return@firstOrNull false
        val theirs = counterparty(m.titular, m.reference)
        !(who.isNotEmpty() && theirs.isNotEmpty() && who != theirs)
    }
}

/** «hace 2 minutos», «hace un momento». */
fun movementAgo(createdAt: String?, nowMillis: Long = System.currentTimeMillis()): String {
    val t = movementEpochMillis(createdAt) ?: return "hace un momento"
    val min = (nowMillis - t) / 60_000
    return when {
        min <= 0 -> "hace un momento"
        min == 1L -> "hace 1 minuto"
        else -> "hace $min minutos"
    }
}

/**
 * La gaveta manda la fecha con zona («2026-12-12T22:39:12-05:00»); el reporte no efectivo, sin zona
 * («2026-12-12T22:39:12»), en hora de Lima, que es la del servidor.
 */
fun movementEpochMillis(raw: String?): Long? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return null
    return runCatching { OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { LocalDateTime.parse(s).atZone(LIMA).toInstant().toEpochMilli() }.getOrNull()
}
