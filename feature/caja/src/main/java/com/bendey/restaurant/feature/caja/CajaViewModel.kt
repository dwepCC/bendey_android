package com.bendey.restaurant.feature.caja

import com.bendey.restaurant.core.domain.locale.Money

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.data.export.BendeyFileShareService
import com.bendey.restaurant.core.data.export.ExportShareResult
import com.bendey.restaurant.core.domain.cash.BankMovementsSummary
import com.bendey.restaurant.core.domain.copy.CashCopy
import com.bendey.restaurant.core.domain.cash.AddCashMovementInput
import com.bendey.restaurant.core.domain.cash.CashBankAccount
import com.bendey.restaurant.core.domain.cash.CashBankMovement
import com.bendey.restaurant.core.domain.cash.CashMethodBalance
import com.bendey.restaurant.core.domain.cash.CashMovement
import com.bendey.restaurant.core.domain.cash.CashMovementType
import com.bendey.restaurant.core.domain.cash.findPossibleDuplicate
import com.bendey.restaurant.core.domain.cash.mergeSessionMovements
import com.bendey.restaurant.core.domain.cash.CashPaymentMethod
import com.bendey.restaurant.core.domain.restaurant.BranchOperationalStatus
import com.bendey.restaurant.core.domain.restaurant.MesasRepository
import com.bendey.restaurant.core.domain.cash.CashRepository
import com.bendey.restaurant.core.domain.cash.CashSession
import com.bendey.restaurant.core.domain.cash.CashSessionBrief
import com.bendey.restaurant.core.domain.cash.CashSessionComboComponent
import com.bendey.restaurant.core.domain.cash.CashSessionProductsReport
import com.bendey.restaurant.core.domain.cash.CashFilterUser
import com.bendey.restaurant.core.domain.cash.CashMovementReportRow
import com.bendey.restaurant.core.domain.cash.CashMovementsReportQuery
import com.bendey.restaurant.core.domain.cash.CashMovementsReportSummary
import com.bendey.restaurant.core.domain.cash.CashPaymentsReport
import com.bendey.restaurant.core.domain.cash.CashSessionProductSold
import com.bendey.restaurant.core.domain.cash.CashSessionReport
import com.bendey.restaurant.core.domain.cash.CashSuggestedMethodBalance
import com.bendey.restaurant.core.domain.cash.methodBalanceInputs
import com.bendey.restaurant.core.domain.cash.openingNeedsReason
import com.bendey.restaurant.core.domain.cash.suggestedAmountText
import com.bendey.restaurant.core.domain.permission.RestaurantPermissions
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.session.UserSessionStore
import com.bendey.restaurant.core.realtime.UiPresence
import com.bendey.restaurant.core.realtime.store.CashStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import com.bendey.restaurant.core.data.printer.DocumentPrintService
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class CajaTab(val label: String) {
    SESSION("Sesión"),
    MOVEMENTS("Movimientos"),
    REPORT("Reporte"),
    HISTORY("Historial"),
    CONFIG("Config"),
}

/**
 * Filtro rápido de fecha para el Historial de cierres. `listSessions` no acepta rango de
 * fechas (ver [com.bendey.restaurant.core.domain.cash.CashRepository]), así que esto filtra
 * en el cliente sobre lo que ya se cargó — no dispara una nueva petición.
 */
enum class HistoryDateFilter(val label: String, val days: Long?) {
    TODAY("Hoy", 0),
    LAST_7_DAYS("7 días", 7),
    LAST_30_DAYS("30 días", 30),
    ALL("Todo", null),
}

data class OpenCashForm(
    val openingBalance: String = "0",
    val notes: String = "",
    /** Otros métodos (Yape, Plin…) con lo que el cajero cerró la última vez. Vacío = no se muestran. */
    val methods: List<CashSuggestedMethodBalance> = emptyList(),
    /** Monto de apertura digitado por método; lo vacío abre con lo sugerido. */
    val methodAmounts: Map<String, String> = emptyMap(),
    /** Con cuánto terminó la sesión anterior; null en la primera. */
    val lastClosing: Double? = null,
    /** Por qué abre con otro monto que el del último cierre. */
    val openingReason: String = "",
)

data class MovementForm(
    val type: CashMovementType = CashMovementType.INCOME,
    val category: String = "ingreso_manual",
    val amount: String = "",
    val reference: String = "",
    val notes: String = "",
    val titular: String = "",
    val paymentMethod: String = "cash",
)

data class PaymentMethodForm(
    val id: Int? = null,
    val name: String = "",
    val code: String = "",
    val destinationType: String = "cash",
    val bankAccountId: Int? = null,
    val active: Boolean = true,
)

data class BankAccountForm(
    val id: Int? = null,
    val name: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    // Moneda del país del tenant («PEN» en Perú, «USD» en Ecuador).
    val currency: String = com.bendey.restaurant.core.domain.locale.TenantLocaleHolder.current.currency,
    val type: String = "bank",
    val paymentMethod: String = "",
    val initialBalance: String = "0",
    val active: Boolean = true,
)

data class BankMovementForm(
    val type: String = "credit",
    val description: String = "",
    val reference: String = "",
    val amount: String = "",
    val date: String = java.time.LocalDate.now().toString(),
)

data class MovementsReportFilter(
    val dateFrom: String = currentMonthStart(),
    val dateTo: String = todayDate(),
    val userId: Int? = null,
    val sessionId: Int? = null,
    val type: String = "",
    val paymentMethod: String = "",
)

data class CloseCashForm(
    val closingBalance: String = "",
    val notes: String = "",
    val useArqueo: Boolean = true,
    val arqueo: Map<String, Int> = emptyArqueo(),
    /** Lo que el cajero confirmó de cada método no efectivo mirando su app; vacío = sin confirmar. */
    val methodCounts: Map<String, String> = emptyMap(),
)

data class CajaUiState(
    val loading: Boolean = false,
    val actionLoading: Boolean = false,
    val tab: CajaTab = CajaTab.SESSION,
    val session: CashSession? = null,
    val movements: List<CashMovement> = emptyList(),
    /** Manuales de la sesión con Yape, Plin… (cuenta del método, no gaveta): se listan, no suman al efectivo. */
    val otherMovements: List<CashMovement> = emptyList(),
    /** Movimiento parecido de los últimos minutos: se pregunta antes de guardar otro igual. */
    val duplicateOf: CashMovement? = null,
    val historySessions: List<CashSessionBrief> = emptyList(),
    val report: CashSessionReport? = null,
    /** Saldo de cada método no efectivo en la caja abierta, para la pestaña Sesión. */
    val sessionMethodBalances: List<CashMethodBalance> = emptyList(),
    val reportSessionId: Int? = null,
    val reportLoading: Boolean = false,
    val paymentMethods: List<CashPaymentMethod> = emptyList(),
    val bankAccounts: List<CashBankAccount> = emptyList(),
    val configLoading: Boolean = false,
    val showPaymentMethodDialog: Boolean = false,
    val showBankAccountDialog: Boolean = false,
    val paymentMethodForm: PaymentMethodForm = PaymentMethodForm(),
    val bankAccountForm: BankAccountForm = BankAccountForm(),
    val operationalStatus: BranchOperationalStatus? = null,
    val showBankMovementsDialog: Boolean = false,
    val bankMovementsAccountId: Int? = null,
    val bankMovementsAccountName: String? = null,
    val bankMovements: List<CashBankMovement> = emptyList(),
    val bankMovementsLoading: Boolean = false,
    val bankMovementForm: BankMovementForm = BankMovementForm(),
    val branchName: String? = null,
    val canViewCashSettings: Boolean = true,
    val canManageCashSettings: Boolean = false,
    val movementsFilter: MovementsReportFilter = MovementsReportFilter(),
    val movementsReportLoading: Boolean = false,
    val movementsReportRows: List<CashMovementReportRow> = emptyList(),
    val movementsReportSummary: CashMovementsReportSummary = CashMovementsReportSummary(),
    /** Ingresos, egresos y neto de Yape/Plin/tarjeta. Sin esto la mitad electronica solo lista cobros
     *  y un egreso pagado con Yape no aparece en ningun total. */
    val bankMovementsSummary: BankMovementsSummary = BankMovementsSummary(),
    val paymentsReport: CashPaymentsReport? = null,
    val filterUsers: List<CashFilterUser> = emptyList(),
    val reportProducts: List<CashSessionProductSold> = emptyList(),
    /** Platos que salieron dentro de combos. Sin importe: ya está contado en la línea del combo. */
    val reportComboComponents: List<CashSessionComboComponent> = emptyList(),
    val movementsExportBusy: Boolean = false,
    val sessionReportExportBusy: Boolean = false,
    /** Habilita "Imprimir" en el Reporte de caja — solo hay impresora directa configurada. */
    val canPrintSessionReport: Boolean = false,
    val sessionReportPrintBusy: Boolean = false,
    val showOpenDialog: Boolean = false,
    val showMovementDialog: Boolean = false,
    val showCloseDialog: Boolean = false,
    /** Ventas de la sesión (netas + por método) para revisar ANTES de confirmar el cierre — campo
     *  propio, separado de `report`/`reportLoading` (los de la pestaña Reporte), para no pisar lo
     *  que el usuario tenga abierto ahí si es una sesión distinta. */
    val closeSummary: CashSessionReport? = null,
    val closeSummaryLoading: Boolean = false,
    val showCloseForceConfirm: Boolean = false,
    val showArqueoDialog: Boolean = false,
    val openForm: OpenCashForm = OpenCashForm(),
    val movementForm: MovementForm = MovementForm(),
    val closeForm: CloseCashForm = CloseCashForm(),
    val arqueoDraft: Map<String, Int> = emptyArqueo(),
    val canPrintArqueo: Boolean = false,
    val arqueoDocBusy: Boolean = false,
    val canOpenCashDrawer: Boolean = false,
    val openingDrawer: Boolean = false,
    val error: String? = null,
    val snackMessage: String? = null,
    val allowsReportExport: Boolean = false,
    val historySearchQuery: String = "",
    val historyDateFilter: HistoryDateFilter = HistoryDateFilter.ALL,
    val reportPickerOpen: Boolean = false,
    val reportPickerQuery: String = "",
) {
    val currentBalance: Double get() = session?.expectedBalance ?: 0.0

    /** Efectivo + otros métodos de la sesión, más reciente primero (para «Últimos movimientos»). */
    val sessionMovements: List<CashMovement> get() = mergeSessionMovements(movements, otherMovements)
}

@HiltViewModel
class CajaViewModel @Inject constructor(
    private val cashRepository: CashRepository,
    private val mesasRepository: MesasRepository,
    private val sessionStore: UserSessionStore,
    private val fileShareService: BendeyFileShareService,
    private val documentPrintService: DocumentPrintService,
    private val cashStore: CashStore,
) : ViewModel() {

    private val arqueoCurrency: NumberFormat get() = Money.currencyFormat()

    private val _uiState = MutableStateFlow(CajaUiState())
    val uiState: StateFlow<CajaUiState> = _uiState.asStateFlow()

    init {
        UiPresence.caja = true
        viewModelScope.launch {
            sessionStore.userSessionFlow.collect { user ->
                val perms = user?.restaurantPermissions.orEmpty()
                val employeeType = user?.user?.employeeType
                _uiState.update {
                    it.copy(
                        branchName = user?.activeBranch?.name,
                        canViewCashSettings = RestaurantPermissions.canViewCashSettings(perms, employeeType),
                        canManageCashSettings = RestaurantPermissions.canManageCashSettings(perms, employeeType),
                        allowsReportExport = user?.allowsReportExport == true,
                    )
                }
            }
        }
        // `restaurant.bill.closed` agenda recovery PARTIAL cash (si UiPresence.caja) que hidrata
        // el cashStore compartido; al cambiar, resincronizamos el estado propio de esta pantalla.
        viewModelScope.launch {
            cashStore.state.drop(1).collect { refresh() }
        }
        refresh()
    }

    override fun onCleared() {
        UiPresence.caja = false
        super.onCleared()
    }

    fun setTab(tab: CajaTab) {
        _uiState.update { it.copy(tab = tab, error = null) }
        when (tab) {
            CajaTab.REPORT -> {
                val sessionId = _uiState.value.reportSessionId
                    ?: _uiState.value.session?.id
                    ?: _uiState.value.historySessions.firstOrNull()?.id
                sessionId?.let { loadReport(it) }
            }
            CajaTab.HISTORY -> loadHistory()
            CajaTab.CONFIG -> if (_uiState.value.canViewCashSettings) loadConfig()
            CajaTab.MOVEMENTS -> loadMovementsReportData()
            else -> Unit
        }
    }

    fun setHistorySearchQuery(query: String) {
        _uiState.update { it.copy(historySearchQuery = query) }
    }

    fun setHistoryDateFilter(filter: HistoryDateFilter) {
        _uiState.update { it.copy(historyDateFilter = filter) }
    }

    fun showReportSessionPicker() {
        _uiState.update { it.copy(reportPickerOpen = true, reportPickerQuery = "") }
    }

    fun dismissReportSessionPicker() {
        _uiState.update { it.copy(reportPickerOpen = false) }
    }

    fun setReportPickerQuery(query: String) {
        _uiState.update { it.copy(reportPickerQuery = query) }
    }

    /** Elegir sesión desde el buscador del Reporte: carga el reporte y cierra la hoja. */
    fun selectReportSession(sessionId: Int) {
        loadReport(sessionId)
        _uiState.update { it.copy(reportPickerOpen = false) }
    }

    private fun loadConfig() {
        viewModelScope.launch {
            _uiState.update { it.copy(configLoading = true, error = null) }
            val methodsResult = cashRepository.listPaymentMethods()
            val accountsResult = cashRepository.listBankAccounts()
            _uiState.update { state ->
                state.copy(
                    configLoading = false,
                    paymentMethods = (methodsResult as? AppResult.Success)?.data.orEmpty(),
                    bankAccounts = (accountsResult as? AppResult.Success)?.data.orEmpty(),
                    error = (methodsResult as? AppResult.Error)?.message
                        ?: (accountsResult as? AppResult.Error)?.message,
                )
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            when (val result = cashRepository.getOpenSession(branchId)) {
                is AppResult.Success -> {
                    val session = result.data
                    _uiState.update {
                        it.copy(
                            loading = false,
                            session = session,
                            showOpenDialog = session == null,
                            arqueoDraft = parseArqueoJson(session?.arqueoJson),
                            closeForm = it.closeForm.copy(
                                closingBalance = "",
                                arqueo = parseArqueoJson(session?.arqueoJson),
                            ),
                        )
                    }
                    session?.let { loadMovements(it.id) }
                        ?: _uiState.update { it.copy(movements = emptyList(), otherMovements = emptyList()) }
                    if (session == null) loadOpeningSuggestions()
                    // Saldos de Yape, Plin… de la caja abierta. Si falla, el bloque no aparece.
                    val balances = session?.let { (cashRepository.getSessionReport(it.id) as? AppResult.Success)?.data?.methodBalances }
                    _uiState.update { it.copy(sessionMethodBalances = balances.orEmpty()) }
                    loadHistory(silent = true)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(loading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
        // Botón "Abrir gaveta": solo si hay impresora de documentos configurada.
        viewModelScope.launch {
            val canOpen = documentPrintService.hasConfiguredPrinter()
            _uiState.update { it.copy(canOpenCashDrawer = canOpen) }
        }
    }

    fun openCashDrawer() {
        if (_uiState.value.openingDrawer) return
        viewModelScope.launch {
            _uiState.update { it.copy(openingDrawer = true) }
            val ok = documentPrintService.openCashDrawer()
            _uiState.update {
                it.copy(
                    openingDrawer = false,
                    snackMessage = when (ok) {
                        true -> "Gaveta abierta"
                        false -> "No se pudo abrir la gaveta"
                        null -> "Configura una impresora de documentos directa"
                    },
                )
            }
        }
    }

    fun showOpenDialog() {
        _uiState.update { it.copy(showOpenDialog = true, openForm = OpenCashForm(), error = null) }
        loadOpeningSuggestions()
    }

    /**
     * El efectivo del último cierre y los otros métodos (Yape, Plin…) para el diálogo de apertura. Si no se
     * puede leer, los otros métodos no aparecen y el backend abre cada uno con lo sugerido.
     */
    private fun loadOpeningSuggestions() {
        viewModelScope.launch {
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id ?: return@launch
            val sug = (cashRepository.openingSuggestions(branchId) as? AppResult.Success)?.data ?: return@launch
            _uiState.update {
                if (!it.showOpenDialog || it.openForm.lastClosing != null || it.openForm.methods.isNotEmpty()) return@update it
                val last = sug.lastClosing
                // No pisa lo que el cajero ya empezó a teclear.
                val prellenar = last != null && last > 0.0 && it.openForm.openingBalance == "0"
                it.copy(
                    openForm = it.openForm.copy(
                        lastClosing = last,
                        openingBalance = if (prellenar) suggestedAmountText(last!!) else it.openForm.openingBalance,
                        methods = sug.methods,
                        methodAmounts = sug.methods.associate { m -> m.method to suggestedAmountText(m.suggested) },
                    ),
                )
            }
        }
    }

    fun dismissOpenDialog() {
        if (_uiState.value.session == null) return
        _uiState.update { it.copy(showOpenDialog = false, error = null) }
    }

    fun updateOpenForm(transform: (OpenCashForm) -> OpenCashForm) {
        _uiState.update { it.copy(openForm = transform(it.openForm)) }
    }

    fun confirmOpenSession() {
        val form = _uiState.value.openForm
        val balance = form.openingBalance.replace(",", ".").toDoubleOrNull() ?: 0.0
        if (balance < 0) {
            _uiState.update { it.copy(error = "Ingresa un monto inicial válido") }
            return
        }
        if (openingNeedsReason(form.lastClosing, form.openingBalance, form.openingReason)) {
            _uiState.update { it.copy(error = CashCopy.OPEN_REASON_REQUIRED) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
                ?: run {
                    _uiState.update { it.copy(actionLoading = false, error = "Sin sucursal activa") }
                    return@launch
                }
            when (val result = cashRepository.openSession(branchId, balance, form.notes, methodBalanceInputs(form.methodAmounts), form.openingReason)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            actionLoading = false,
                            session = result.data,
                            showOpenDialog = false,
                            snackMessage = "Caja abierta",
                            closeForm = CloseCashForm(),
                        )
                    }
                    loadMovements(result.data.id)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(actionLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun showMovementDialog(type: CashMovementType) {
        val category = when (type) {
            CashMovementType.INCOME -> "ingreso_manual"
            CashMovementType.EXPENSE -> "egreso_manual"
        }
        viewModelScope.launch {
            if (_uiState.value.paymentMethods.isEmpty()) {
                when (val result = cashRepository.listPaymentMethods()) {
                    is AppResult.Success -> _uiState.update { it.copy(paymentMethods = result.data) }
                    else -> Unit
                }
            }
            val method = _uiState.value.paymentMethods.firstOrNull { it.active }?.code ?: "cash"
            _uiState.update {
                it.copy(
                    showMovementDialog = true,
                    movementForm = MovementForm(type = type, category = category, paymentMethod = method),
                    error = null,
                )
            }
        }
    }

    fun dismissMovementDialog() {
        _uiState.update { it.copy(showMovementDialog = false, error = null) }
    }

    fun updateMovementForm(transform: (MovementForm) -> MovementForm) {
        _uiState.update { it.copy(movementForm = transform(it.movementForm)) }
    }

    fun confirmMovement() = saveMovement(confirmed = false)

    /** La cajera vio el aviso y quiere registrar otro igual de todas formas. */
    fun confirmDuplicateMovement() = saveMovement(confirmed = true)

    fun dismissDuplicateWarning() {
        _uiState.update { it.copy(duplicateOf = null) }
    }

    private fun saveMovement(confirmed: Boolean) {
        val session = _uiState.value.session ?: return
        val form = _uiState.value.movementForm
        val amount = form.amount.replace(",", ".").toDoubleOrNull()
        if (amount == null || amount <= 0) {
            _uiState.update { it.copy(error = "Ingresa un monto válido") }
            return
        }
        val input = AddCashMovementInput(
            type = form.type,
            category = form.category,
            amount = amount,
            reference = form.reference,
            notes = form.notes,
            paymentMethod = form.paymentMethod,
            titular = form.titular,
        )
        // Aviso, no bloqueo: si en los últimos minutos ya hay uno igual, se pregunta antes de guardar.
        if (!confirmed) {
            val parecido = findPossibleDuplicate(input, _uiState.value.sessionMovements)
            if (parecido != null) {
                _uiState.update { it.copy(duplicateOf = parecido) }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null, duplicateOf = null) }
            when (
                val result = cashRepository.addMovement(session.id, input)
            ) {
                is AppResult.Success -> {
                    refresh()
                    _uiState.update {
                        it.copy(
                            actionLoading = false,
                            showMovementDialog = false,
                            snackMessage = "Movimiento registrado",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(actionLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun showArqueoDialog() {
        val session = _uiState.value.session ?: return
        _uiState.update {
            it.copy(
                showArqueoDialog = true,
                arqueoDraft = parseArqueoJson(session.arqueoJson),
                error = null,
            )
        }
        // Habilita el botón "Imprimir" solo si hay impresora de documentos configurada.
        viewModelScope.launch {
            val canPrint = documentPrintService.hasConfiguredPrinter()
            _uiState.update { it.copy(canPrintArqueo = canPrint) }
        }
    }

    fun dismissArqueoDialog() {
        _uiState.update { it.copy(showArqueoDialog = false, error = null) }
    }

    /**
     * Líneas del arqueo actual (desglose + total contado vs esperado + otros métodos de pago)
     * para PDF/ticket. Los métodos electrónicos (Yape/Plin/Tarjeta/etc.) no pasan por caja física,
     * así que se consultan aparte del conteo de billetes/monedas.
     */
    private suspend fun currentArqueoLines(): List<String>? {
        val session = _uiState.value.session ?: return null
        val nonCashMethods = when (val result = cashRepository.getSessionReport(session.id)) {
            is AppResult.Success -> result.data.nonCashSalesByMethod
            else -> emptyList()
        }
        val text = formatArqueoReportText(
            branchName = session.branchName,
            openedAt = session.openedAt,
            openingBalance = session.openingBalance,
            expectedBalance = session.expectedBalance,
            arqueo = _uiState.value.arqueoDraft,
            currency = arqueoCurrency,
            nonCashMethods = nonCashMethods,
        )
        return text.trimEnd().split("\n")
    }

    fun exportArqueoPdf(context: Context) {
        if (_uiState.value.arqueoDocBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(arqueoDocBusy = true) }
            val lines = currentArqueoLines()
            if (lines == null) {
                _uiState.update { it.copy(arqueoDocBusy = false) }
                return@launch
            }
            val shareResult = withContext(Dispatchers.Main) {
                shareArqueoPdf(context = context, fileShareService = fileShareService, lines = lines)
            }
            _uiState.update {
                it.copy(
                    arqueoDocBusy = false,
                    snackMessage = when (shareResult) {
                        ExportShareResult.Success -> "Conteo de caja exportado en PDF"
                        is ExportShareResult.Failure -> shareResult.userMessage
                    },
                )
            }
        }
    }

    fun printArqueo() {
        if (_uiState.value.arqueoDocBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(arqueoDocBusy = true) }
            val lines = currentArqueoLines()
            if (lines == null) {
                _uiState.update { it.copy(arqueoDocBusy = false) }
                return@launch
            }
            // title = null: las líneas ya empiezan con "ARQUEO DE CAJA" (evita duplicarlo).
            val ok = documentPrintService.printReportTicket(null, lines, force = true)
            _uiState.update {
                it.copy(
                    arqueoDocBusy = false,
                    snackMessage = ok?.message,
                )
            }
        }
    }

    fun setArqueoQty(denomination: String, qty: Int) {
        _uiState.update { state ->
            state.copy(
                arqueoDraft = state.arqueoDraft.toMutableMap().apply {
                    this[denomination] = qty.coerceAtLeast(0)
                },
            )
        }
    }

    fun confirmSaveArqueo() {
        val session = _uiState.value.session ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = cashRepository.saveArqueo(session.id, _uiState.value.arqueoDraft)) {
                is AppResult.Success -> {
                    refresh()
                    _uiState.update {
                        it.copy(
                            actionLoading = false,
                            showArqueoDialog = false,
                            snackMessage = "Conteo guardado · ${String.format("%.2f", result.data)}",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(actionLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun showCloseDialog() {
        val session = _uiState.value.session ?: return
        viewModelScope.launch {
            val operational = when (val result = mesasRepository.getOperationalStatus()) {
                is AppResult.Success -> result.data
                else -> null
            }
            _uiState.update {
                it.copy(
                    showCloseDialog = true,
                    error = null,
                    operationalStatus = operational,
                    closeSummary = null,
                    closeSummaryLoading = true,
                    // El efectivo contado NUNCA se prellena con el esperado: quien cierra debe contarlo o digitarlo.
                    closeForm = CloseCashForm(
                        closingBalance = "",
                        useArqueo = true,
                        arqueo = parseArqueoJson(session.arqueoJson),
                    ),
                )
            }
        }
        // Ventas netas y por método de ESTA sesión, para revisar antes de confirmar el cierre.
        // Antes el diálogo solo mostraba el saldo esperado — sin ningún detalle de lo vendido, el
        // cajero cerraba a ciegas. Va en un launch aparte (no dentro de loadReport, que además
        // cambia la pestaña a Reporte — algo que no queremos disparar solo por abrir este diálogo).
        viewModelScope.launch {
            when (val result = cashRepository.getSessionReport(session.id)) {
                is AppResult.Success -> _uiState.update { it.copy(closeSummary = result.data, closeSummaryLoading = false) }
                else -> _uiState.update { it.copy(closeSummaryLoading = false) }
            }
        }
    }

    fun dismissCloseDialog() {
        _uiState.update {
            it.copy(
                showCloseDialog = false,
                showCloseForceConfirm = false,
                closeSummary = null,
                closeSummaryLoading = false,
                error = null,
            )
        }
    }

    fun updateCloseForm(transform: (CloseCashForm) -> CloseCashForm) {
        _uiState.update { it.copy(closeForm = transform(it.closeForm)) }
    }

    fun setCloseArqueoQty(denomination: String, qty: Int) {
        _uiState.update { state ->
            val arqueo = state.closeForm.arqueo.toMutableMap().apply {
                this[denomination] = qty.coerceAtLeast(0)
            }
            state.copy(
                closeForm = state.closeForm.copy(
                    arqueo = arqueo,
                    closingBalance = sumArqueo(arqueo).toString(),
                ),
            )
        }
    }

    fun requestCloseSession() {
        val op = _uiState.value.operationalStatus
        if (op?.hasActiveOperations == true) {
            _uiState.update { it.copy(showCloseForceConfirm = true) }
            return
        }
        confirmCloseSession()
    }

    fun dismissCloseForceConfirm() {
        _uiState.update { it.copy(showCloseForceConfirm = false) }
    }

    fun confirmCloseSessionForced() {
        _uiState.update { it.copy(showCloseForceConfirm = false) }
        confirmCloseSession()
    }

    fun confirmCloseSession() {
        val session = _uiState.value.session ?: return
        val form = _uiState.value.closeForm
        val closing = if (form.useArqueo) {
            sumArqueo(form.arqueo)
        } else {
            form.closingBalance.replace(",", ".").toDoubleOrNull()
        }
        if (closing == null) {
            _uiState.update { it.copy(error = CashCopy.CLOSE_EMPTY_ERROR + " " + CashCopy.CLOSE_EMPTY_ERROR_HINT) }
            return
        }
        // `sumArqueo` de un arqueo vacío da 0.0 (no null), así que el guard de arriba nunca
        // atrapaba "toqué Cerrar sin contar nada" en el modo por defecto (con arqueo) — el cierre
        // se enviaba igual con S/0 contado. Si el sistema espera un saldo real, se bloquea antes
        // de golpear la red; si de verdad se espera S/0 (sesión sin movimientos), se deja pasar.
        if (form.useArqueo && form.arqueo.values.all { it <= 0 } && session.expectedBalance > 0.009) {
            _uiState.update { it.copy(error = CashCopy.CLOSE_EMPTY_ERROR + " " + CashCopy.CLOSE_EMPTY_ERROR_HINT) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            val arqueo = if (form.useArqueo && form.arqueo.values.any { it > 0 }) form.arqueo else null
            when (val result = cashRepository.closeSession(session.id, closing, form.notes, arqueo, methodBalanceInputs(form.methodCounts))) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            actionLoading = false,
                            session = null,
                            movements = emptyList(),
                            otherMovements = emptyList(),
                            showCloseDialog = false,
                            showOpenDialog = true,
                            openForm = OpenCashForm(),
                            snackMessage = if (result.data.counted == false) CashCopy.CLOSE_NOT_COUNTED else CashCopy.CLOSE_SUCCESS,
                            reportSessionId = result.data.id,
                        )
                    }
                    loadHistory(silent = true)
                    loadOpeningSuggestions()
                }
                is AppResult.Error -> {
                    // "La sesión ya está cerrada" (backend, CashBankService.CloseSession) significa
                    // que el cierre SÍ se aplicó del lado del servidor — típicamente un intento previo
                    // cuya respuesta se perdió por timeout/red, o se cerró desde otro dispositivo. Sin
                    // esto, la pantalla se queda mostrando "Cerrar caja" sobre una caja que el
                    // servidor ya dio por cerrada, y el cajero no tiene forma de salir de ahí.
                    val alreadyClosed = result.message?.contains("ya está cerrada", ignoreCase = true) == true ||
                        result.message?.contains("ya esta cerrada", ignoreCase = true) == true
                    if (alreadyClosed) {
                        _uiState.update {
                            it.copy(
                                actionLoading = false,
                                showCloseDialog = false,
                                error = null,
                                snackMessage = CashCopy.CLOSE_ALREADY_CLOSED,
                            )
                        }
                        refresh()
                    } else {
                        _uiState.update { it.copy(actionLoading = false, error = result.message) }
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun loadReport(sessionId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(reportLoading = true, reportSessionId = sessionId, error = null) }
            when (val result = cashRepository.getSessionReport(sessionId)) {
                is AppResult.Success -> {
                    val productos = when (val productsResult = cashRepository.getSessionProductsReport(sessionId)) {
                        is AppResult.Success -> productsResult.data
                        else -> CashSessionProductsReport()
                    }
                    _uiState.update {
                        it.copy(
                            reportLoading = false,
                            report = result.data,
                            reportProducts = productos.products,
                            reportComboComponents = productos.comboComponents,
                            tab = CajaTab.REPORT,
                        )
                    }
                    // Igual que en el Arqueo: "Imprimir" solo aparece si hay una impresora de
                    // documentos directa configurada (el servidor de impresión no acepta texto libre).
                    val canPrint = documentPrintService.hasConfiguredPrinter()
                    _uiState.update { it.copy(canPrintSessionReport = canPrint) }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(reportLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun updateMovementsFilter(transform: (MovementsReportFilter) -> MovementsReportFilter) {
        _uiState.update { it.copy(movementsFilter = transform(it.movementsFilter)) }
    }

    fun searchMovementsReport() {
        loadMovementsReport(page = 1)
    }

    private fun loadMovementsReportData() {
        viewModelScope.launch {
            if (_uiState.value.filterUsers.isEmpty()) {
                when (val users = cashRepository.listCashFilterUsers()) {
                    is AppResult.Success -> _uiState.update { it.copy(filterUsers = users.data) }
                    else -> Unit
                }
            }
            if (_uiState.value.paymentMethods.isEmpty()) {
                when (val methods = cashRepository.listPaymentMethods()) {
                    is AppResult.Success -> _uiState.update { it.copy(paymentMethods = methods.data) }
                    else -> Unit
                }
            }
            loadMovementsReport(page = 1)
        }
    }

    private fun loadMovementsReport(page: Int) {
        viewModelScope.launch {
            val state = _uiState.value
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            _uiState.update { it.copy(movementsReportLoading = true, error = null) }
            val filter = state.movementsFilter
            val query = CashMovementsReportQuery(
                branchId = branchId,
                userId = filter.userId,
                dateFrom = filter.dateFrom,
                dateTo = filter.dateTo,
                sessionId = filter.sessionId,
                type = filter.type.takeIf { it.isNotBlank() },
                paymentMethod = filter.paymentMethod.takeIf { it.isNotBlank() },
                page = page,
                perPage = 25,
            )
            val cashResult = cashRepository.listMovementsReport(query)
            val bankResult = cashRepository.bankMovementsSummary(query)
            val paymentsResult = cashRepository.getPaymentsReport(
                from = filter.dateFrom,
                to = filter.dateTo,
                method = filter.paymentMethod.takeIf { it.isNotBlank() },
                userId = filter.userId,
                sessionId = filter.sessionId,
            )
            _uiState.update { current ->
                current.copy(
                    movementsReportLoading = false,
                    movementsReportRows = (cashResult as? AppResult.Success)?.data?.rows.orEmpty(),
                    movementsReportSummary = (cashResult as? AppResult.Success)?.data?.summary
                        ?: CashMovementsReportSummary(),
                    bankMovementsSummary = (bankResult as? AppResult.Success)?.data
                        ?: BankMovementsSummary(),
                    paymentsReport = (paymentsResult as? AppResult.Success)?.data,
                    error = (cashResult as? AppResult.Error)?.message
                        ?: (paymentsResult as? AppResult.Error)?.message,
                )
            }
        }
    }

    fun exportMovementsReport(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(movementsExportBusy = true) }
            val state = _uiState.value
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            val filter = state.movementsFilter
            val query = CashMovementsReportQuery(
                branchId = branchId,
                userId = filter.userId,
                dateFrom = filter.dateFrom,
                dateTo = filter.dateTo,
                sessionId = filter.sessionId,
                type = filter.type.takeIf { it.isNotBlank() },
                paymentMethod = filter.paymentMethod.takeIf { it.isNotBlank() },
                page = 1,
                perPage = 0,
            )
            val paymentsResult = cashRepository.getPaymentsReport(
                from = filter.dateFrom,
                to = filter.dateTo,
                method = filter.paymentMethod.takeIf { it.isNotBlank() },
                userId = filter.userId,
                sessionId = filter.sessionId,
            )
            when (val cashResult = cashRepository.listMovementsReportAll(query)) {
                is AppResult.Success -> {
                    val electronic = filterNonCashPayments(
                        (paymentsResult as? AppResult.Success)?.data,
                    )
                    val shareResult = withContext(Dispatchers.Main) {
                        exportCashMovementsCsv(
                            context = context,
                            fileShareService = fileShareService,
                            cashRows = cashResult.data.rows,
                            electronicRows = electronic,
                            from = filter.dateFrom,
                            to = filter.dateTo,
                        )
                    }
                    _uiState.update {
                        it.copy(
                            movementsExportBusy = false,
                            snackMessage = when (shareResult) {
                                ExportShareResult.Success -> "Movimientos exportados"
                                is ExportShareResult.Failure -> shareResult.userMessage
                            },
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(movementsExportBusy = false, snackMessage = cashResult.message ?: "No se pudo exportar")
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun exportSessionReportPdf(context: Context) {
        val report = _uiState.value.report ?: return
        if (_uiState.value.sessionReportExportBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(sessionReportExportBusy = true) }
            val lines = formatSessionReportLines(
                report,
                _uiState.value.reportProducts,
                _uiState.value.reportComboComponents,
            )
            val shareResult = withContext(Dispatchers.Main) {
                shareSessionReportPdf(
                    context = context,
                    fileShareService = fileShareService,
                    title = "Reporte de caja N°${report.session.id}",
                    lines = lines,
                )
            }
            _uiState.update {
                it.copy(
                    sessionReportExportBusy = false,
                    snackMessage = when (shareResult) {
                        ExportShareResult.Success -> "Reporte PDF exportado"
                        is ExportShareResult.Failure -> shareResult.userMessage
                    },
                )
            }
        }
    }

    /**
     * Imprime el Reporte de caja en la ticketera de documentos — igual mecanismo que el Arqueo.
     * Solo funciona con impresora directa (BT/USB/red); si el modo de entrega es "servidor de
     * impresión" (relay a una PC), [DocumentPrintService.printReportTicket] devuelve null porque
     * ese servidor solo expone endpoints estructurados de documento/comanda, no texto libre — en
     * ese caso el mensaje se lo dice al usuario en vez de fallar en silencio.
     */
    fun printSessionReport() {
        val report = _uiState.value.report ?: return
        if (_uiState.value.sessionReportPrintBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(sessionReportPrintBusy = true) }
            val lines = formatSessionReportLines(
                report,
                _uiState.value.reportProducts,
                _uiState.value.reportComboComponents,
            )
            // title = null: `formatSessionReportLines` ya empieza con "Reporte de caja N°N".
            val ok = documentPrintService.printReportTicket(null, lines, force = true)
            _uiState.update {
                it.copy(
                    sessionReportPrintBusy = false,
                    snackMessage = ok?.message,
                )
            }
        }
    }

    private fun filterNonCashPayments(report: CashPaymentsReport?): List<com.bendey.restaurant.core.domain.cash.CashPaymentDetailRow> {
        if (report == null) return emptyList()
        val cashCodes = setOf("efectivo", "cash", "contado")
        return report.detail.filter { row -> row.method.trim().lowercase() !in cashCodes }
    }

    fun requireManageCashSettings(): Boolean {
        if (_uiState.value.canManageCashSettings) return true
        _uiState.update { it.copy(error = "No tiene permiso para modificar la configuración de caja") }
        return false
    }

    fun consumeSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    fun showCreatePaymentMethod() {
        if (!requireManageCashSettings()) return
        _uiState.update { it.copy(showPaymentMethodDialog = true, paymentMethodForm = PaymentMethodForm(), error = null) }
    }

    fun showEditPaymentMethod(pm: CashPaymentMethod) {
        if (!requireManageCashSettings()) return
        _uiState.update {
            it.copy(
                showPaymentMethodDialog = true,
                paymentMethodForm = PaymentMethodForm(
                    id = pm.id,
                    name = pm.name,
                    code = pm.code,
                    destinationType = pm.destinationType,
                    bankAccountId = pm.bankAccountId,
                    active = pm.active,
                ),
                error = null,
            )
        }
    }

    fun dismissPaymentMethodDialog() {
        _uiState.update { it.copy(showPaymentMethodDialog = false, error = null) }
    }

    fun updatePaymentMethodForm(transform: (PaymentMethodForm) -> PaymentMethodForm) {
        _uiState.update { it.copy(paymentMethodForm = transform(it.paymentMethodForm)) }
    }

    fun confirmPaymentMethod() {
        val form = _uiState.value.paymentMethodForm
        if (form.name.isBlank() || form.code.isBlank()) {
            _uiState.update { it.copy(error = "Nombre y código son obligatorios") }
            return
        }
        if (form.destinationType == "bank_account" && form.bankAccountId == null) {
            _uiState.update { it.copy(error = "Selecciona una cuenta bancaria") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            val result = if (form.id != null) {
                cashRepository.updatePaymentMethod(
                    form.id,
                    form.name.trim(),
                    form.code.trim(),
                    form.destinationType,
                    form.bankAccountId,
                    form.active,
                )
            } else {
                cashRepository.createPaymentMethod(
                    form.name.trim(),
                    form.code.trim(),
                    form.destinationType,
                    form.bankAccountId,
                )
            }
            when (result) {
                is AppResult.Success -> {
                    loadConfig()
                    _uiState.update {
                        it.copy(actionLoading = false, showPaymentMethodDialog = false, snackMessage = "Método guardado")
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun deletePaymentMethod(id: Int) {
        if (!requireManageCashSettings()) return
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = cashRepository.deletePaymentMethod(id)) {
                is AppResult.Success -> {
                    loadConfig()
                    _uiState.update { it.copy(actionLoading = false, snackMessage = "Método eliminado") }
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun showCreateBankAccount() {
        if (!requireManageCashSettings()) return
        _uiState.update { it.copy(showBankAccountDialog = true, bankAccountForm = BankAccountForm(), error = null) }
    }

    fun showEditBankAccount(acc: CashBankAccount) {
        if (!requireManageCashSettings()) return
        _uiState.update {
            it.copy(
                showBankAccountDialog = true,
                bankAccountForm = BankAccountForm(
                    id = acc.id,
                    name = acc.name,
                    bankName = acc.bankName,
                    accountNumber = acc.accountNumber,
                    currency = acc.currency,
                    type = acc.type,
                    paymentMethod = acc.paymentMethod,
                    active = acc.active,
                ),
                error = null,
            )
        }
    }

    fun dismissBankAccountDialog() {
        _uiState.update { it.copy(showBankAccountDialog = false, error = null) }
    }

    fun updateBankAccountForm(transform: (BankAccountForm) -> BankAccountForm) {
        _uiState.update { it.copy(bankAccountForm = transform(it.bankAccountForm)) }
    }

    fun confirmBankAccount() {
        val form = _uiState.value.bankAccountForm
        if (form.name.isBlank()) {
            _uiState.update { it.copy(error = "Ingresa un nombre para la cuenta") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            val result = if (form.id != null) {
                cashRepository.updateBankAccount(
                    form.id,
                    form.name.trim(),
                    form.bankName.trim(),
                    form.accountNumber.trim(),
                    form.type,
                    form.paymentMethod,
                    form.active,
                )
            } else {
                val balance = form.initialBalance.replace(",", ".").toDoubleOrNull() ?: 0.0
                cashRepository.createBankAccount(
                    form.name.trim(),
                    form.bankName.trim(),
                    form.accountNumber.trim(),
                    form.currency,
                    form.type,
                    form.paymentMethod,
                    balance,
                )
            }
            when (result) {
                is AppResult.Success -> {
                    loadConfig()
                    _uiState.update {
                        it.copy(actionLoading = false, showBankAccountDialog = false, snackMessage = "Cuenta guardada")
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun showBankMovements(acc: CashBankAccount) {
        if (!requireManageCashSettings()) return
        _uiState.update {
            it.copy(
                showBankMovementsDialog = true,
                bankMovementsAccountId = acc.id,
                bankMovementsAccountName = acc.name,
                bankMovementForm = BankMovementForm(),
                error = null,
            )
        }
        loadBankMovements(acc.id)
    }

    fun dismissBankMovementsDialog() {
        _uiState.update { it.copy(showBankMovementsDialog = false, error = null) }
    }

    fun updateBankMovementForm(transform: (BankMovementForm) -> BankMovementForm) {
        _uiState.update { it.copy(bankMovementForm = transform(it.bankMovementForm)) }
    }

    private fun loadBankMovements(accountId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(bankMovementsLoading = true) }
            when (val result = cashRepository.listBankMovements(accountId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(bankMovementsLoading = false, bankMovements = result.data)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(bankMovementsLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun confirmBankMovement() {
        val accountId = _uiState.value.bankMovementsAccountId ?: return
        val form = _uiState.value.bankMovementForm
        val amount = form.amount.replace(",", ".").toDoubleOrNull()
        if (form.description.isBlank() || amount == null || amount <= 0) {
            _uiState.update { it.copy(error = "Completa descripción y monto") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (
                val result = cashRepository.addBankMovement(
                    accountId,
                    form.type,
                    form.description.trim(),
                    form.reference,
                    amount,
                    form.date,
                )
            ) {
                is AppResult.Success -> {
                    loadConfig()
                    loadBankMovements(accountId)
                    _uiState.update {
                        it.copy(actionLoading = false, bankMovementForm = BankMovementForm(date = form.date), snackMessage = "Movimiento registrado")
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun loadHistory(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(loading = true) }
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            when (val result = cashRepository.listSessions(branchId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        loading = if (silent) it.loading else false,
                        historySessions = result.data.sortedByDescending { s -> s.openedAt.orEmpty() },
                    )
                }
                is AppResult.Error -> if (!silent) {
                    _uiState.update { it.copy(loading = false, error = result.message) }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    private suspend fun loadMovements(sessionId: Int) {
        // Las dos listas se publican juntas: si el efectivo llegaba primero y los otros métodos después,
        // la lista se armaba en dos tiempos. Si los otros fallan, queda solo el efectivo, como antes.
        val result = cashRepository.listMovements(sessionId)
        val otros = (cashRepository.listOtherMethodMovements(sessionId) as? AppResult.Success)?.data.orEmpty()
        when (result) {
            is AppResult.Success -> _uiState.update { it.copy(movements = result.data, otherMovements = otros) }
            is AppResult.Error -> _uiState.update { it.copy(error = result.message, otherMovements = otros) }
            AppResult.Loading -> Unit
        }
    }
}

private fun todayDate(): String = java.time.LocalDate.now().toString()

private fun currentMonthStart(): String =
    java.time.LocalDate.now().withDayOfMonth(1).toString()
