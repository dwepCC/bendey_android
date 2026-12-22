package com.bendey.restaurant.core.domain.billing

import com.bendey.restaurant.core.domain.restaurant.PosCartLine
import com.bendey.restaurant.core.domain.restaurant.SessionComandaSummary
import kotlin.math.abs

/** Subtotal, impuesto y total de una línea del carrito, con la misma cuenta que el servidor. */
fun cartLineTotals(line: PosCartLine, taxConfig: TaxConfig): ItemTaxBreakdown {
    // El combo no declara impuesto y su precio siempre lo incluye (el servidor hace lo mismo).
    val combo = line.itemKind == "combo"
    return calcItem(
        unitPrice = line.effectiveUnitPrice,
        quantity = line.quantity.toDouble(),
        discount = 0.0,
        igvAffectationType = defaultAffectation(if (combo) null else line.product.igvAffectationType, taxConfig),
        priceIncludesIgv = combo || line.product.priceIncludesIgv ?: true,
        taxRatePercent = taxConfig.taxRate,
        taxConfig = taxConfig,
    )
}

/**
 * Lo que se va a cobrar antes de descuento y recargo.
 *
 * @property subtotalRatio subtotal sin impuesto / total con impuesto de lo que lleva recargo (todo menos la tarifa
 * de delivery).
 */
data class CheckoutBase(val total: Double, val subtotalRatio: Double)

/**
 * `total_amount` de la sesión viene a dos decimales y acumula el redondeo de cada ronda. Si la suma de las líneas
 * solo difiere en eso, manda la suma (6 decimales: es la que hace el servidor al cobrar).
 */
private const val SESSION_ROUNDING = 0.05

/** Paridad con `front_tenant_restaurant_tauri/src/utils/checkoutBase.ts`. */
fun checkoutBase(
    cart: List<PosCartLine>,
    /** Líneas de la sesión que entran a este cobro. */
    comandas: List<SessionComandaSummary>,
    /** Total de la sesión según el servidor; null (cuenta dividida) = la suma de [comandas]. */
    sessionTotal: Double?,
    taxConfig: TaxConfig,
    quantities: Map<Int, Int> = emptyMap(),
): CheckoutBase {
    val cartTotals = cart.map { cartLineTotals(it, taxConfig) }
    val rows = comandas.map {
        it.isDeliveryFee to comandaTotals(it, taxConfig.taxRate, taxConfig, SplitUnits.billQuantity(it, quantities))
    }
    val exact = roundSunat(rows.sumOf { it.second.total })
    val session = if (sessionTotal == null || abs(exact - sessionTotal) <= SESSION_ROUNDING) exact else sessionTotal
    val taxed = cartTotals + rows.filterNot { it.first }.map { it.second }
    val taxedTotal = taxed.sumOf { it.total }
    return CheckoutBase(
        total = roundSunat(cartTotals.sumOf { it.total } + session),
        subtotalRatio = if (taxedTotal > 0) taxed.sumOf { it.subtotal } / taxedTotal else 1.0 / (1.0 + taxConfig.taxRate / 100.0),
    )
}
