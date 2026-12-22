package com.bendey.restaurant.core.domain.billing

import com.bendey.restaurant.core.domain.locale.TaxRateOption
import com.bendey.restaurant.core.domain.locale.TenantLocale
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder
import com.bendey.restaurant.core.domain.restaurant.ComandaStatus
import com.bendey.restaurant.core.domain.restaurant.PosCartLine
import com.bendey.restaurant.core.domain.restaurant.PosProduct
import com.bendey.restaurant.core.domain.restaurant.SessionComandaSummary
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Lo que cobra la pantalla es lo que guarda el servidor: mismos casos y totales que `checkout_discount_test.go`
 * (backend) y `checkoutBase.test.ts` (Resto de escritorio).
 */
class CheckoutBaseTest {
    private val pe = TenantLocale.PE to TaxConfig(taxRate = 18.0)
    private val ec = TenantLocale.PE.copy(
        country = "EC",
        taxRates = listOf(
            TaxRateOption("4", "IVA 15%", 15.0, isDefault = true),
            TaxRateOption("5", "IVA 5%", 5.0),
            TaxRateOption("0", "IVA 0%", 0.0),
            TaxRateOption("10", "IVA 13%", 13.0),
        ),
    ) to TaxConfig(taxRate = 15.0)

    @After fun reset() = TenantLocaleHolder.set(TenantLocale.PE)

    private class L(val price: Double, val qty: Int, val code: String, val included: Boolean, val fee: Boolean = false)

    private fun cartLine(l: L, i: Int = 0) = PosCartLine(
        cartKey = "k$i",
        product = PosProduct(
            id = i + 1, code = "P$i", name = "Plato", salePrice = l.price, categoryId = null, imageUrl = null,
            igvAffectationType = l.code, priceIncludesIgv = l.included,
        ),
        quantity = l.qty,
    )

    private fun comanda(l: L, i: Int = 0) = SessionComandaSummary(
        id = i + 1, productName = "Plato", quantity = l.qty.toDouble(), unitPrice = l.price, status = ComandaStatus.ENTREGADA,
        notes = null, igvAffectationType = l.code, priceIncludesIgv = l.included, productCode = if (l.fee) "DELIVERY" else "P$i",
    )

    private fun payable(base: CheckoutBase, mode: CheckoutDiscountMode, value: Double, rate: Double, tax: TaxConfig, fee: Double) =
        calcPayableTotalWithServiceCharge(
            rawTotal = base.total, mode = mode, value = value, serviceChargeRate = rate, serviceChargeEnabled = rate > 0,
            taxRatePercent = tax.taxRate, nonDiscountableAmount = fee, subtotalRatio = base.subtotalRatio,
        )

    @Test fun `carrito y mesa cobran el total que guarda el servidor`() {
        class C(val name: String, val country: Pair<TenantLocale, TaxConfig>, val pct: Double, val total: Double, val with10: Double, vararg val lines: L)
        val cases = listOf(
            C("PE sin incluir", pe, 10.0, 10.62, 11.52, L(10.0, 1, "10", false)),
            C("PE incluido", pe, 10.0, 10.62, 11.52, L(11.8, 1, "10", true)),
            C("PE exonerado", pe, 10.0, 9.0, 9.9, L(10.0, 1, "20", false)),
            C("PE mezcla", pe, 15.0, 43.35, 47.15, L(10.0, 2, "10", false), L(17.4, 1, "10", true), L(10.0, 1, "20", false)),
            C("PE centavos partidos", pe, 7.0, 11.69, 12.68, L(3.55, 3, "10", false)),
            C("PE medio céntimo", pe, 10.0, 1.04, 1.13, L(1.15, 1, "10", true)),
            C("EC sin incluir", ec, 10.0, 10.35, 11.25, L(10.0, 1, "4", false)),
            C("EC incluido", ec, 10.0, 10.35, 11.25, L(11.5, 1, "4", true)),
            C("EC 15, 5 y 0", ec, 10.0, 28.8, 31.5, L(10.0, 1, "4", false), L(10.0, 1, "5", false), L(10.0, 1, "0", false)),
            C("PE con delivery", pe, 10.0, 15.62, 16.52, L(10.0, 1, "10", false), L(5.0, 1, "10", true, fee = true)),
        )
        for (c in cases) {
            TenantLocaleHolder.set(c.country.first)
            val tax = c.country.second
            val fee = c.lines.filter { it.fee }.sumOf { it.price * it.qty }
            val comandas = c.lines.mapIndexed { i, l -> comanda(l, i) }
            val session = roundDisplay(comandas.sumOf { comandaPayableTotal(it, tax.taxRate, tax) })
            val bases = mutableListOf(checkoutBase(emptyList(), comandas, session, tax), checkoutBase(emptyList(), comandas, null, tax))
            if (fee == 0.0) bases += checkoutBase(c.lines.mapIndexed { i, l -> cartLine(l, i) }, emptyList(), 0.0, tax)
            for (b in bases) {
                assertEquals(c.name, c.total, roundDisplay(payable(b, CheckoutDiscountMode.PERCENT, c.pct, 0.0, tax, fee)), 1e-9)
                assertEquals("${c.name} + recargo", c.with10, roundDisplay(payable(b, CheckoutDiscountMode.PERCENT, c.pct, 10.0, tax, fee)), 1e-9)
            }
        }
    }

    @Test fun `el combo lleva el impuesto general incluido`() {
        TenantLocaleHolder.set(ec.first)
        val combo = cartLine(L(11.5, 1, "", true)).copy(itemKind = "combo")
        val t = cartLineTotals(combo, ec.second)
        assertEquals(11.5, t.total, 1e-6)
        assertEquals(10.0, t.subtotal, 1e-6)
    }

    @Test fun `las rondas redondeadas no suman centavos y un total ajeno a las lineas manda`() {
        // 3 rondas de 3,55 + IGV = 4,189: la sesión guarda 4,19 × 3 = 12,57; el servidor cobra 12,567.
        val rondas = List(3) { comanda(L(3.55, 1, "10", false), it) }
        assertEquals(12.567, checkoutBase(emptyList(), rondas, 12.57, pe.second).total, 1e-9)
        assertEquals(20.0, checkoutBase(emptyList(), rondas, 20.0, pe.second).total, 0.0)
    }

    @Test fun `medio centavo del recargo hacia arriba como el servidor`() {
        assertEquals(0.43, calcServiceChargePreview(11.8, 1.77, 5.0, true, 18.0), 1e-9)
        assertEquals(0.43, roundDisplay(0.425), 0.0)
        assertEquals(-1.24, roundDisplay(-1.235), 1e-9)
    }
}
