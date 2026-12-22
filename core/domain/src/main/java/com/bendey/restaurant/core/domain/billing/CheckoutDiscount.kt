package com.bendey.restaurant.core.domain.billing

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

enum class CheckoutDiscountMode {
    PERCENT,
    AMOUNT,
}

fun roundSunat(value: Double): Double = round(value * 1_000_000.0) / 1_000_000.0

/** Medio centavo hacia arriba, como el servidor (kotlin.math.round va al par: 42,5 → 42). */
fun roundDisplay(value: Double): Double =
    if (value < 0) -roundDisplay(-value) else floor(value * 100.0 + 0.5) / 100.0

/**
 * Total a medio céntimo (10,395): la pantalla y la BD lo redondean distinto (10,39 y 10,40). Se empuja 0,000004
 * hacia arriba para que las dos den lo mismo, igual que el POS del ERP y Resto de escritorio.
 */
private const val HALF_CENT_NUDGE = 4e-6

private fun isHalfCent(value: Double): Boolean = abs((value * 100.0) % 1.0 - 0.5) < 2e-4

fun calcCheckoutDiscountAmount(
    rawTotal: Double,
    mode: CheckoutDiscountMode,
    value: Double,
    /** Parte del total que no admite descuento (tarifa de delivery, D2.0): se resta de la base. */
    nonDiscountableAmount: Double = 0.0,
): Double {
    val base = roundSunat((rawTotal - nonDiscountableAmount.coerceAtLeast(0.0)).coerceAtLeast(0.0))
    if (base <= 0) return 0.0
    val rawValue = value.coerceAtLeast(0.0)
    val discount = when (mode) {
        CheckoutDiscountMode.PERCENT -> {
            val pct = rawValue.coerceAtMost(100.0)
            roundSunat(base * (pct / 100.0))
        }
        CheckoutDiscountMode.AMOUNT -> roundSunat(rawValue.coerceAtMost(base))
    }
    return if (discount > HALF_CENT_NUDGE && isHalfCent(roundSunat(rawTotal) - discount)) {
        roundSunat(discount - HALF_CENT_NUDGE)
    } else {
        discount
    }
}

fun calcPayableTotal(
    rawTotal: Double,
    mode: CheckoutDiscountMode,
    value: Double,
    nonDiscountableAmount: Double = 0.0,
): Double {
    val discount = calcCheckoutDiscountAmount(rawTotal, mode, value, nonDiscountableAmount)
    val payable = roundSunat((roundSunat(rawTotal) - discount).coerceAtLeast(0.0))
    return if (isHalfCent(payable)) roundSunat(payable + HALF_CENT_NUDGE) else payable
}

/**
 * `calcPayableTotal` + RC (ver [calcServiceChargePreview]) — el monto que de verdad hay que cobrar.
 * Única función para esta suma: antes Pos y Mesa la repetían cada uno por su lado en su
 * `checkoutPayableTotal`, y el diálogo de cobro la repetía una tercera vez solo para pintar el
 * total — cualquier cambio futuro a esta fórmula (ej. redondeo) tenía que tocarse en 3 sitios.
 */
fun calcPayableTotalWithServiceCharge(
    rawTotal: Double,
    mode: CheckoutDiscountMode,
    value: Double,
    serviceChargeRate: Double,
    serviceChargeEnabled: Boolean,
    taxRatePercent: Double,
    /** Tarifa de delivery (D2.0): no entra a la base del descuento ni del RC, se suma después. */
    nonDiscountableAmount: Double = 0.0,
    /** Ver [CheckoutBase.subtotalRatio]. */
    subtotalRatio: Double = 1.0 / (1.0 + taxRatePercent / 100.0),
): Double {
    val nd = nonDiscountableAmount.coerceAtLeast(0.0)
    val discountAmount = calcCheckoutDiscountAmount(rawTotal, mode, value, nd)
    val serviceCharge = calcServiceChargePreview(
        total = (rawTotal - nd).coerceAtLeast(0.0),
        discountAmount = discountAmount,
        rate = serviceChargeRate,
        enabled = serviceChargeEnabled,
        taxRatePercent = taxRatePercent,
        subtotalRatio = subtotalRatio,
    )
    return roundSunat(calcPayableTotal(rawTotal, mode, value, nd) + serviceCharge)
}

fun paidCoversTotal(paid: Double, expected: Double): Boolean =
    roundDisplay(paid) + 0.009 >= roundDisplay(expected)

data class CheckoutPaymentDraft(
    val method: String,
    val amount: String,
    val reference: String = "",
    /** Ecuador: «debit» | «credit» en un pago con tarjeta (forma de pago del SRI 16 / 19). */
    val cardType: String = "",
)
