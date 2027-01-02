package com.bendey.restaurant.core.domain.sales

import org.junit.Assert.assertEquals
import org.junit.Test

class OrderStatusLabelTest {
    @Test
    fun `ningun estado del servidor sale en ingles`() {
        val expected = mapOf(
            "draft" to "Borrador",
            "pending" to "Pendiente",
            "sent_to_kitchen" to "En cocina",
            "preparing" to "Preparando",
            "ready" to "Listo",
            "on_the_way" to "En camino",
            "delivered" to "Entregado",
            "paid" to "Cobrado",
            "cancelled" to "Anulado",
        )
        expected.forEach { (code, label) -> assertEquals(label, orderStatusLabel(code)) }
    }

    @Test
    fun `un estado desconocido no se muestra crudo`() {
        assertEquals("En proceso", orderStatusLabel("some_new_state"))
        assertEquals("—", orderStatusLabel(null))
    }
}
