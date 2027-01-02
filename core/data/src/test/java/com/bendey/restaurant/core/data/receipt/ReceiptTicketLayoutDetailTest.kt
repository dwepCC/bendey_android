package com.bendey.restaurant.core.data.receipt

import com.bendey.restaurant.core.domain.billing.SalePrintData
import com.bendey.restaurant.core.domain.billing.SalePrintLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.NumberFormat
import java.util.Locale

/** El PDF del ticket dice lo mismo que el impreso: presentación, extras y productos del combo. */
class ReceiptTicketLayoutDetailTest {

    private val money: NumberFormat = NumberFormat.getCurrencyInstance(Locale("es", "PE"))

    private fun lines(modifiersJson: String?) = ReceiptTicketLayout.build(data(modifiersJson), money).map { it.text }

    private fun data(modifiersJson: String?) =
        SalePrintData(
            docType = "BOLETA", sunatCode = "03", series = "B001", correlative = 1, number = "B001-1", issueDate = "31/12/2026",
            companyName = "DEMO", companyRuc = "20000000001", companyAddress = null, branchName = null,
            clientName = null, clientDocNumber = null,
            items = listOf(SalePrintLine(description = "PROMOCION", quantity = 1.0, unitPrice = 58.0, total = 58.0, modifiersJson = modifiersJson)),
            subtotal = 58.0, taxAmount = 0.0, total = 58.0, currency = "PEN", payments = emptyList(), legendText = null,
        )

    @Test
    fun `el total de la linea va en su columna`() {
        val line = ReceiptTicketLayout.build(data(null), money).first { it.text.contains("PROMOCION") }
        assertEquals("1x PROMOCION", line.text)
        assertEquals(money.format(58.0), line.trailing)
    }

    @Test
    fun `muestra los productos del combo debajo de la linea y sin precio`() {
        val out = lines("""[{"group_name":"Combo","type":"variant","option_name":"9 x CORAZON","extra_price":0},{"group_name":"Combo","type":"variant","option_name":"1 x CHICHA","extra_price":0}]""")
        val i = out.indexOfFirst { it.contains("PROMOCION") }
        assertTrue(i >= 0)
        assertEquals(listOf("   9 x CORAZON", "   1 x CHICHA"), out.subList(i + 1, i + 3))
    }

    @Test
    fun `sin detalle el ticket queda igual`() {
        assertEquals(lines(null), lines(""))
    }
}
