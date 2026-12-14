package com.bendey.restaurant.core.network.api

import com.bendey.restaurant.core.network.dto.AddCashMovementRequestDto
import com.bendey.restaurant.core.network.dto.CashMovementDto
import com.bendey.restaurant.core.network.dto.CashMovementResponseDto
import com.bendey.restaurant.core.network.dto.CashSessionDto
import com.bendey.restaurant.core.network.dto.CashSessionResponseDto
import com.bendey.restaurant.core.network.dto.PaymentMethodDto
import com.bendey.restaurant.core.network.dto.CloseCashSessionRequestDto
import com.bendey.restaurant.core.network.dto.ListResponseDto
import com.bendey.restaurant.core.network.dto.MovementsReportResponseDto
import com.bendey.restaurant.core.network.dto.OpenCashSessionRequestDto
import com.bendey.restaurant.core.network.dto.SessionProductsReportResponseDto
import com.bendey.restaurant.core.network.dto.CashSessionReportResponseDto
import com.bendey.restaurant.core.network.dto.SaveArqueoRequestDto
import com.bendey.restaurant.core.network.dto.SaveArqueoResponseDto
import com.bendey.restaurant.core.network.dto.AddBankMovementRequestDto
import com.bendey.restaurant.core.network.dto.BankMovementDto
import com.bendey.restaurant.core.network.dto.BankMovementsReportResponseDto
import com.bendey.restaurant.core.network.dto.BankAccountDto
import com.bendey.restaurant.core.network.dto.BankAccountUpsertRequestDto
import com.bendey.restaurant.core.network.dto.PaymentMethodUpsertRequestDto
import com.bendey.restaurant.core.network.dto.SuccessResponseDto
import com.bendey.restaurant.core.network.dto.OpeningSuggestionsResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface CashbankApi {
    @GET("/api/cashbank/sessions/open")
    suspend fun getOpenSession(
        @Query("branch_id") branchId: Int? = null,
    ): CashSessionResponseDto

    @GET("/api/cashbank/sessions/opening-suggestions")
    suspend fun openingSuggestions(
        @Query("branch_id") branchId: Int,
    ): OpeningSuggestionsResponseDto

    @POST("/api/cashbank/sessions")
    suspend fun openSession(
        @Body body: OpenCashSessionRequestDto,
    ): CashSessionResponseDto

    @POST("/api/cashbank/sessions/{sessionId}/close")
    suspend fun closeSession(
        @Path("sessionId") sessionId: Int,
        @Body body: CloseCashSessionRequestDto = CloseCashSessionRequestDto(),
    ): CashSessionResponseDto

    @GET("/api/cashbank/sessions")
    suspend fun listSessions(
        @Query("branch_id") branchId: Int? = null,
    ): ListResponseDto<CashSessionDto>

    @GET("/api/cashbank/sessions/{sessionId}")
    suspend fun getSession(
        @Path("sessionId") sessionId: Int,
    ): CashSessionResponseDto

    @GET("/api/cashbank/sessions/{sessionId}/report")
    suspend fun getSessionReport(
        @Path("sessionId") sessionId: Int,
    ): CashSessionReportResponseDto

    @POST("/api/cashbank/sessions/{sessionId}/arqueo")
    suspend fun saveArqueo(
        @Path("sessionId") sessionId: Int,
        @Body body: SaveArqueoRequestDto,
    ): SaveArqueoResponseDto

    @GET("/api/cashbank/sessions/{sessionId}/movements")
    suspend fun listMovements(
        @Path("sessionId") sessionId: Int,
    ): ListResponseDto<CashMovementDto>

    @POST("/api/cashbank/sessions/{sessionId}/movements")
    suspend fun addMovement(
        @Path("sessionId") sessionId: Int,
        @Body body: AddCashMovementRequestDto,
    ): CashMovementResponseDto

    @GET("/api/cashbank/payment-methods")
    suspend fun listPaymentMethods(
        @Query("all") all: String? = "1",
    ): ListResponseDto<PaymentMethodDto>

    @POST("/api/cashbank/payment-methods")
    suspend fun createPaymentMethod(@Body body: PaymentMethodUpsertRequestDto): SuccessResponseDto

    @PUT("/api/cashbank/payment-methods/{id}")
    suspend fun updatePaymentMethod(
        @Path("id") id: Int,
        @Body body: PaymentMethodUpsertRequestDto,
    ): SuccessResponseDto

    @DELETE("/api/cashbank/payment-methods/{id}")
    suspend fun deletePaymentMethod(@Path("id") id: Int): SuccessResponseDto

    @GET("/api/cashbank/bank-accounts")
    suspend fun listBankAccounts(
        @Query("all") all: String? = "1",
    ): ListResponseDto<BankAccountDto>

    @POST("/api/cashbank/bank-accounts")
    suspend fun createBankAccount(@Body body: BankAccountUpsertRequestDto): SuccessResponseDto

    @PUT("/api/cashbank/bank-accounts/{id}")
    suspend fun updateBankAccount(
        @Path("id") id: Int,
        @Body body: BankAccountUpsertRequestDto,
    ): SuccessResponseDto

    @GET("/api/cashbank/bank-accounts/{id}/movements")
    suspend fun listBankMovements(@Path("id") id: Int): ListResponseDto<BankMovementDto>

    @POST("/api/cashbank/bank-accounts/{id}/movements")
    suspend fun addBankMovement(
        @Path("id") id: Int,
        @Body body: AddBankMovementRequestDto,
    ): SuccessResponseDto

    @GET("/api/cashbank/reports/movements")
    suspend fun listMovementsReport(
        @Query("branch_id") branchId: Int? = null,
        @Query("user_id") userId: Int? = null,
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null,
        @Query("session_id") sessionId: Int? = null,
        @Query("type") type: String? = null,
        @Query("payment_method") paymentMethod: String? = null,
        @Query("page") page: Int? = null,
        @Query("per_page") perPage: Int? = null,
    ): MovementsReportResponseDto

    /**
     * Mitad no efectiva de la pantalla de movimientos: mismos filtros, pero sobre Yape/Plin/tarjeta y
     * CON los egresos. Sin esto el panel electronico no tiene ningun total y solo lista cobros.
     */
    @GET("/api/cashbank/reports/bank-movements")
    suspend fun listBankMovementsReport(
        @Query("branch_id") branchId: Int? = null,
        @Query("user_id") userId: Int? = null,
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null,
        @Query("session_id") sessionId: Int? = null,
        @Query("type") type: String? = null,
        @Query("payment_method") paymentMethod: String? = null,
        /** Solo lo registrado a mano desde Caja (sin cobros de venta). */
        @Query("only_manual") onlyManual: Boolean? = null,
    ): BankMovementsReportResponseDto

    @GET("/api/cashbank/sessions/{sessionId}/report/products")
    suspend fun getSessionProductsReport(
        @Path("sessionId") sessionId: Int,
    ): SessionProductsReportResponseDto
}
