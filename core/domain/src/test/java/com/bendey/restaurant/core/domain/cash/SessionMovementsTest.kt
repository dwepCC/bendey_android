package com.bendey.restaurant.core.domain.cash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Lista de la sesión con Yape/Plin y aviso de posible duplicado (fase 2, 13-dic-2026). */
class SessionMovementsTest {

    private val now = java.time.OffsetDateTime.parse("2026-12-12T22:40:00-05:00").toInstant().toEpochMilli()

    private fun cash(id: Int = 1, amount: Double = 7.0, at: String = "2026-12-12T22:30:00-05:00", cancelled: Boolean = false) =
        CashMovement(id, CashMovementType.EXPENSE, "egreso_manual", "Luz", amount, null, null, at, "cash", false, cancelled)

    // El reporte no efectivo manda la hora sin zona, en hora de Lima.
    private fun plin(id: Int = 9, titular: String = "delivery llamafood", at: String = "2026-12-12T22:39:12") =
        CashMovement(id, CashMovementType.EXPENSE, "egreso_manual", "", 5.0, null, titular, at, "plin", true)

    private fun input(amount: Double = 5.0, method: String = "plin", titular: String = "", type: CashMovementType = CashMovementType.EXPENSE) =
        AddCashMovementInput(type = type, category = "egreso_manual", amount = amount, paymentMethod = method, titular = titular)

    @Test fun laListaUneYOrdenaPorFecha() {
        val l = mergeSessionMovements(listOf(cash()), listOf(plin()))
        assertEquals(listOf(9, 1), l.map { it.id })
    }

    @Test fun elReintentoDeDoucheeseEsPosibleDuplicado() {
        val d = findPossibleDuplicate(input(titular = "Delivery Llamafood"), listOf(plin()), now)
        assertEquals(9, d?.id)
    }

    @Test fun otroMetodoMontoTipoOVentanaNoAvisan() {
        val l = listOf(plin())
        assertNull(findPossibleDuplicate(input(method = "yape"), l, now))
        assertNull(findPossibleDuplicate(input(amount = 5.5), l, now))
        assertNull(findPossibleDuplicate(input(type = CashMovementType.INCOME), l, now))
        assertNull(findPossibleDuplicate(input(), l, now + 11 * 60 * 1000))
    }

    @Test fun aQuienSoloDescartaSiLosDosLoTienenYEsDistinto() {
        val l = listOf(plin())
        assertNull(findPossibleDuplicate(input(titular = "Hazz"), l, now))
        assertNotNull(findPossibleDuplicate(input(), l, now))
    }

    @Test fun loAnuladoNoCuentaYEfectivoEsCash() {
        val l = listOf(cash(id = 2, cancelled = true), cash(id = 1))
        assertEquals(1, findPossibleDuplicate(input(amount = 7.0, method = "efectivo"), l, now)?.id)
    }

    @Test fun haceCuanto() {
        assertEquals("hace un momento", movementAgo("2026-12-12T22:39:40-05:00", now))
        assertEquals("hace 2 minutos", movementAgo("2026-12-12T22:38:00-05:00", now))
    }
}
