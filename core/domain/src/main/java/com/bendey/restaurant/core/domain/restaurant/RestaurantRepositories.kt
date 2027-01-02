package com.bendey.restaurant.core.domain.restaurant

import com.bendey.restaurant.core.domain.waiter.SessionPatch
import com.bendey.restaurant.core.domain.model.AppResult

interface PosRepository {
    /** Botones de categoría para vender: solo las que tienen algo vendible en la sucursal. */
    suspend fun loadCategories(branchId: Int?): AppResult<List<ProductCategory>>
    /** Todas las de Bendey Resto, también las vacías: para elegir una en el alta rápida. */
    suspend fun loadAllCategories(): AppResult<List<ProductCategory>>
    suspend fun loadProducts(
        query: String,
        categoryId: Int?,
        page: Int,
        branchId: Int?,
        catalogOnly: Boolean? = null,
        preparationAreaId: Int? = null,
    ): AppResult<Pair<List<PosProduct>, Int>>

    suspend fun openPosSession(input: PosSessionInput): AppResult<OpenSessionResult>
    suspend fun updatePosSession(sessionId: Int, input: PosSessionInput): AppResult<Unit>
    suspend fun addOrder(
        sessionId: Int,
        items: List<OrderItemInput>,
        idempotencyKey: String? = null,
    ): AppResult<AddOrderResult>
    suspend fun listOpenOrders(): AppResult<List<OpenOrderSummary>>
    /** [confirmServed] = true reenvía la anulación aceptando perder platos ya servidos (409 SESSION_HAS_SERVED_ITEMS). */
    suspend fun cancelSession(sessionId: Int, reason: String, pin: String, confirmServed: Boolean = false): AppResult<Unit>
    /** [quantity]: unidades a anular; null = la línea completa. Devuelve la línea anulada (null con un backend anterior). */
    suspend fun cancelComanda(comandaId: Int, reason: String, pin: String, quantity: Int? = null): AppResult<com.bendey.restaurant.core.domain.billing.VoidedComanda?>
    suspend fun updateComandaNotes(comandaId: Int, notes: String): AppResult<Unit>
    suspend fun markTableOrderPrinted(tableOrderId: Int): AppResult<Unit>
    suspend fun getPrecuenta(sessionId: Int): AppResult<PrecuentaData>
    suspend fun listDeliveryDrivers(): AppResult<List<DeliveryDriverBrief>>

    /**
     * Crea/reasigna la `TenantDeliveryAssignment` real de la sesión -- antes elegir un repartidor
     * en el diálogo de Delivery solo guardaba `delivery_driver_id` como referencia rápida en la
     * sesión, sin llamar a este endpoint: el pedido nunca aparecía en "Entregas activas" ni en
     * Bendey Delivery, aunque la app mostrara un repartidor elegido (mismo hueco que ya se había
     * cerrado en el POS de escritorio/Tauri, pero no acá). Se llama después de crear/actualizar
     * la sesión, siempre que el tipo de pedido sea delivery y haya un repartidor elegido.
     */
    suspend fun assignDeliveryDriver(sessionId: Int, driverId: Int, deliveryFee: Double? = null): AppResult<Unit>
}

interface MesasRepository {
    suspend fun loadFloors(): AppResult<List<Floor>>
    suspend fun loadTables(floorId: Int?): AppResult<List<RestaurantTable>>
    suspend fun loadStaff(): AppResult<List<StaffOption>>
    suspend fun openTableSession(
        tableId: Int,
        guests: Int,
        notes: String?,
        staffId: Int?,
    ): AppResult<OpenSessionResult>
    suspend fun getSession(sessionId: Int): AppResult<TableSessionDetail>
    suspend fun getPrecuenta(sessionId: Int): AppResult<PrecuentaData>
    suspend fun closeSession(sessionId: Int): AppResult<Unit>

    /** Cierra una sesion sin items (sin PIN). Nunca cierra una con lineas vigentes: el backend lo rechaza. */
    suspend fun closeEmptySession(sessionId: Int): AppResult<Unit>

    /** Cambia comensales y/o nota de la mesa (PATCH de la sesion). */
    suspend fun updateSessionDetails(sessionId: Int, patch: SessionPatch): AppResult<Unit>
    suspend fun moveSessionTable(sessionId: Int, targetTableId: Int): AppResult<Unit>
    suspend fun createFloor(name: String, sortOrder: Int): AppResult<Unit>
    suspend fun updateFloor(id: Int, name: String, sortOrder: Int): AppResult<Unit>
    suspend fun deleteFloor(id: Int): AppResult<Unit>
    suspend fun createTable(floorId: Int, name: String, capacity: Int): AppResult<Unit>
    suspend fun updateTable(id: Int, floorId: Int, name: String, capacity: Int): AppResult<Unit>
    suspend fun deleteTable(id: Int): AppResult<Unit>
    suspend fun getOperationalStatus(): AppResult<BranchOperationalStatus>
}

data class BranchOperationalStatus(
    val openTablesCount: Int = 0,
    val openSessionsCount: Int = 0,
    val pendingBillingCount: Int = 0,
    val activeComandasCount: Int = 0,
    val hasActiveOperations: Boolean = false,
)

interface KitchenRepository {
    suspend fun loadKitchen(): AppResult<List<KitchenItem>>
    suspend fun updateComandaStatus(comandaId: Int, status: ComandaStatus): AppResult<Unit>

    /**
     * Cambia el estado de varias comandas de UNA ronda. Usa el endpoint masivo
     * (`PUT /orders/:orderId/comandas/status`, una transaccion) y, si el backend es viejo
     * (404/405), cae a un PUT por comanda.
     */
    suspend fun updateOrderComandasStatus(orderId: Int?, comandaIds: List<Int>, status: ComandaStatus): AppResult<Unit>
    /** [quantity]: unidades a anular; null = la línea completa. Devuelve la línea anulada (null con un backend anterior). */
    suspend fun cancelComanda(comandaId: Int, reason: String, pin: String, quantity: Int? = null): AppResult<com.bendey.restaurant.core.domain.billing.VoidedComanda?>
}
