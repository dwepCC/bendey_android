package com.bendey.restaurant.feature.subscription

import com.bendey.restaurant.core.domain.subscription.BankAccountOption
import com.bendey.restaurant.core.domain.subscription.PaymentConfig
import com.bendey.restaurant.core.domain.subscription.PaymentMethodOption
import org.junit.Assert.assertEquals
import org.junit.Test

class CuentasDelMetodoTest {
    private fun cuenta(banco: String) = BankAccountOption(banco, "1", "", "", "USD")
    private val cfg = PaymentConfig(
        methods = listOf(PaymentMethodOption("transfer", "Transferencia", true), PaymentMethodOption("deuna", "Deuna", true)),
        bankAccounts = listOf(cuenta("Banco Pichincha"), cuenta("deuna ")),
    )

    @Test
    fun `cada metodo muestra sus cuentas`() {
        assertEquals(listOf("deuna "), cuentasDelMetodo("deuna", cfg).map { it.bank })
        assertEquals(listOf("Banco Pichincha"), cuentasDelMetodo("transfer", cfg).map { it.bank })
    }

    @Test
    fun `si no hay otra se muestran todas`() {
        val solo = cfg.copy(bankAccounts = listOf(cuenta("Deuna")))
        assertEquals(1, cuentasDelMetodo("transfer", solo).size)
    }
}
