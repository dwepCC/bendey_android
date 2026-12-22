package com.bendey.restaurant.core.domain.restaurant

enum class TableStatus(val backendValue: String, val label: String) {
    LIBRE("libre", "Libre"),
    OCUPADA("ocupada", "Ocupada"),
    RESERVADA("reservada", "Reservada"),
    EN_CONSUMO("en_consumo", "Por cerrar"),
    ;

    companion object {
        fun fromBackend(value: String): TableStatus =
            entries.firstOrNull { it.backendValue == value } ?: LIBRE
    }
}

enum class ComandaStatus(val backendValue: String, val label: String) {
    PENDIENTE("pendiente", "Pendiente"),
    PREPARACION("preparacion", "En preparación"),
    LISTA("lista", "Listo"),
    ENTREGADA("entregada", "Entregado"),

    /**
     * Pedido del cliente (QR) que espera la revision del personal (R10.1). Todavia NO llego a
     * cocina, asi que NO es parte de la cadena Pendiente -> Entregado: va al FINAL del enum para no
     * alterar el orden por `ordinal` del KDS, y `next` no lo avanza. Mismo texto que Tauri.
     */
    POR_APROBAR("por_aprobar", "Por revisar"),
    ;

    companion object {
        fun fromBackend(value: String): ComandaStatus = when (value) {
            "preparacion", "lista", "entregada", "por_aprobar" -> entries.first { it.backendValue == value }
            else -> PENDIENTE
        }

        fun next(current: String): ComandaStatus? = when (fromBackend(current)) {
            PENDIENTE -> PREPARACION
            PREPARACION -> LISTA
            LISTA -> ENTREGADA
            ENTREGADA, POR_APROBAR -> null
        }
    }
}

data class Floor(
    val id: Int,
    val name: String,
    val sortOrder: Int,
)

data class RestaurantTable(
    val id: Int,
    val floorId: Int,
    val floorName: String?,
    val name: String,
    val capacity: Int,
    val status: TableStatus,
    val active: Boolean = true,
    val sessionId: Int?,
    val totalAmount: Double?,
    val waiterName: String?,
    val guests: Int?,
    /** Cliente escaneó el QR de la mesa y está viendo la carta, pero aún no pidió nada. */
    val browsingOnly: Boolean = false,
) {
    val isClickable: Boolean
        get() = status == TableStatus.LIBRE ||
            (status == TableStatus.OCUPADA && sessionId != null) ||
            (status == TableStatus.EN_CONSUMO && sessionId != null)
}

data class StaffOption(
    val id: Int,
    val displayName: String,
    val employeeType: String,
)

data class ProductCategory(
    val id: Int,
    val name: String,
)

data class PosProduct(
    val id: Int,
    val code: String,
    val name: String,
    val salePrice: Double,
    val categoryId: Int?,
    val imageUrl: String?,
    val preparationArea: String? = null,
    val igvAffectationType: String?,
    val priceIncludesIgv: Boolean?,
    val hasModifiers: Boolean = false,
    val hasVariants: Boolean = false,
    val manageStock: Boolean = false,
    val availableForSale: Boolean = true,
)

data class PosCartLine(
    val cartKey: String = "",
    val product: PosProduct,
    val quantity: Int,
    val notes: String = "",
    val itemKind: String = "product",
    val unitPrice: Double? = null,
    val modifiersJson: String? = null,
    val comboId: Int? = null,
    val comboConfigJson: String? = null,
    val subtitle: String? = null,
    val comboSummaryLines: List<String> = emptyList(),
) {
    val key: String get() = cartKey.ifBlank { "p-${product.id}" }
    val effectiveUnitPrice: Double get() = unitPrice ?: product.salePrice
    /** Precio × cantidad, SIN el impuesto si el precio no lo incluye. Para cobrar, `cartLineTotals`. */
    val lineTotal: Double get() = effectiveUnitPrice * quantity
}

data class OrderItemInput(
    val itemKind: String = "product",
    val productId: Int? = null,
    val productCode: String = "",
    val productName: String,
    val quantity: Double,
    val unitPrice: Double,
    val notes: String? = null,
    val modifiersJson: String? = null,
    val comboId: Int? = null,
    val comboConfigJson: String? = null,
    val igvAffectationType: String? = null,
    val priceIncludesIgv: Boolean? = null,
)

data class ComandaLine(
    val id: Int,
    val productName: String,
    val quantity: Double,
    val notes: String?,
    val modifiersJson: String?,
    val status: ComandaStatus,
    val preparationArea: String? = null,
    val comboSnapshotJson: String? = null,
    /**
     * Platos que lleva el combo, ya extraídos del snapshot. Un combo es UNA línea llamada «MENU DEL
     * DIA» y sin esto había que reimprimir la comanda para saber qué incluía.
     */
    val comboPlatos: List<String> = emptyList(),
)

data class AddOrderResult(
    val orderId: Int,
    val orderNumber: Int,
    val comandas: List<ComandaLine>,
    /** El servidor devolvio la ronda de un envio anterior con la misma Idempotency-Key (no creo otra). */
    val replayed: Boolean = false,
)

data class OpenSessionResult(
    val sessionId: Int,
    val orderCode: String?,
)

data class SessionComandaSummary(
    val id: Int,
    val productName: String,
    val quantity: Double,
    val unitPrice: Double,
    val status: ComandaStatus,
    val notes: String?,
    val modifiersJson: String? = null,
    val preparationArea: String? = null,
    val comboSnapshotJson: String? = null,
    /**
     * Platos que lleva el combo, ya extraídos del snapshot. Un combo es UNA línea llamada «MENU DEL
     * DIA»: sin esto el mozo tiene que reimprimir la comanda para saber qué incluye.
     */
    val comboPlatos: List<String> = emptyList(),
    val igvAffectationType: String? = null,
    val priceIncludesIgv: Boolean? = null,
    val cancelledAt: String? = null,
    val billedSaleId: Int? = null,
    /** Código del producto (la línea "Servicio de delivery" de D2.0 lleva `DELIVERY`). */
    val productCode: String? = null,
) {
    /** Línea de tarifa de delivery: no es un plato (no va a cocina, no se anula ni se edita desde el POS). */
    val isDeliveryFee: Boolean
        get() = com.bendey.restaurant.core.domain.delivery.isDeliveryFeeLine(productCode, productName)
}

fun SessionComandaSummary.toComandaLine() = ComandaLine(
    id = id,
    productName = productName,
    quantity = quantity,
    notes = notes,
    modifiersJson = modifiersJson,
    status = status,
    preparationArea = preparationArea,
    comboSnapshotJson = comboSnapshotJson,
)

data class SessionOrderSummary(
    val id: Int,
    val orderNumber: Int,
    val comandas: List<SessionComandaSummary>,
)

data class TableSessionDetail(
    val id: Int,
    val tableName: String?,
    val floorName: String?,
    val waiterName: String?,
    val guests: Int,
    val orderCode: String?,
    val totalAmount: Double,
    val orderType: String? = null,
    val contactId: Int? = null,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val deliveryAddress: String? = null,
    val deliveryReference: String? = null,
    val deliveryDriverId: Int? = null,
    val driverName: String? = null,
    val notes: String? = null,
    val estimatedMinutes: Int? = null,
    /** D2b: pago registrado (efectivo contra entrega); null si la sesión no tiene. */
    val payment: com.bendey.restaurant.core.domain.delivery.SessionPayment? = null,
    val orders: List<SessionOrderSummary>,
)

data class PosSessionInput(
    val orderType: String,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val contactId: Int? = null,
    val deliveryDriverId: Int? = null,
    val deliveryAddress: String? = null,
    val deliveryReference: String? = null,
    val estimatedMinutes: Int? = null,
    val notes: String? = null,
    val saveAsDraft: Boolean = false,
)

data class OpenOrderSummary(
    val id: Int,
    val orderCode: String?,
    val orderType: String,
    val orderStatus: String,
    val customerName: String?,
    val customerPhone: String?,
    val deliveryAddress: String?,
    val totalAmount: Double,
    val itemCount: Int,
)

data class DeliveryDriverBrief(
    val id: Int,
    val name: String,
)

data class PrecuentaLine(
    val productName: String,
    val quantity: Double,
    val unitPrice: Double,
    val lineTotal: Double,
)

data class PrecuentaData(
    val tableName: String?,
    val orderCode: String?,
    val total: Double,
    val lines: List<PrecuentaLine>,
)

data class KitchenItem(
    val id: Int,
    val productName: String,
    val quantity: Double,
    val notes: String?,
    val modifiersJson: String?,
    val status: ComandaStatus,
    val orderNumber: Int?,
    val orderCode: String?,
    val tableName: String?,
    val floorName: String?,
    val customerName: String?,
    val waiterName: String?,
    val orderType: String?,
    val preparationArea: String? = null,
    val comboSnapshotJson: String? = null,
    val createdAt: String? = null,
    /** Ultima actividad de la comanda (ENTREGADO se acota por esta fecha). */
    val updatedAt: String? = null,
    val sessionOpenedAt: String? = null,
    /** Pedido (ronda) al que pertenece la comanda: una ronda = un `orderId`. */
    val orderId: Int? = null,
    val sessionId: Int? = null,
    /** Minutos estimados del área de preparación (0 = no configurado -> umbral de respaldo). */
    val areaEstimatedMinutes: Int = 0,
    val displayKey: String = "",
    val displayName: String = "",
    val displayQuantity: Double = 0.0,
    val modifierLines: List<String> = emptyList(),
    val isComboComponent: Boolean = false,
    val comboName: String? = null,
) {
    val kdsName: String get() = displayName.ifBlank { productName }
    val kdsQuantity: Double get() = if (displayQuantity > 0) displayQuantity else quantity
    val kdsKey: String get() = displayKey.ifBlank { id.toString() }
}

data class TableStats(
    val total: Int,
    val libre: Int,
    val ocupada: Int,
    val reservada: Int,
    val enConsumo: Int,
    val browsing: Int = 0,
)

fun List<RestaurantTable>.toTableStats(): TableStats {
    var libre = 0
    var ocupada = 0
    var reservada = 0
    var enConsumo = 0
    var browsing = 0
    forEach { table ->
        when (table.status) {
            TableStatus.LIBRE -> libre++
            TableStatus.OCUPADA -> ocupada++
            TableStatus.RESERVADA -> reservada++
            TableStatus.EN_CONSUMO -> enConsumo++
        }
        if (table.status == TableStatus.LIBRE && table.browsingOnly) browsing++
    }
    return TableStats(size, libre, ocupada, reservada, enConsumo, browsing)
}
