package com.bendey.restaurant.core.data.repository

import com.bendey.restaurant.core.domain.cash.mergeSalesByMethod
import com.bendey.restaurant.core.data.cache.OperationalDataCache
import com.bendey.restaurant.core.data.session.SessionManager
import com.bendey.restaurant.core.domain.cash.BankMethodTotals
import com.bendey.restaurant.core.domain.cash.BankMovementRow
import com.bendey.restaurant.core.domain.cash.BankMovementsSummary
import com.bendey.restaurant.core.domain.cash.AddCashMovementInput
import com.bendey.restaurant.core.domain.cash.CashBankAccount
import com.bendey.restaurant.core.domain.cash.CashBankMovement
import com.bendey.restaurant.core.domain.cash.CashCancelledSaleRow
import com.bendey.restaurant.core.domain.cash.CashMethodBalance
import com.bendey.restaurant.core.domain.cash.CashMethodBalanceInput
import com.bendey.restaurant.core.domain.cash.CashMethodTotal
import com.bendey.restaurant.core.domain.cash.CashOpeningSuggestions
import com.bendey.restaurant.core.domain.cash.CashSuggestedMethodBalance
import com.bendey.restaurant.core.domain.cash.CashPendingRefundRow
import com.bendey.restaurant.core.domain.cash.CashMovement
import com.bendey.restaurant.core.domain.cash.CashMovementType
import com.bendey.restaurant.core.domain.cash.CashPaymentMethod
import com.bendey.restaurant.core.domain.cash.CashReportRow
import com.bendey.restaurant.core.domain.cash.CashRepository
import com.bendey.restaurant.core.domain.cash.CashSession
import com.bendey.restaurant.core.domain.cash.CashSessionBrief
import com.bendey.restaurant.core.domain.cash.CashSessionReport
import com.bendey.restaurant.core.domain.cash.CashSessionStatus
import com.bendey.restaurant.core.domain.cash.CashFilterUser
import com.bendey.restaurant.core.domain.cash.CashMethodTotalWithCount
import com.bendey.restaurant.core.domain.cash.CashMovementReportRow
import com.bendey.restaurant.core.domain.cash.CashMovementsReportPage
import com.bendey.restaurant.core.domain.cash.CashMovementsReportQuery
import com.bendey.restaurant.core.domain.cash.CashMovementsReportSummary
import com.bendey.restaurant.core.domain.cash.CashPaymentDetailRow
import com.bendey.restaurant.core.domain.cash.CashPaymentsReport
import com.bendey.restaurant.core.domain.cash.CashSessionComboComponent
import com.bendey.restaurant.core.domain.cash.CashSessionProductSold
import com.bendey.restaurant.core.domain.cash.CashSessionProductsReport
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.model.CashSessionSnapshot
import com.bendey.restaurant.core.network.api.CashbankApi
import com.bendey.restaurant.core.network.client.TenantRetrofitProvider
import com.bendey.restaurant.core.network.dto.AddCashMovementRequestDto
import com.bendey.restaurant.core.network.dto.AddBankMovementRequestDto
import com.bendey.restaurant.core.network.dto.BankAccountDto
import com.bendey.restaurant.core.network.dto.BankMovementDto
import com.bendey.restaurant.core.network.dto.BankAccountUpsertRequestDto
import com.bendey.restaurant.core.network.dto.CashCancelledSaleRowDto
import com.bendey.restaurant.core.network.dto.CashMethodTotalDto
import com.bendey.restaurant.core.network.dto.PaymentMethodDto
import com.bendey.restaurant.core.network.dto.PaymentMethodUpsertRequestDto
import com.bendey.restaurant.core.network.dto.CashMovementDto
import com.bendey.restaurant.core.network.dto.CashReportRowDto
import com.bendey.restaurant.core.network.dto.CashSessionDto
import com.bendey.restaurant.core.network.dto.CashSessionReportDto
import com.bendey.restaurant.core.network.dto.CloseCashSessionRequestDto
import com.bendey.restaurant.core.network.dto.MethodBalanceInputDto
import com.bendey.restaurant.core.network.dto.OpenCashSessionRequestDto
import com.bendey.restaurant.core.network.api.RestaurantApi
import com.bendey.restaurant.core.network.dto.MovementReportRowDto
import com.bendey.restaurant.core.network.dto.MovementsReportSummaryDto
import com.bendey.restaurant.core.network.dto.SaveArqueoRequestDto
import com.bendey.restaurant.core.network.dto.SessionComboComponentDto
import com.bendey.restaurant.core.network.dto.SessionProductSoldDto
import com.bendey.restaurant.core.network.error.ErrorFlow
import com.bendey.restaurant.core.network.error.apiCall
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CashRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
    private val sessionManager: SessionManager,
    private val operationalDataCache: OperationalDataCache,
) : CashRepository {

    /** R10.5: cualquier cambio de metodos de pago / cuentas / series / contactos descarta la cache de cobro. */
    private suspend inline fun <T> mutating(crossinline block: suspend () -> T): AppResult<T> {
        val result = apiCall { block() }
        if (result is AppResult.Success) operationalDataCache.clearCheckoutMeta()
        return result
    }


    override suspend fun getOpenSession(branchId: Int?): AppResult<CashSession?> = apiCall {
        val dto = tenantRetrofitProvider.create<CashbankApi>()
            .getOpenSession(branchId?.takeIf { it > 0 })
            .data
        if (dto == null) {
            sessionManager.setCashSession(null)
            null
        } else {
            dto.toDomain().also { persistSnapshot(it) }
        }
    }

    override suspend fun openSession(
        branchId: Int,
        openingBalance: Double,
        notes: String?,
        methodBalances: List<CashMethodBalanceInput>,
        openingReason: String?,
    ): AppResult<CashSession> = apiCall(ErrorFlow.CASH) {
        val dto = tenantRetrofitProvider.create<CashbankApi>().openSession(
            OpenCashSessionRequestDto(
                branchId = branchId,
                openingBalance = openingBalance,
                notes = notes?.takeIf { it.isNotBlank() },
                methodBalances = methodBalances.toDtoOrNull(),
                openingReason = openingReason?.trim()?.takeIf { it.isNotEmpty() },
            ),
        ).data ?: error("No se pudo abrir la caja")
        dto.toDomain().also { persistSnapshot(it) }
    }

    override suspend fun closeSession(
        sessionId: Int,
        closingBalance: Double?,
        notes: String?,
        arqueo: Map<String, Int>?,
        methodBalances: List<CashMethodBalanceInput>,
    ): AppResult<CashSession> = apiCall(ErrorFlow.CASH) {
        val response = tenantRetrofitProvider.create<CashbankApi>().closeSession(
            sessionId = sessionId,
            body = CloseCashSessionRequestDto(
                closingBalance = closingBalance,
                notes = notes?.takeIf { it.isNotBlank() },
                arqueo = arqueo?.takeIf { it.values.any { qty -> qty > 0 } },
                methodBalances = methodBalances.toDtoOrNull(),
            ),
        )
        val dto = response.data ?: error("No se pudo cerrar la caja")
        sessionManager.setCashSession(null)
        dto.toDomain().let { it.copy(counted = response.counted ?: it.counted) }
    }

    override suspend fun openingSuggestions(branchId: Int): AppResult<CashOpeningSuggestions> = apiCall(ErrorFlow.CASH) {
        val response = tenantRetrofitProvider.create<CashbankApi>().openingSuggestions(branchId)
        CashOpeningSuggestions(
            methods = response.data.map { CashSuggestedMethodBalance(method = it.method, name = it.name, suggested = it.suggested) },
            lastClosing = response.cash?.takeIf { it.hasPrevious }?.let { it.counted ?: it.expected },
        )
    }

    /** Sin montos no se manda el campo: el backend abre cada método con lo sugerido. */
    private fun List<CashMethodBalanceInput>.toDtoOrNull(): List<MethodBalanceInputDto>? =
        takeIf { it.isNotEmpty() }?.map { MethodBalanceInputDto(method = it.method, amount = it.amount) }

    override suspend fun listSessions(branchId: Int?): AppResult<List<CashSessionBrief>> = apiCall {
        tenantRetrofitProvider.create<CashbankApi>()
            .listSessions(branchId?.takeIf { it > 0 })
            .data
            .map { it.toBrief() }
    }

    override suspend fun getSessionReport(sessionId: Int): AppResult<CashSessionReport> = apiCall {
        tenantRetrofitProvider.create<CashbankApi>()
            .getSessionReport(sessionId)
            .data
            ?.toDomain()
            ?: error("Reporte no disponible")
    }

    override suspend fun saveArqueo(sessionId: Int, arqueo: Map<String, Int>): AppResult<Double> = apiCall(ErrorFlow.CASH) {
        tenantRetrofitProvider.create<CashbankApi>()
            .saveArqueo(sessionId, SaveArqueoRequestDto(arqueo = arqueo))
            .sum ?: 0.0
    }

    override suspend fun listMovements(sessionId: Int): AppResult<List<CashMovement>> = apiCall {
        tenantRetrofitProvider.create<CashbankApi>()
            .listMovements(sessionId)
            .data
            .map { it.toDomain() }
    }

    override suspend fun listOtherMethodMovements(sessionId: Int): AppResult<List<CashMovement>> = apiCall {
        tenantRetrofitProvider.create<CashbankApi>()
            .listBankMovementsReport(sessionId = sessionId, onlyManual = true)
            .data
            .filter { it.manual }
            .map { r ->
                CashMovement(
                    id = r.id,
                    type = if (r.type == "credit") CashMovementType.INCOME else CashMovementType.EXPENSE,
                    category = r.category,
                    reference = r.reference,
                    amount = r.amount,
                    notes = null,
                    titular = r.titular.ifBlank { null },
                    createdAt = r.date,
                    paymentMethod = r.method,
                    otherMethod = true,
                    cancelled = !r.cancelledAt.isNullOrBlank(),
                )
            }
    }

    override suspend fun addMovement(
        sessionId: Int,
        input: AddCashMovementInput,
    ): AppResult<CashMovement> = apiCall(ErrorFlow.CASH) {
        val dto = tenantRetrofitProvider.create<CashbankApi>().addMovement(
            sessionId = sessionId,
            body = AddCashMovementRequestDto(
                type = input.type.apiValue,
                category = input.category,
                reference = input.reference.takeIf { it.isNotBlank() },
                paymentMethod = input.paymentMethod.ifBlank { "cash" },
                amount = input.amount,
                notes = input.notes.takeIf { it.isNotBlank() },
                titular = input.titular.takeIf { it.isNotBlank() },
            ),
        ).data ?: error("Movimiento no registrado")
        dto.toDomain()
    }

    override suspend fun listPaymentMethods(): AppResult<List<CashPaymentMethod>> = apiCall {
        tenantRetrofitProvider.create<CashbankApi>()
            .listPaymentMethods()
            .data
            .map { it.toPaymentMethodDomain() }
    }

    override suspend fun createPaymentMethod(
        name: String,
        code: String,
        destinationType: String,
        bankAccountId: Int?,
    ): AppResult<Unit> = mutating {
        tenantRetrofitProvider.create<CashbankApi>().createPaymentMethod(
            PaymentMethodUpsertRequestDto(
                name = name,
                code = code,
                destinationType = destinationType,
                bankAccountId = bankAccountId,
            ),
        )
        Unit
    }

    override suspend fun updatePaymentMethod(
        id: Int,
        name: String,
        code: String,
        destinationType: String,
        bankAccountId: Int?,
        active: Boolean,
    ): AppResult<Unit> = mutating {
        tenantRetrofitProvider.create<CashbankApi>().updatePaymentMethod(
            id = id,
            body = PaymentMethodUpsertRequestDto(
                name = name,
                code = code,
                destinationType = destinationType,
                bankAccountId = bankAccountId,
                active = active,
            ),
        )
        Unit
    }

    override suspend fun deletePaymentMethod(id: Int): AppResult<Unit> = mutating {
        tenantRetrofitProvider.create<CashbankApi>().deletePaymentMethod(id)
        Unit
    }

    override suspend fun listBankAccounts(): AppResult<List<CashBankAccount>> = apiCall {
        tenantRetrofitProvider.create<CashbankApi>()
            .listBankAccounts()
            .data
            .map { it.toBankAccountDomain() }
    }

    override suspend fun createBankAccount(
        name: String,
        bankName: String,
        accountNumber: String,
        currency: String,
        type: String,
        paymentMethod: String,
        initialBalance: Double,
    ): AppResult<Unit> = mutating {
        tenantRetrofitProvider.create<CashbankApi>().createBankAccount(
            BankAccountUpsertRequestDto(
                name = name,
                bankName = bankName,
                accountNumber = accountNumber,
                currency = currency,
                type = type,
                paymentMethod = paymentMethod,
                initialBalance = initialBalance,
            ),
        )
        Unit
    }

    override suspend fun updateBankAccount(
        id: Int,
        name: String,
        bankName: String,
        accountNumber: String,
        type: String,
        paymentMethod: String,
        active: Boolean,
    ): AppResult<Unit> = mutating {
        tenantRetrofitProvider.create<CashbankApi>().updateBankAccount(
            id = id,
            body = BankAccountUpsertRequestDto(
                name = name,
                bankName = bankName,
                accountNumber = accountNumber,
                type = type,
                paymentMethod = paymentMethod,
                active = active,
            ),
        )
        Unit
    }

    override suspend fun listBankMovements(accountId: Int): AppResult<List<CashBankMovement>> = apiCall {
        tenantRetrofitProvider.create<CashbankApi>()
            .listBankMovements(accountId)
            .data
            .map { it.toMovementDomain() }
    }

    override suspend fun addBankMovement(
        accountId: Int,
        type: String,
        description: String,
        reference: String,
        amount: Double,
        date: String,
    ): AppResult<Unit> = apiCall {
        tenantRetrofitProvider.create<CashbankApi>().addBankMovement(
            id = accountId,
            body = AddBankMovementRequestDto(
                type = type,
                description = description,
                reference = reference.takeIf { it.isNotBlank() },
                amount = amount,
                date = date,
            ),
        )
        Unit
    }

    override suspend fun listMovementsReport(query: CashMovementsReportQuery): AppResult<CashMovementsReportPage> =
        fetchMovementsReport(query)

    override suspend fun listMovementsReportAll(query: CashMovementsReportQuery): AppResult<CashMovementsReportPage> =
        fetchMovementsReport(query.copy(page = 1, perPage = 0))

    override suspend fun bankMovementsSummary(
        query: CashMovementsReportQuery,
    ): AppResult<BankMovementsSummary> = apiCall {
        val r = tenantRetrofitProvider.create<CashbankApi>().listBankMovementsReport(
            branchId = query.branchId,
            userId = query.userId,
            dateFrom = query.dateFrom,
            dateTo = query.dateTo,
            sessionId = query.sessionId,
            type = query.type?.trim()?.takeIf { it.isNotEmpty() },
            paymentMethod = query.paymentMethod?.trim()?.takeIf { it.isNotEmpty() },
        )
        val s = r.summary
        BankMovementsSummary(
            totalRows = s?.totalRows ?: 0,
            sumIncome = s?.sumIncome ?: 0.0,
            sumExpense = s?.sumExpense ?: 0.0,
            netMovement = s?.netMovement ?: 0.0,
            byMethod = s?.byMethod.orEmpty().map {
                BankMethodTotals(
                    method = it.method,
                    income = it.income,
                    expense = it.expense,
                    net = it.net,
                    incomeCount = it.incomeCount,
                    expenseCount = it.expenseCount,
                )
            },
            rows = r.data.map {
                BankMovementRow(
                    id = it.id,
                    date = it.date,
                    isIncome = it.type == "credit",
                    amount = it.amount,
                    method = it.method,
                    accountName = it.accountName,
                    description = it.description,
                    reference = it.reference,
                    userName = it.userName,
                )
            },
        )
    }

    override suspend fun getPaymentsReport(
        from: String,
        to: String,
        method: String?,
        userId: Int?,
        sessionId: Int?,
    ): AppResult<CashPaymentsReport> = apiCall {
        val response = tenantRetrofitProvider.create<RestaurantApi>().getPaymentsReport(
            from = from,
            to = to,
            method = method?.trim()?.takeIf { it.isNotEmpty() },
            userId = userId,
            sessionId = sessionId,
        )
        CashPaymentsReport(
            byMethod = response.byMethod.map {
                CashMethodTotalWithCount(method = it.method, total = it.total, count = it.count)
            },
            totalIncome = response.totalIncome,
            totalCount = response.totalCount,
            detail = response.detail.map {
                CashPaymentDetailRow(
                    date = it.date,
                    saleNumber = it.saleNumber,
                    orderCode = it.orderCode,
                    orderType = it.orderType,
                    userName = it.userName,
                    method = it.method,
                    amount = it.amount,
                    reference = it.reference,
                )
            },
        )
    }

    override suspend fun getSessionProductsReport(sessionId: Int): AppResult<CashSessionProductsReport> = apiCall {
        val res = tenantRetrofitProvider.create<CashbankApi>().getSessionProductsReport(sessionId)
        CashSessionProductsReport(
            products = res.data.map { it.toProductSoldDomain() },
            comboComponents = res.comboComponents.map { it.toComboComponentDomain() },
        )
    }

    override suspend fun listCashFilterUsers(): AppResult<List<CashFilterUser>> = apiCall {
        tenantRetrofitProvider.create<RestaurantApi>()
            .listStaff()
            .data
            .map { staff ->
                CashFilterUser(
                    userId = staff.userId,
                    name = staff.displayName?.takeIf { it.isNotBlank() }
                        ?: staff.staffCode?.takeIf { it.isNotBlank() }
                        ?: "#${staff.userId}",
                )
            }
    }

    private suspend fun fetchMovementsReport(query: CashMovementsReportQuery): AppResult<CashMovementsReportPage> = apiCall {
        val response = tenantRetrofitProvider.create<CashbankApi>().listMovementsReport(
            branchId = query.branchId?.takeIf { it > 0 },
            userId = query.userId,
            dateFrom = query.dateFrom?.takeIf { it.isNotBlank() },
            dateTo = query.dateTo?.takeIf { it.isNotBlank() },
            sessionId = query.sessionId,
            type = query.type?.takeIf { it.isNotBlank() },
            paymentMethod = query.paymentMethod?.takeIf { it.isNotBlank() },
            page = query.page.takeIf { query.perPage > 0 },
            perPage = query.perPage.takeIf { it > 0 },
        )
        CashMovementsReportPage(
            rows = response.data.map { it.toMovementReportDomain() },
            total = response.total,
            summary = response.summary?.toSummaryDomain() ?: CashMovementsReportSummary(),
        )
    }

    private suspend fun persistSnapshot(session: CashSession) {
        if (session.status != CashSessionStatus.OPEN) return
        sessionManager.setCashSession(
            CashSessionSnapshot(
                sessionId = session.id,
                branchId = session.branchId,
                openedAtEpochMs = System.currentTimeMillis(),
                openingAmount = session.openingBalance,
                label = session.branchName ?: "Caja abierta",
                expectedBalance = session.expectedBalance,
            ),
        )
    }
}


private fun CashSessionDto.toDomain() = CashSession(
    id = id,
    branchId = branchId,
    branchName = branchName,
    openedByName = openedByName,
    openingBalance = openingBalance,
    expectedBalance = expectedBalance ?: currentBalance ?: openingBalance,
    totalIncome = totalIncome ?: 0.0,
    totalExpense = totalExpense ?: 0.0,
    status = CashSessionStatus.fromApi(status),
    openedAt = openedAt,
    closedAt = closedAt,
    closingBalance = closingBalance,
    difference = difference,
    notes = notes,
    arqueoJson = arqueoJson,
    counted = counted,
)

private fun CashSessionDto.toBrief() = CashSessionBrief(
    id = id,
    branchName = branchName,
    openedByName = openedByName,
    openingBalance = openingBalance,
    closingBalance = closingBalance,
    expectedBalance = expectedBalance ?: currentBalance ?: openingBalance,
    status = CashSessionStatus.fromApi(status),
    openedAt = openedAt,
    closedAt = closedAt,
    difference = difference,
    counted = counted,
)

private fun CashSessionReportDto.toDomain(): CashSessionReport {
    val totalsDto = totals
    return CashSessionReport(
        session = session.toBrief(),
        incomeDetail = incomeDetail.map { it.toDomain() },
        expenseDetail = expenseDetail.map { it.toDomain() },
        cancelledSalesDetail = cancelledSalesDetail.map { it.toDomain() },
        pendingRefunds = pendingRefunds.map {
            CashPendingRefundRow(
                saleId = it.saleId,
                date = it.date,
                docNumber = it.docNumber,
                amount = it.amount,
            )
        },
        salesByMethod = mergeSalesByMethod(
            sales = totalsByMethod?.sales?.map { it.toDomain() }.orEmpty(),
            nonCash = nonCashSalesByMethod.map { it.toDomain() },
        ),
        nonCashSalesByMethod = nonCashSalesByMethod.map { it.toDomain() },
        nonCashByMethod = nonCashByMethod.map { it.toDomain() },
        nonCashMovements = nonCashMovements.orEmpty().map {
            CashReportRow(
                date = it.date,
                type = it.type,
                docNumber = it.description,
                reference = it.reference,
                amount = it.amount,
                paymentMethod = it.paymentMethod,
            )
        },
        methodBalances = methodBalances.map {
            CashMethodBalance(
                method = it.method,
                name = it.name,
                openingSuggested = it.openingSuggested,
                openingBalance = it.openingBalance,
                inflows = it.inflows,
                outflows = it.outflows,
                expected = it.expected,
                counted = it.counted,
                difference = it.difference,
            )
        },
        totalIncome = totalsDto.totalIncome,
        totalExpense = totalsDto.totalExpense,
        totalSales = totalsDto.totalSales,
        finalBalance = totalsDto.finalBalance,
        totalNetSales = totalsDto.totalNetSales ?: totalsDto.totalSales,
        totalVoidedSales = totalsDto.totalVoidedSales ?: 0.0,
        totalPendingRefunds = totalsDto.totalPendingRefunds ?: 0.0,
    )
}

private fun CashReportRowDto.toDomain() = CashReportRow(
    date = date,
    type = type,
    docNumber = docNumber,
    reference = reference,
    amount = amount,
    paymentMethod = paymentMethod,
)

private fun CashMethodTotalDto.toDomain() = CashMethodTotal(method = method, total = total)

private fun CashCancelledSaleRowDto.toDomain() = CashCancelledSaleRow(
    date = date,
    docNumber = docNumber,
    amount = amount,
    paymentMethod = paymentMethod,
    reason = reason,
)

private fun PaymentMethodDto.toPaymentMethodDomain() = CashPaymentMethod(
    id = id,
    name = name,
    code = code,
    destinationType = destinationType,
    bankAccountId = bankAccountId,
    active = active,
)

private fun BankAccountDto.toBankAccountDomain() = CashBankAccount(
    id = id,
    name = name,
    bankName = bankName,
    accountNumber = accountNumber,
    currency = currency,
    balance = balance,
    type = type,
    paymentMethod = paymentMethod,
    active = active,
)

private fun BankMovementDto.toMovementDomain() = CashBankMovement(
    id = id,
    type = type,
    amount = amount,
    description = description,
    reference = reference,
    date = date,
)

private fun CashMovementDto.toDomain() = CashMovement(
    id = id,
    type = CashMovementType.fromApi(type),
    category = category,
    reference = reference,
    amount = amount,
    notes = notes,
    titular = titular,
    createdAt = createdAt,
    paymentMethod = paymentMethod?.ifBlank { null } ?: "cash",
    cancelled = !cancelledAt.isNullOrBlank(),
)

private fun MovementReportRowDto.toMovementReportDomain() = CashMovementReportRow(
    date = date,
    type = type,
    docNumber = docNumber,
    contactName = contactName,
    userName = userName,
    branchName = branchName,
    paymentMethod = paymentMethod,
    amount = amount,
    movementId = movementId,
    cashSessionId = cashSessionId,
    category = category,
    cashReference = cashReference,
    notesDetail = notesDetail,
    cancelledAt = cancelledAt,
    cancelReason = cancelReason,
)

private fun MovementsReportSummaryDto.toSummaryDomain() = CashMovementsReportSummary(
    totalRows = totalRows,
    sumIncome = sumIncome,
    sumExpense = sumExpense,
    netMovement = netMovement,
)

private fun SessionProductSoldDto.toProductSoldDomain() = CashSessionProductSold(
    productId = productId,
    code = code,
    description = description,
    quantity = quantity,
    total = total,
)

private fun SessionComboComponentDto.toComboComponentDomain() = CashSessionComboComponent(
    productId = productId,
    code = code,
    description = description,
    quantity = quantity,
)
