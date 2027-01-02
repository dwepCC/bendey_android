package com.bendey.restaurant.core.domain.sales

import kotlin.test.Test
import kotlin.test.assertEquals

class ReceiptPaymentLabelTest {
    @Test
    fun `codigos en español y nombres propios sin tocar`() {
        assertEquals("Efectivo", receiptPaymentMethodLabel("cash"))
        assertEquals("Yape", receiptPaymentMethodLabel("yape"))
        assertEquals("Plin interbank", receiptPaymentMethodLabel("plin_interbank"))
        assertEquals("Plin Interbank", receiptPaymentMethodLabel("Plin Interbank"))
    }
}
