package com.bendey.restaurant.feature.pos

import com.bendey.restaurant.core.domain.billing.roundDisplay
import com.bendey.restaurant.core.domain.restaurant.PosCartLine
import com.bendey.restaurant.core.domain.restaurant.PosProduct
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Precio SIN impuesto en el carrito: el POS mostraba y cobraba 10,00 por un plato de 10 + IGV y el servidor
 * rechazaba el pago (11,80). Con 10 % de descuento la pantalla, el pago y la venta son 10,62.
 */
class PosPriceWithoutTaxTest {
    private val line = PosCartLine(
        product = PosProduct(
            id = 1, code = "P1", name = "Lomo", salePrice = 10.0, categoryId = null, imageUrl = null,
            igvAffectationType = "10", priceIncludesIgv = false,
        ),
        quantity = 1,
    )
    private val state = PosUiState(orderType = PosOrderType.QUICK_SALE, cart = listOf(line))

    @Test fun `el carrito y el total llevan el impuesto`() {
        assertEquals(11.8, state.cartLineTotal(line), 1e-9)
        assertEquals(11.8, state.cartTotal, 1e-9)
        assertEquals(11.8, state.checkoutPayableTotal, 1e-9)
    }

    @Test fun `descuento con y sin recargo`() {
        val s = state.copy(checkoutDiscountValue = "10")
        assertEquals(1.18, s.checkoutDiscountAmount, 1e-9)
        assertEquals(10.62, roundDisplay(s.checkoutPayableTotal), 1e-9)
        val rc = s.copy(serviceChargeEnabled = true, serviceChargeRate = 10.0)
        assertEquals(0.9, rc.checkoutServiceChargeAmount, 1e-9)
        assertEquals(11.52, roundDisplay(rc.checkoutPayableTotal), 1e-9)
    }
}
