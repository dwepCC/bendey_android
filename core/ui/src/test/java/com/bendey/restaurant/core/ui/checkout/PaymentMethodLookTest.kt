package com.bendey.restaurant.core.ui.checkout

import com.bendey.restaurant.core.domain.billing.PaymentMethodOption
import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentMethodLookTest {

    private fun look(name: String, code: String, destination: String = "bank") =
        PaymentMethodLook.of(PaymentMethodOption(1, name, code, destination, active = true))

    @Test
    fun `reconoce los metodos de siempre y los propios del negocio`() {
        assertEquals(PaymentMethodLook.Cash, look("Efectivo", "cash", "cash"))
        assertEquals(PaymentMethodLook.Yape, look("Yape Ana", "yape_ana"))
        assertEquals(PaymentMethodLook.Plin, look("Plin", "plin"))
        assertEquals(PaymentMethodLook.Card, look("Tarjeta de crédito", "tc"))
        assertEquals(PaymentMethodLook.Transfer, look("Transferencia", "transferencia"))
        assertEquals(PaymentMethodLook.Other, look("Vale de comida", "vale"))
    }

    @Test
    fun `efectivo va primero, transferencia al final y el resto como lo ordeno el negocio`() {
        val names = listOf("Transferencia", "Plin", "Efectivo", "POS - Izipay", "Yape")
        val methods = names.mapIndexed { i, n ->
            PaymentMethodOption(i, n, n.lowercase(), if (n == "Efectivo") "cash" else "bank", active = true)
        }
        assertEquals(listOf("Efectivo", "Plin", "POS - Izipay", "Yape", "Transferencia"), paymentMethodsInOrder(methods).map { it.name })
        assertEquals(PaymentMethodLook.Card, look("Izipay", "izipay"))
        assertEquals(PaymentMethodLook.Card, look("Izipay", "izipay", "cash"))
        assertEquals(PaymentMethodLook.Other, look("Vale", "vale", "cash"))
        assertEquals("Transf. BCP", paymentMethodShortName("Transferencia BCP"))
    }
}
