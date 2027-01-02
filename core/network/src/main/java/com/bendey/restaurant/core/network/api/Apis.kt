package com.bendey.restaurant.core.network.api

import com.bendey.restaurant.core.network.dto.ComboRefDto
import com.bendey.restaurant.core.network.dto.BulkImportRequestDto
import com.bendey.restaurant.core.network.dto.BulkImportResponseDto
import com.bendey.restaurant.core.network.dto.BillQuickSaleRequestDto
import com.bendey.restaurant.core.network.dto.BillSessionRequestDto
import com.bendey.restaurant.core.network.dto.BillSessionResponseDto
import com.bendey.restaurant.core.network.dto.AddOrderRequestDto
import com.bendey.restaurant.core.network.dto.AddOrderResponseDto
import com.bendey.restaurant.core.network.dto.CategoryDataResponseDto
import com.bendey.restaurant.core.network.dto.CategoryDto
import com.bendey.restaurant.core.network.dto.BulkBranchesRequestDto
import com.bendey.restaurant.core.network.dto.BulkPlacesResponseDto
import com.bendey.restaurant.core.network.dto.BulkVisibilityRequestDto
import com.bendey.restaurant.core.network.dto.ProductUpdateResponseDto
import com.bendey.restaurant.core.network.dto.CategoryUpsertRequestDto
import com.bendey.restaurant.core.network.dto.CreateProductRequestDto
import com.bendey.restaurant.core.network.dto.ProductDataResponseDto
import com.bendey.restaurant.core.network.dto.ProductDetailResponseDto
import com.bendey.restaurant.core.network.dto.OperationalStatusResponseDto
import com.bendey.restaurant.core.network.dto.CatalogAnalyticsResponseDto
import com.bendey.restaurant.core.network.dto.DashboardResponseDto
import com.bendey.restaurant.core.network.dto.EmailLoginRequestDto
import com.bendey.restaurant.core.network.dto.FloorDto
import com.bendey.restaurant.core.network.dto.FloorUpsertRequestDto
import com.bendey.restaurant.core.network.dto.TableUpsertRequestDto
import com.bendey.restaurant.core.network.dto.KitchenComandaDto
import com.bendey.restaurant.core.network.dto.ListResponseDto
import com.bendey.restaurant.core.network.dto.MoveTableRequestDto
import com.bendey.restaurant.core.network.dto.LoginResponseDto
import com.bendey.restaurant.core.network.dto.CancelComandaRequestDto
import com.bendey.restaurant.core.network.dto.CancelComandaResponseDto
import com.bendey.restaurant.core.network.dto.CancelSessionRequestDto
import com.bendey.restaurant.core.network.dto.OpenOrderSummaryDto
import com.bendey.restaurant.core.network.dto.OpenSessionRequestDto
import com.bendey.restaurant.core.network.dto.OpenSessionResponseDto
import com.bendey.restaurant.core.network.dto.PinLoginRequestDto
import com.bendey.restaurant.core.network.dto.SessionPermissionsDto
import com.bendey.restaurant.core.network.dto.PaymentsReportResponseDto
import com.bendey.restaurant.core.network.dto.PrecuentaResponseDto
import com.bendey.restaurant.core.network.dto.SessionDetailResponseDto
import com.bendey.restaurant.core.network.dto.ProductListResponseDto
import com.bendey.restaurant.core.network.dto.StockSummaryResponseDto
import com.bendey.restaurant.core.network.dto.RestaurantTableDto
import com.bendey.restaurant.core.network.dto.StaffOptionDto
import com.bendey.restaurant.core.network.dto.StaffManagementDto
import com.bendey.restaurant.core.network.dto.CreateStaffUserRequestDto
import com.bendey.restaurant.core.network.dto.CreateStaffUserResponseDto
import com.bendey.restaurant.core.network.dto.MenuQrResponseDto
import com.bendey.restaurant.core.network.dto.MenuTokenRegenerateResponseDto
import com.bendey.restaurant.core.network.dto.ProductPublicationChannelsDto
import com.bendey.restaurant.core.network.dto.ProductPublicationChannelsUpdateDto
import com.bendey.restaurant.core.network.dto.ProductPublicationChannelsUpdateResponseDto
import com.bendey.restaurant.core.network.dto.StaffMenuSettingsDto
import com.bendey.restaurant.core.network.dto.StaffMenuSettingsUpdateDto
import com.bendey.restaurant.core.network.dto.StaffMenuSettingsUpdateResponseDto
import com.bendey.restaurant.core.network.dto.TableMenuQrDto
import com.bendey.restaurant.core.network.dto.TableMenuQrRotateResponseDto
import com.bendey.restaurant.core.network.dto.SetUserStaffRequestDto
import com.bendey.restaurant.core.network.dto.SetUserStaffResponseDto
import com.bendey.restaurant.core.network.dto.SuccessResponseDto
import com.bendey.restaurant.core.network.dto.PublicApplicationsResponseDto
import com.bendey.restaurant.core.network.dto.PublicRegisterRequestDto
import com.bendey.restaurant.core.network.dto.PublicRegisterResponseDto
import com.bendey.restaurant.core.network.dto.TenantByRucDto
import com.bendey.restaurant.core.network.dto.ValidateRucRequestDto
import com.bendey.restaurant.core.network.dto.ValidateRucResponseDto
import com.bendey.restaurant.core.network.dto.UpdateComandaNotesRequestDto
import com.bendey.restaurant.core.network.dto.UpdateComandaStatusRequestDto
import com.bendey.restaurant.core.network.dto.ProductDeleteCheckDto
import com.bendey.restaurant.core.network.dto.UpdateProductRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface PublicApi {
    @GET("/api/public/tenant-by-ruc")
    suspend fun getTenantByRuc(@Query("ruc") ruc: String): TenantByRucDto

    @POST("/api/public/validate-ruc")
    suspend fun validateRuc(@Body body: ValidateRucRequestDto): ValidateRucResponseDto

    @POST("/api/public/register")
    suspend fun registerTenant(@Body body: PublicRegisterRequestDto): PublicRegisterResponseDto

    @GET("/api/public/applications")
    suspend fun listApplications(): PublicApplicationsResponseDto

    /** Contacto de soporte de Bendey (público): el registro deriva ahí a un restaurante de Ecuador. */
    @GET("/api/public/support")
    suspend fun getSupport(): com.bendey.restaurant.core.network.dto.SupportConfigDto
}

interface AuthApi {
    @POST("/api/login")
    suspend fun login(@Body body: EmailLoginRequestDto): LoginResponseDto

    @POST("/api/restaurant/auth/pin")
    suspend fun pinLogin(@Body body: PinLoginRequestDto): LoginResponseDto

    @GET("/api/restaurant/session/permissions")
    suspend fun getSessionPermissions(): SessionPermissionsDto
}

interface RestaurantApi {
    // fresh=1: el backend cachea el dashboard 60 s sin invalidarlo al vender; quien abre el panel
    // o tira para actualizar quiere la foto al día (antes seguía en 0 tras cobrar).
    @GET("/api/restaurant/dashboard")
    suspend fun getDashboard(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("fresh") fresh: Int? = 1,
    ): DashboardResponseDto

    @GET("/api/restaurant/catalog-analytics")
    suspend fun getCatalogAnalytics(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("fresh") fresh: Int? = 1,
    ): CatalogAnalyticsResponseDto

    @GET("/api/restaurant/operational-status")
    suspend fun getOperationalStatus(): OperationalStatusResponseDto

    @GET("/api/restaurant/payments-report")
    suspend fun getPaymentsReport(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("method") method: String? = null,
        @Query("user_id") userId: Int? = null,
        @Query("session_id") sessionId: Int? = null,
    ): PaymentsReportResponseDto

    @GET("/api/restaurant/floors")
    suspend fun listFloors(): ListResponseDto<FloorDto>

    @GET("/api/restaurant/tables")
    suspend fun listTables(
        @Query("floor_id") floorId: Int? = null,
    ): ListResponseDto<RestaurantTableDto>

    @GET("/api/restaurant/staff")
    suspend fun listStaff(): ListResponseDto<StaffOptionDto>

    @GET("/api/restaurant/staff/management")
    suspend fun listStaffManagement(): ListResponseDto<StaffManagementDto>

    @POST("/api/restaurant/staff/users")
    suspend fun createStaffUser(@Body body: CreateStaffUserRequestDto): CreateStaffUserResponseDto

    @PUT("/api/restaurant/users/{userId}/staff")
    suspend fun setUserStaff(
        @Path("userId") userId: Int,
        @Body body: SetUserStaffRequestDto,
    ): SetUserStaffResponseDto

    @POST("/api/restaurant/sessions")
    suspend fun openSession(@Body body: OpenSessionRequestDto): OpenSessionResponseDto

    @PATCH("/api/restaurant/sessions/{sessionId}")
    suspend fun updateSession(
        @Path("sessionId") sessionId: Int,
        @Body body: OpenSessionRequestDto,
    ): SuccessResponseDto

    /** Cierra un pedido que se quedo sin items (sin PIN). El backend rechaza si tiene lineas vigentes. */
    @POST("/api/restaurant/sessions/{sessionId}/close-empty")
    suspend fun closeEmptySession(
        @Path("sessionId") sessionId: Int,
    ): SuccessResponseDto

    @POST("/api/restaurant/sessions/{sessionId}/cancel")
    suspend fun cancelSession(
        @Path("sessionId") sessionId: Int,
        @Body body: CancelSessionRequestDto,
    ): SuccessResponseDto

    @GET("/api/restaurant/orders")
    suspend fun listOpenOrders(
        @Query("order_type") orderType: String? = null,
    ): ListResponseDto<OpenOrderSummaryDto>

    @HTTP(method = "DELETE", path = "/api/restaurant/comandas/{comandaId}", hasBody = true)
    suspend fun cancelComanda(
        @Path("comandaId") comandaId: Int,
        @Body body: CancelComandaRequestDto,
    ): CancelComandaResponseDto

    /**
     * `Idempotency-Key` (uuid v4, uno por carrito): si el envio se repite con la misma key el servidor devuelve
     * la ronda original (`replayed: true`) en vez de crear otra. Con `null` Retrofit omite el header.
     */
    @POST("/api/restaurant/sessions/{sessionId}/orders")
    suspend fun addOrder(
        @retrofit2.http.Path("sessionId") sessionId: Int,
        @Body body: AddOrderRequestDto,
        @retrofit2.http.Header("Idempotency-Key") idempotencyKey: String? = null,
    ): AddOrderResponseDto

    @GET("/api/restaurant/kitchen")
    suspend fun getKitchen(): ListResponseDto<KitchenComandaDto>

    /** R10.1: cola de pedidos del cliente (QR) que esperan revision del personal. */
    @GET("/api/restaurant/table-orders/pending-approval")
    suspend fun listPendingApproval(): ListResponseDto<com.bendey.restaurant.core.network.dto.PendingApprovalOrderDto>

    @POST("/api/restaurant/table-orders/{orderId}/approve")
    suspend fun approveTableOrder(@Path("orderId") orderId: Int): SuccessResponseDto

    @POST("/api/restaurant/table-orders/{orderId}/reject")
    suspend fun rejectTableOrder(
        @Path("orderId") orderId: Int,
        @Body body: com.bendey.restaurant.core.network.dto.RejectTableOrderRequestDto,
    ): SuccessResponseDto

    @PUT("/api/restaurant/comandas/{comandaId}/status")
    suspend fun updateComandaStatus(
        @retrofit2.http.Path("comandaId") comandaId: Int,
        @Body body: UpdateComandaStatusRequestDto,
    ): SuccessResponseDto

    @PUT("/api/restaurant/orders/{orderId}/comandas/status")
    suspend fun updateOrderComandasStatus(
        @retrofit2.http.Path("orderId") orderId: Int,
        @Body body: com.bendey.restaurant.core.network.dto.UpdateOrderComandasStatusRequestDto,
    ): SuccessResponseDto

    @GET("/api/restaurant/sessions/{sessionId}")
    suspend fun getSession(
        @retrofit2.http.Path("sessionId") sessionId: Int,
    ): SessionDetailResponseDto

    @GET("/api/restaurant/sessions/{sessionId}/precuenta")
    suspend fun getPrecuenta(
        @retrofit2.http.Path("sessionId") sessionId: Int,
    ): PrecuentaResponseDto

    @POST("/api/restaurant/sessions/{sessionId}/close")
    suspend fun closeSession(
        @Path("sessionId") sessionId: Int,
    ): SuccessResponseDto

    @POST("/api/restaurant/sessions/{sessionId}/move-table")
    suspend fun moveSessionTable(
        @Path("sessionId") sessionId: Int,
        @Body body: MoveTableRequestDto,
    ): SuccessResponseDto

    @PATCH("/api/restaurant/comandas/{comandaId}/notes")
    suspend fun updateComandaNotes(
        @Path("comandaId") comandaId: Int,
        @Body body: UpdateComandaNotesRequestDto,
    ): SuccessResponseDto

    @POST("/api/restaurant/table-orders/{tableOrderId}/printed")
    suspend fun markTableOrderPrinted(
        @Path("tableOrderId") tableOrderId: Int,
    ): SuccessResponseDto

    @POST("/api/restaurant/sessions/{sessionId}/bill")
    suspend fun billSession(
        @retrofit2.http.Path("sessionId") sessionId: Int,
        @Body body: BillSessionRequestDto,
    ): BillSessionResponseDto

    @POST("/api/restaurant/quick-sale/bill")
    suspend fun billQuickSale(
        @Body body: BillQuickSaleRequestDto,
    ): BillSessionResponseDto

    @POST("/api/restaurant/floors")
    suspend fun createFloor(@Body body: FloorUpsertRequestDto): SuccessResponseDto

    @PUT("/api/restaurant/floors/{id}")
    suspend fun updateFloor(
        @Path("id") id: Int,
        @Body body: FloorUpsertRequestDto,
    ): SuccessResponseDto

    @DELETE("/api/restaurant/floors/{id}")
    suspend fun deleteFloor(@Path("id") id: Int): SuccessResponseDto

    @POST("/api/restaurant/tables")
    suspend fun createTable(@Body body: TableUpsertRequestDto): SuccessResponseDto

    @PUT("/api/restaurant/tables/{id}")
    suspend fun updateTable(
        @Path("id") id: Int,
        @Body body: TableUpsertRequestDto,
    ): SuccessResponseDto

    @DELETE("/api/restaurant/tables/{id}")
    suspend fun deleteTable(@Path("id") id: Int): SuccessResponseDto
}

/** Sonda publica de alcance (sin Authorization): `GET /api/health/live`. */
interface HealthApi {
    @GET("/api/health/live")
    suspend fun live(): okhttp3.ResponseBody
}

interface ProductsApi {
    /** Senal de invalidacion de cache (no el catalogo en si): `catalog_updated_at`. */
    @GET("/api/products/catalog-version")
    suspend fun getCatalogVersion(): com.bendey.restaurant.core.network.dto.CatalogVersionDto

    @GET("/api/products")
    suspend fun listProducts(
        @Query("q") query: String = "",
        @Query("restaurant_only") restaurantOnly: String = "true",
        @Query("active_only") activeOnly: String = "true",
        @Query("inactive_only") inactiveOnly: String? = null,
        @Query("catalog_only") catalogOnly: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 40,
        @Query("category_id") categoryId: Int? = null,
        @Query("preparation_area_id") preparationAreaId: Int? = null,
        @Query("branch_id") branchId: Int? = null,
        @Query("report") report: Boolean? = null,
        @Query("stock_less_than") stockLessThan: Double? = null,
        @Query("product_type_filter") productTypeFilter: String? = null,
    ): ProductListResponseDto

    @GET("/api/products/{id}")
    suspend fun getProduct(@Path("id") id: Int): ProductDetailResponseDto

    @POST("/api/products")
    suspend fun createProduct(@Body body: CreateProductRequestDto): ProductDataResponseDto

    @PUT("/api/products/{id}")
    suspend fun updateProduct(
        @Path("id") id: Int,
        @Body body: UpdateProductRequestDto,
    ): ProductUpdateResponseDto

    @POST("/api/products/bulk-visibility")
    suspend fun bulkVisibility(@Body body: BulkVisibilityRequestDto): BulkPlacesResponseDto

    @POST("/api/products/bulk-branches")
    suspend fun bulkBranches(@Body body: BulkBranchesRequestDto): BulkPlacesResponseDto

    @DELETE("/api/products/{id}")
    suspend fun deleteProduct(@Path("id") id: Int): SuccessResponseDto

    @GET("/api/products/{id}/delete-check")
    suspend fun deleteCheck(@Path("id") id: Int): ProductDeleteCheckDto

    @GET("/api/products/{id}/combos")
    suspend fun combosUsingProduct(@Path("id") id: Int): ListResponseDto<ComboRefDto>

    @PATCH("/api/products/{id}/toggle")
    suspend fun toggleProduct(@Path("id") id: Int): SuccessResponseDto

    @GET("/api/categories")
    suspend fun listCategories(
        @Query("view") view: String = "resto",
        /** 1 = solo las que tienen algo vendible en la sucursal (botones al vender). */
        @Query("with_products") withProducts: Int? = null,
        @Query("branch_id") branchId: Int? = null,
        @Query("counts") counts: Int? = null,
    ): ListResponseDto<CategoryDto>

    @POST("/api/categories")
    suspend fun createCategory(@Body body: CategoryUpsertRequestDto): CategoryDataResponseDto

    @PUT("/api/categories/{id}")
    suspend fun updateCategory(
        @Path("id") id: Int,
        @Body body: CategoryUpsertRequestDto,
    ): CategoryDataResponseDto

    @DELETE("/api/categories/{id}")
    suspend fun deleteCategory(@Path("id") id: Int): SuccessResponseDto

    @POST("/api/products/bulk-import/restaurant")
    suspend fun bulkImportRestaurant(@Body body: BulkImportRequestDto): BulkImportResponseDto

    @GET("/api/inventory/stock-summary")
    suspend fun getStockSummary(
        @Query("product_ids") productIds: String,
        // El stock de la sucursal activa, no la suma de todas.
        @Query("scope") scope: String = "branch",
    ): StockSummaryResponseDto
}

interface DigitalMenuApi {
    @GET("/api/restaurant/menu/settings")
    suspend fun getMenuSettings(): StaffMenuSettingsDto

    @PUT("/api/restaurant/menu/settings")
    suspend fun updateMenuSettings(@Body body: StaffMenuSettingsUpdateDto): StaffMenuSettingsUpdateResponseDto

    @POST("/api/restaurant/menu/regenerate-token")
    suspend fun regenerateMenuToken(): MenuTokenRegenerateResponseDto

    @GET("/api/products/{id}/publication-channels")
    suspend fun getProductPublicationChannels(@Path("id") productId: Int): ProductPublicationChannelsDto

    @PUT("/api/products/{id}/publication-channels")
    suspend fun setProductPublicationChannels(
        @Path("id") productId: Int,
        @Body body: ProductPublicationChannelsUpdateDto,
    ): ProductPublicationChannelsUpdateResponseDto

    @GET("/api/restaurant/menu/qr")
    suspend fun getMenuQr(): MenuQrResponseDto

    @GET("/api/restaurant/menu/tables/{id}/menu-qr")
    suspend fun getTableMenuQr(
        @Path("id") tableId: Int,
        @Query("png") png: Int? = null,
    ): TableMenuQrDto

    @POST("/api/restaurant/menu/tables/{id}/rotate-menu-token")
    suspend fun rotateTableMenuToken(@Path("id") tableId: Int): TableMenuQrRotateResponseDto
}
