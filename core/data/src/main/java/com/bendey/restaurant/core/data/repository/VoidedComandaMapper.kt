package com.bendey.restaurant.core.data.repository

import com.bendey.restaurant.core.domain.billing.VoidedComanda
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * La línea anulada que devuelve `DELETE /comandas/:id` (`cancelled`, campos de TenantComanda en
 * snake_case). Se guarda además el JSON tal cual: es lo que se reenvía a la PC servidor de impresión,
 * que arma el ticket con el mismo código que usa para sus propias anulaciones.
 */
internal fun JsonObject.toVoidedComanda(): VoidedComanda? {
    fun str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
    fun int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    val id = int("id")?.takeIf { it > 0 } ?: return null
    return VoidedComanda(
        id = id,
        sessionId = int("session_id") ?: 0,
        orderId = int("order_id") ?: 0,
        productName = str("product_name").orEmpty(),
        quantity = (this["quantity"] as? JsonPrimitive)?.doubleOrNull ?: 0.0,
        preparationArea = str("preparation_area"),
        notes = str("notes"),
        modifiersJson = str("modifiers_json"),
        comboSnapshotJson = str("combo_snapshot_json"),
        printed = (this["printed"] as? JsonPrimitive)?.booleanOrNull ?: false,
        rawJson = toString(),
    )
}
