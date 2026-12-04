package com.bendey.restaurant.feature.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Eje Y de «Tendencia de ingresos»: el monto completo no entraba y salía cortado (tablet, 4-dic). */
class CompactAxisMoneyTest {
    private val soles = DecimalFormat("S/ #,##0.00", DecimalFormatSymbols(Locale.US))

    @Test
    fun `montos cortos con k y M`() {
        assertEquals("S/ 0", compactAxisMoney(0.0, soles))
        assertEquals("S/ 650", compactAxisMoney(650.0, soles))
        assertEquals("S/ 1.9k", compactAxisMoney(1900.0, soles))
        assertEquals("S/ 2k", compactAxisMoney(2000.0, soles))
        assertEquals("S/ 1.3M", compactAxisMoney(1_300_000.0, soles))
    }
}
