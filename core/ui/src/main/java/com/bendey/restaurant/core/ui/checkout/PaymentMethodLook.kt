package com.bendey.restaurant.core.ui.checkout

import androidx.compose.material.icons.filled.MoreHoriz
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.domain.billing.PaymentMethodOption
import com.bendey.restaurant.core.ui.R

/** Color y dibujo con que se reconoce cada método de pago sin leerlo. */
internal enum class PaymentMethodLook(
    val color: Color,
    private val icon: ImageVector? = null,
    @param:DrawableRes private val logo: Int? = null,
) {
    Cash(Color(0xFF2E7D32), icon = Icons.Default.Payments),
    Yape(Color(0xFF742284), logo = R.drawable.pay_yape),
    Plin(Color(0xFF007F86), logo = R.drawable.pay_plin),
    Card(Color(0xFF1565C0), icon = Icons.Default.CreditCard),
    Transfer(Color(0xFFB45309), icon = Icons.Default.AccountBalance),
    Other(Color(0xFF52606D), icon = Icons.Default.Wallet),

    /** No es un método: abre los que no entran. */
    More(Color(0xFF52606D), icon = Icons.Default.MoreHoriz);

    @Composable
    fun Badge() {
        if (logo != null) {
            Image(painterResource(logo), contentDescription = null, modifier = Modifier.size(BadgeSize))
        } else if (icon != null) {
            Box(Modifier.size(BadgeSize).background(color, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }

    companion object {
        private val BadgeSize = 24.dp

        /** El negocio puede crear sus propios métodos («Yape Ana», «POS Visa»): manda el nombre, no el destino del dinero. */
        fun of(method: PaymentMethodOption): PaymentMethodLook {
            val text = "${method.code} ${method.name}".lowercase()
            return when {
                method.code.equals("cash", ignoreCase = true) || "efectivo" in text -> Cash
                "yape" in text -> Yape
                "plin" in text -> Plin
                listOf("tarjeta", "card", "visa", "mastercard", "pos ", "izipay", "niubiz", "culqi", "datafast").any { it in text } -> Card
                listOf("transfer", "deposito", "depósito", "banco").any { it in text } -> Transfer
                else -> Other
            }
        }
    }
}

/** Efectivo primero y transferencia al final (casi no se usa en el local); el resto, en el orden del negocio. */
internal fun paymentMethodsInOrder(methods: List<PaymentMethodOption>): List<PaymentMethodOption> =
    methods.sortedBy {
        when (PaymentMethodLook.of(it)) {
            PaymentMethodLook.Cash -> 0
            PaymentMethodLook.Transfer -> 2
            else -> 1
        }
    }

/** «Transferencia» no entra en un botón de cinco por fila y se partiría a media palabra. */
internal fun paymentMethodShortName(name: String): String =
    name.trim().replace("Transferencia", "Transf.", ignoreCase = true)
