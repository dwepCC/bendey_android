package com.bendey.restaurant.core.domain.billing

import com.bendey.restaurant.core.domain.restaurant.ComandaStatus
import com.bendey.restaurant.core.domain.restaurant.SessionComandaSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoidComandasTest {

    private fun linea(
        quantity: Double = 5.0,
        status: ComandaStatus = ComandaStatus.PENDIENTE,
        cancelledAt: String? = null,
        billedSaleId: Int? = null,
        productCode: String? = "POLLO",
        productName: String = "Pollo a la brasa",
    ) = SessionComandaSummary(
        id = 1, productName = productName, quantity = quantity, unitPrice = 25.0, status = status, notes = null,
        cancelledAt = cancelledAt, billedSaleId = billedSaleId, productCode = productCode,
    )

    @Test
    fun `se anula lo pendiente y no lo cobrado, anulado, entregado ni la tarifa de delivery`() {
        assertTrue(VoidComandas.canVoid(linea()))
        assertTrue(VoidComandas.canVoid(linea(status = ComandaStatus.PREPARACION)))
        assertFalse(VoidComandas.canVoid(linea(cancelledAt = "2026-11-29T10:00:00Z")))
        assertFalse(VoidComandas.canVoid(linea(billedSaleId = 9)))
        assertFalse(VoidComandas.canVoid(linea(status = ComandaStatus.ENTREGADA)))
        assertFalse(VoidComandas.canVoid(linea(quantity = 1.0, productCode = "DELIVERY", productName = "Servicio de delivery")))
    }

    @Test
    fun `por unidades solo con 2 o mas`() {
        assertTrue(VoidComandas.canVoidUnits(linea(quantity = 5.0)))
        assertFalse(VoidComandas.canVoidUnits(linea(quantity = 1.0)))
        assertEquals(5, VoidComandas.maxUnits(5.0))
    }

    @Test
    fun `la linea completa no viaja como cantidad`() {
        assertEquals(1, VoidComandas.quantityParam(5.0, 1))
        assertEquals(4, VoidComandas.quantityParam(5.0, 4))
        assertNull(VoidComandas.quantityParam(5.0, 5))
        assertNull(VoidComandas.quantityParam(5.0, 0))
        assertNull(VoidComandas.quantityParam(5.0, null))
    }
}
