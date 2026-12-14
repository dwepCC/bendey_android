package com.bendey.restaurant.core.domain.cash

import com.bendey.restaurant.core.domain.model.AppResult

interface CashRepository {
    suspend fun getOpenSession(branchId: Int?): AppResult<CashSession?>
    suspend fun openSession(
        branchId: Int,
        openingBalance: Double,
        notes: String?,
        methodBalances: List<CashMethodBalanceInput> = emptyList(),
        /** Por qué se abre con otro monto que el del último cierre. */
        openingReason: String? = null,
    ): AppResult<CashSession>
    suspend fun closeSession(
        sessionId: Int,
        closingBalance: Double?,
        notes: String?,
        arqueo: Map<String, Int>? = null,
        methodBalances: List<CashMethodBalanceInput> = emptyList(),
    ): AppResult<CashSession>
    /** Con cuánto se sugiere abrir: cada método no efectivo y el efectivo del último cierre. */
    suspend fun openingSuggestions(branchId: Int): AppResult<CashOpeningSuggestions>
    suspend fun listSessions(branchId: Int?): AppResult<List<CashSessionBrief>>
    suspend fun getSessionReport(sessionId: Int): AppResult<CashSessionReport>
    suspend fun saveArqueo(sessionId: Int, arqueo: Map<String, Int>): AppResult<Double>
    suspend fun listMovements(sessionId: Int): AppResult<List<CashMovement>>
    /**
     * Ingresos y gastos manuales de la sesión con Yape, Plin, tarjeta o transferencia. Van a la cuenta
     * del método y no a la gaveta, así que [listMovements] no los trae.
     */
    suspend fun listOtherMethodMovements(sessionId: Int): AppResult<List<CashMovement>>
    suspend fun addMovement(
        sessionId: Int,
        input: AddCashMovementInput,
    ): AppResult<CashMovement>
    /** Ingresos, egresos y neto de las cuentas NO efectivas, con los mismos filtros de la pantalla. */
    suspend fun bankMovementsSummary(query: CashMovementsReportQuery): AppResult<BankMovementsSummary>

    suspend fun listPaymentMethods(): AppResult<List<CashPaymentMethod>>
    suspend fun createPaymentMethod(name: String, code: String, destinationType: String, bankAccountId: Int?): AppResult<Unit>
    suspend fun updatePaymentMethod(id: Int, name: String, code: String, destinationType: String, bankAccountId: Int?, active: Boolean): AppResult<Unit>
    suspend fun deletePaymentMethod(id: Int): AppResult<Unit>
    suspend fun listBankAccounts(): AppResult<List<CashBankAccount>>
    suspend fun createBankAccount(name: String, bankName: String, accountNumber: String, currency: String, type: String, paymentMethod: String, initialBalance: Double): AppResult<Unit>
    suspend fun updateBankAccount(id: Int, name: String, bankName: String, accountNumber: String, type: String, paymentMethod: String, active: Boolean): AppResult<Unit>
    suspend fun listBankMovements(accountId: Int): AppResult<List<CashBankMovement>>
    suspend fun addBankMovement(accountId: Int, type: String, description: String, reference: String, amount: Double, date: String): AppResult<Unit>
    suspend fun listMovementsReport(query: CashMovementsReportQuery): AppResult<CashMovementsReportPage>
    suspend fun listMovementsReportAll(query: CashMovementsReportQuery): AppResult<CashMovementsReportPage>
    suspend fun getPaymentsReport(from: String, to: String, method: String?, userId: Int?, sessionId: Int?): AppResult<CashPaymentsReport>
    suspend fun getSessionProductsReport(sessionId: Int): AppResult<CashSessionProductsReport>
    suspend fun listCashFilterUsers(): AppResult<List<CashFilterUser>>
}
