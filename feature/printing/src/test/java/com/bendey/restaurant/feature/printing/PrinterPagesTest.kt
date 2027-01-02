package com.bendey.restaurant.feature.printing

import com.bendey.restaurant.core.data.printer.PrinterSettings
import com.bendey.restaurant.core.data.printer.PrinterSlot
import com.bendey.restaurant.core.data.printer.PrinterSlotConfig
import com.bendey.restaurant.core.data.printer.printserver.PrintDeliveryMode
import com.bendey.restaurant.core.data.printer.printserver.PrintServerSelection
import com.bendey.restaurant.core.ui.components.BendeySettingsTone
import com.bendey.restaurant.platform.printing.transport.PrinterConnectionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrinterPagesTest {

    private val red = PrinterSlotConfig(connectionType = PrinterConnectionType.TCP, tcpHost = "192.168.1.50")
    private val names: (String) -> String? = { if (it == "AA:BB") "Cocina" else null }

    @Test
    fun `atras vuelve siempre un nivel`() {
        assertEquals(PrinterPage.Comandas, PrinterPage.Area("bar").parent)
        assertEquals(PrinterPage.Comandas, PrinterPage.Printer(PrinterSlot.COMANDAS).parent)
        assertEquals(PrinterPage.Comprobantes, PrinterPage.Printer(PrinterSlot.DOCUMENTOS).parent)
        assertEquals(PrinterPage.Home, PrinterPage.Printer(PrinterSlot.PRECUENTA).parent)
        assertNull(PrinterPage.Home.parent)
    }

    @Test
    fun `sin impresoras todo avisa que falta elegirla`() {
        PrinterSlot.entries.forEach {
            assertEquals(BendeySettingsTone.Problem, slotStatus(PrinterSettings(), it, names).tone)
        }
    }

    @Test
    fun `precuenta y comprobantes usan la principal si no tienen otra`() {
        val s = PrinterSettings(comandas = red)
        assertEquals("Red · 192.168.1.50 · 80 mm", slotStatus(s, PrinterSlot.COMANDAS, names).text)
        assertEquals("Usa la impresora principal", slotStatus(s, PrinterSlot.PRECUENTA, names).text)
        assertEquals("Usa la impresora principal", slotStatus(s, PrinterSlot.DOCUMENTOS, names).text)
    }

    @Test
    fun `el bluetooth se muestra por su nombre`() {
        assertEquals("Cocina · Bluetooth · 80 mm", printerDescription(PrinterSlotConfig(bluetoothAddress = "AA:BB"), names))
        assertEquals("CC:DD · Bluetooth · 80 mm", printerDescription(PrinterSlotConfig(bluetoothAddress = "CC:DD"), names))
    }

    @Test
    fun `cada area dice donde imprime o que no imprime`() {
        val s = PrinterSettings(comandas = red, comandasByArea = mapOf("bar" to red.copy(tcpHost = "192.168.1.51")))
            .withComandaAreaAutoPrint("parrilla", false)
        assertEquals("Red · 192.168.1.51 · 80 mm", areaStatus(s, "bar", names).text)
        assertEquals("Impresora principal", areaStatus(s, "cocina", names).text)
        assertEquals("No imprime, trabaja con pantalla", areaStatus(s, "parrilla", names).text)
        assertEquals(BendeySettingsTone.Problem, areaStatus(PrinterSettings(), "cocina", names).tone)
    }

    @Test
    fun `por la computadora solo importa que este elegida`() {
        val sin = PrinterSettings(deliveryMode = PrintDeliveryMode.SERVER)
        val con = sin.copy(printServer = PrintServerSelection(displayName = "CAJA", host = "192.168.1.20"))
        assertEquals(BendeySettingsTone.Problem, modeStatus(sin).tone)
        assertEquals("Por la computadora CAJA", modeStatus(con).text)
        assertEquals("Imprime la computadora", slotStatus(con, PrinterSlot.PRECUENTA, names).text)
    }

    @Test
    fun `avisa cuando las comandas no salen solas`() {
        val s = PrinterSettings(comandas = red, autoPrintComandas = false)
        assertEquals("Red · 192.168.1.50 · 80 mm · No imprime sola", comandasHomeStatus(s, names).text)
        assertEquals(BendeySettingsTone.Problem, comandasHomeStatus(PrinterSettings(autoPrintComandas = false), names).tone)
    }
}
