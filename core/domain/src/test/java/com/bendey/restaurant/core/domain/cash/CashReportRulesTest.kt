package com.bendey.restaurant.core.domain.cash

import org.junit.Assert.assertEquals
import org.junit.Test

class CashReportRulesTest {
    @Test
    fun `una venta cobrada entera con Yape cuenta aunque el servidor la omita`() {
        val merged = mergeSalesByMethod(
            sales = listOf(CashMethodTotal("yape", 5.5), CashMethodTotal("efectivo", 250.0)),
            nonCash = listOf(CashMethodTotal("yape", 7.5), CashMethodTotal("tarjeta", 40.0)),
        )
        assertEquals(listOf("efectivo" to 250.0, "tarjeta" to 40.0, "yape" to 7.5), merged.map { it.method to it.total })
    }

    @Test
    fun `con el servidor nuevo no duplica`() {
        val merged = mergeSalesByMethod(
            sales = listOf(CashMethodTotal("efectivo", 294.0), CashMethodTotal("yape", 7.5)),
            nonCash = listOf(CashMethodTotal("yape", 7.5)),
        )
        assertEquals(301.5, merged.sumOf { it.total }, 0.001)
        assertEquals(2, merged.size)
    }

    @Test
    fun `solo quedan los metodos con saldo o movimiento`() {
        fun balance(name: String, inflows: Double, counted: Double? = null) = CashMethodBalance(
            method = name, name = name, openingSuggested = 0.0, openingBalance = 0.0,
            inflows = inflows, outflows = 0.0, expected = inflows, counted = counted, difference = null,
        )
        val rows = listOf(balance("yape", 7.5), balance("tarjeta", 0.0), balance("plin", 0.0, counted = 0.0))
        assertEquals(listOf("yape", "plin"), activeMethodBalances(rows).map { it.method })
    }

    @Test
    fun `cantidades sin decimales de sobra`() {
        assertEquals("2", reportQuantity(2.0))
        assertEquals("1.5", reportQuantity(1.5))
    }
}
