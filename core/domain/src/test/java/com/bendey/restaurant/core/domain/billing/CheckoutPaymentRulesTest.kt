package com.bendey.restaurant.core.domain.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckoutPaymentRulesTest {

    private fun pay(method: String, amount: String) = CheckoutPaymentDraft(method = method, amount = amount)
    private fun status(payable: Double, vararg p: CheckoutPaymentDraft) = paymentStatus(p.toList(), payable) { it == "cash" }

    @Test
    fun `distingue exacto, falta y vuelto`() {
        assertEquals(PaymentStatus.Exact, status(45.0, pay("cash", "45")))
        assertEquals(PaymentStatus.Missing(5.0), status(45.0, pay("cash", "40")))
        assertEquals(PaymentStatus.Missing(45.0), status(45.0, pay("cash", "")))
        assertEquals(PaymentStatus.Change(5.0), status(45.0, pay("cash", "50,00")))
    }

    @Test
    fun `solo el efectivo da vuelto`() {
        assertEquals(PaymentStatus.NoChangeWithoutCash, status(45.0, pay("yape", "50")))
        assertEquals(PaymentStatus.NoChangeWithoutCash, status(45.0, pay("yape", "50"), pay("cash", "1")))
        assertEquals(PaymentStatus.Change(5.0), status(45.0, pay("yape", "20"), pay("cash", "30")))
    }

    @Test
    fun `con varios metodos ninguno queda vacio`() {
        val s = status(45.0, pay("cash", ""), pay("yape", "45"))
        assertEquals(PaymentStatus.EmptyLine, s)
        assertFalse(s.canCharge)
    }

    @Test
    fun `al dividir el segundo metodo toma el resto`() {
        val split = splitPayments(pay("cash", "45"), listOf("cash", "yape"), 45.0)
        assertEquals(listOf("cash", "yape"), split.map { it.method })
        val edited = withSplitAmount(split, 0, "20", 45.0)
        assertEquals(listOf("20", "25.00"), edited.map { it.amount })
        assertTrue(status(45.0, *edited.toTypedArray()).canCharge)
        assertEquals("", withSplitAmount(split, 0, "60", 45.0)[1].amount)
        assertEquals(listOf("20", "30"), withSplitAmount(edited, 1, "30", 45.0).map { it.amount })
    }

    @Test
    fun `cambiar de metodo cobra el total y olvida la referencia`() {
        val yape = pay("yape", "45").copy(reference = "123")
        assertEquals("", singlePayment(yape, "cash", 45.0, cash = true).reference)
        assertEquals("123", singlePayment(yape, "yape", 40.0, cash = false).reference)
        assertEquals("40.00", singlePayment(yape, "plin", 40.0, cash = false).amount)
    }
}
