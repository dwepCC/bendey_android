package com.bendey.restaurant.core.data.printer

import com.bendey.restaurant.core.data.kitchen.PRINT_DEFAULT_AREA_KEY
import com.bendey.restaurant.core.domain.restaurant.ComandaLine
import com.bendey.restaurant.core.domain.restaurant.ComandaStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Un área que trabaja con pantalla no saca papel sola; las demás y la reimpresión manual no cambian. */
class ComandaAreaAutoPrintTest {

    private fun line(id: Int, area: String?) = ComandaLine(
        id = id,
        productName = "P$id",
        quantity = 1.0,
        notes = null,
        modifiersJson = null,
        status = ComandaStatus.entries.first(),
        preparationArea = area,
    )

    private val round = listOf(line(1, "Cocina"), line(2, "Bar"), line(3, null))

    @Test
    fun porDefectoImprimenTodas() {
        assertEquals(
            setOf("cocina", "bar", PRINT_DEFAULT_AREA_KEY),
            comandaAreasToPrint(PrinterSettings(), round, manual = false).keys,
        )
    }

    @Test
    fun omiteSoloElAreaApagada() {
        val settings = PrinterSettings().withComandaAreaAutoPrint(" Bar ", enabled = false)
        assertEquals(
            setOf("cocina", PRINT_DEFAULT_AREA_KEY),
            comandaAreasToPrint(settings, round, manual = false).keys,
        )
    }

    @Test
    fun todasApagadasNoDejaNadaQueImprimir() {
        val settings = PrinterSettings().withComandaAreaAutoPrint("bar", enabled = false)
        assertTrue(comandaAreasToPrint(settings, listOf(line(2, "Bar")), manual = false).isEmpty())
    }

    @Test
    fun reimprimirAManoIgnoraElAjuste() {
        val settings = PrinterSettings().withComandaAreaAutoPrint("bar", enabled = false)
        assertEquals(3, comandaAreasToPrint(settings, round, manual = true).size)
    }

    @Test
    fun volverAEncenderYQuitarLaImpresoraPropiaNoSeMezclan() {
        val off = PrinterSettings().withComandaAreaAutoPrint("bar", enabled = false)
        assertEquals(setOf("bar"), off.withComandaArea("bar", null).comandaAreasWithoutAutoPrint)
        assertTrue(off.withComandaAreaAutoPrint("Bar", enabled = true).comandaAreasWithoutAutoPrint.isEmpty())
    }
}
