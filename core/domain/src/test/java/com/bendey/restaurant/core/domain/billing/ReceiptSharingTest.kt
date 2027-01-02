package com.bendey.restaurant.core.domain.billing

import com.bendey.restaurant.core.domain.locale.TenantLocale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReceiptSharingTest {
    private val ec = TenantLocale(country = "EC", currency = "USD", currencySymbol = "$", phonePrefix = "+593")

    private fun data(client: String?, code: String = "03") = SalePrintData(
        docType = "BOLETA", sunatCode = code, series = "B001", correlative = 25, number = "B001-25",
        issueDate = "2027-01-01", companyName = "La Parrilla", companyRuc = "20000000001", companyAddress = null,
        branchName = null, clientName = client, clientDocNumber = null, items = emptyList(),
        subtotal = 38.14, taxAmount = 6.86, total = 45.0, currency = "PEN", payments = emptyList(), legendText = null,
    )

    @Test
    fun `celular de Peru con y sin codigo`() {
        for (raw in listOf("987654321", "987 654 321", "+51 987-654-321", "0051987654321", "51987654321"))
            assertEquals("51987654321", whatsAppNumber(raw, TenantLocale.PE), raw)
    }

    @Test
    fun `celular de Ecuador con cero, sin cero y con codigo`() {
        for (raw in listOf("0987954567", "987954567", "+593 98 795 4567"))
            assertEquals("593987954567", whatsAppNumber(raw, ec), raw)
    }

    @Test
    fun `fijos, incompletos y vacios no sirven`() {
        for (raw in listOf(null, "", "014567890", "98765432", "123456789", "9876543210", "+51 123"))
            assertNull(whatsAppNumber(raw, TenantLocale.PE), raw)
    }

    @Test
    fun `otro pais solo con mas`() {
        assertEquals("56912345678", whatsAppNumber("+56 9 1234 5678", TenantLocale.PE))
        assertNull(whatsAppNumber("56912345678", TenantLocale.PE))
    }

    @Test
    fun `mensaje con nombre, comprobante, negocio, total y enlace`() {
        assertEquals(
            "Hola Juan Pérez, le enviamos su boleta B001-25 de La Parrilla por S/ 45.00. Gracias por su preferencia." +
                "\n\nVer comprobante: https://x/c/abc",
            receiptWhatsAppMessage(data("Juan Pérez"), "https://x/c/abc"),
        )
    }

    @Test
    fun `cliente generico no se nombra`() {
        for (name in listOf(null, "", "CLIENTES VARIOS", "Consumidor final"))
            assertTrue(receiptWhatsAppMessage(data(name)).startsWith("Hola, le enviamos"), name)
    }

    @Test
    fun `el celular se llena solo con el de un cliente identificado`() {
        assertEquals("987654321", data("Juan Pérez").copy(clientPhone = "987654321").receiptClientPhone())
        assertEquals("", data("Clientes Varios").copy(clientPhone = "987654321").receiptClientPhone())
        assertEquals("", data("Mostrador").copy(clientDocNumber = "99999999", clientPhone = "987654321").receiptClientPhone())
        assertEquals("", data("Juan Pérez").copy(clientPhone = "014567890").receiptClientPhone())
    }

    @Test
    fun `el enlace de WhatsApp lleva el texto codificado`() {
        assertEquals("https://wa.me/51987654321?text=Hola%20%26%20gracias", whatsAppUrl("51987654321", "Hola & gracias"))
        assertEquals("https://wa.me/?text=Hola", whatsAppUrl(null, "Hola"))
    }
}
