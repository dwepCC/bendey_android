package com.bendey.restaurant.core.domain.sales

fun billingStatusLabel(raw: String?): String {
    if (raw.isNullOrBlank()) return "—"
    return when (raw.trim().lowercase()) {
        "pending" -> "Pendiente"
        "sent" -> "Enviado"
        "accepted" -> "Aceptado"
        "observed" -> "Aceptado con observaciones"
        "rejected" -> "Rechazado"
        "error" -> "Error de envío"
        "voided" -> "Anulado (RA)"
        else -> raw.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

fun saleStatusLabel(raw: String): String = when (raw.trim().lowercase()) {
    "paid", "pagado" -> "Pagado"
    "cancelled", "canceled", "cancelado" -> "Cancelado"
    "draft", "borrador" -> "Borrador"
    "open", "abierto" -> "Abierto"
    "issued", "emitido" -> "Emitido"
    else -> raw.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** Estado de un pedido (`order_status` del servidor). Uno nuevo que la app no conozca no sale en inglés. */
fun orderStatusLabel(raw: String?): String = when (raw?.trim()?.lowercase().orEmpty()) {
    "" -> "—"
    "draft" -> "Borrador"
    "open" -> "Abierto"
    "pending" -> "Pendiente"
    "sent_to_kitchen", "in_kitchen" -> "En cocina"
    "preparing" -> "Preparando"
    "ready" -> "Listo"
    "on_the_way" -> "En camino"
    "delivered" -> "Entregado"
    "paid" -> "Cobrado"
    "closed" -> "Cerrado"
    "cancelled", "canceled" -> "Anulado"
    else -> "En proceso"
}

fun saleStatusDisplayLabel(status: String, billingStatus: String?): String =
    billingStatus?.let { billingStatusLabel(it) }?.takeIf { it != "—" }
        ?: saleStatusLabel(status)

/** Etiqueta de lista para notas de venta: solo anuladas; las activas no muestran estado. */
fun notaVentaListStatusLabel(status: String): String? =
    if (isSaleCancelled(status)) "Anulada" else null
