package com.bendey.restaurant.core.data.printer

import com.bendey.restaurant.platform.printing.escpos.PaperWidthMm
import com.bendey.restaurant.platform.printing.transport.PrinterConnectionType
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class PrinterConnectionDraftTest {

    private val red = PrinterSlotConfig(
        connectionType = PrinterConnectionType.TCP,
        tcpHost = "192.168.1.51",
        tcpPort = 9101,
        paperWidth = PaperWidthMm.W58,
    )

    @Test
    fun `una impresora guardada vuelve igual`() {
        val draft = PrinterConnectionDraft.from(red, allowMain = true)
        assertFalse(draft.useMain)
        assertNull(draft.validationError())
        assertEquals(red, draft.toConfig())
    }

    @Test
    fun `sin impresora propia usa la principal y no inventa una IP`() {
        val draft = PrinterConnectionDraft.from(null, allowMain = true)
        assertTrue(draft.useMain)
        assertEquals("", draft.tcpHost)
        assertFalse(draft.toConfig().isConfigured)
    }

    @Test
    fun `la principal nunca puede apuntar a la principal`() {
        assertFalse(PrinterConnectionDraft.from(null, allowMain = false).useMain)
    }

    @Test
    fun `volver a la principal quita la impresora del area`() {
        val draft = PrinterConnectionDraft.from(red, allowMain = true).copy(useMain = true)
        val settings = PrinterSettings(comandasByArea = mapOf("bar" to red)).withComandaArea("bar", draft.toConfig())
        assertTrue(settings.comandasByArea.isEmpty())
    }

    @Test
    fun `no muestra la IP de ejemplo que dejaban las versiones anteriores`() {
        val viejo = PrinterSlotConfig(connectionType = PrinterConnectionType.BLUETOOTH, tcpHost = "192.168.1.100")
        assertEquals("", PrinterConnectionDraft.from(viejo, allowMain = false).tcpHost)
    }

    @Test
    fun `no deja guardar datos incompletos`() {
        val tcp = PrinterConnectionDraft(connectionType = PrinterConnectionType.TCP)
        assertNotNull(PrinterConnectionDraft().validationError())
        assertNotNull(tcp.validationError())
        assertNotNull(tcp.copy(tcpHost = "192.168. 1.5").validationError())
        assertNotNull(tcp.copy(tcpHost = "192.168.1.5", tcpPort = "").validationError())
        assertNotNull(tcp.copy(tcpHost = "192.168.1.5", tcpPort = "70000").validationError())
        assertNull(tcp.copy(tcpHost = " 192.168.1.5 ").validationError())
    }
}
