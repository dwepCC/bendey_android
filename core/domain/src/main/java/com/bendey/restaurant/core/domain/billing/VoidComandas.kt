package com.bendey.restaurant.core.domain.billing

import com.bendey.restaurant.core.domain.restaurant.ComandaStatus
import com.bendey.restaurant.core.domain.restaurant.SessionComandaSummary
import kotlin.math.floor

/**
 * Reglas de «anular una línea» en un solo lugar: todos los botones de anular las usan, así no se ofrece
 * anular algo que el backend va a rechazar (backend_go: validarAnulacion). Mismas reglas que Tauri
 * (`utils/comandaVoid.ts`).
 */
object VoidComandas {
    /** No cobrada ni anulada, todavía no entregada y que no sea la tarifa de delivery. */
    fun canVoid(c: SessionComandaSummary): Boolean =
        c.isComandaBillable() && c.status != ComandaStatus.ENTREGADA && !c.isDeliveryFee

    /** ¿Se puede anular solo una parte? Hacen falta al menos 2 unidades enteras. */
    fun canVoidUnits(c: SessionComandaSummary): Boolean = canVoid(c) && floor(c.quantity) >= 2.0

    /** Unidades máximas que se pueden elegir en el selector. */
    fun maxUnits(quantity: Double): Int = floor(quantity).toInt().coerceAtLeast(1)

    /**
     * Cantidad que se envía al anular: null = la línea completa (lo de siempre, y lo que entienden los
     * backends anteriores); 1…N-1 = solo esas unidades.
     */
    fun quantityParam(quantity: Double, chosen: Int?): Int? =
        chosen?.takeIf { it >= 1 && it < quantity }
}
