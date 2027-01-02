package com.bendey.restaurant.feature.ventas

import com.bendey.restaurant.core.domain.locale.CountryText
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.Money

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.data.export.BendeyDownloadSaver
import com.bendey.restaurant.core.data.export.BendeyFileShareService
import com.bendey.restaurant.core.data.export.ExportShareResult
import com.bendey.restaurant.core.data.printer.DocumentPrintService
import com.bendey.restaurant.core.data.receipt.ReceiptPdfFormat
import com.bendey.restaurant.core.data.receipt.ReceiptPdfService
import com.bendey.restaurant.core.domain.billing.BillingDocumentKind
import com.bendey.restaurant.core.domain.billing.BillingRepository
import com.bendey.restaurant.core.domain.billing.CheckoutMeta
import com.bendey.restaurant.core.domain.billing.DocumentSeries
import com.bendey.restaurant.core.domain.billing.checkoutContactIsValid
import com.bendey.restaurant.core.domain.billing.exceedsSunatMaxMontoSinRuc
import com.bendey.restaurant.core.domain.billing.filterRestaurantCheckoutSeries
import com.bendey.restaurant.core.domain.billing.countryBuyerError
import com.bendey.restaurant.core.domain.billing.invoiceRequiresTaxId
import com.bendey.restaurant.core.domain.billing.sunatMaxMontoSinRucMessage
import com.bendey.restaurant.core.data.repository.pickVariosContactId
import com.bendey.restaurant.core.domain.billing.SalePrintData
import com.bendey.restaurant.core.domain.catalog.SettingsRepository
import com.bendey.restaurant.core.domain.contacts.ContactDocType
import com.bendey.restaurant.core.domain.contacts.ContactFormInput
import com.bendey.restaurant.core.domain.contacts.ContactsRepository
import com.bendey.restaurant.core.domain.contacts.EcRucConfirm
import com.bendey.restaurant.core.domain.contacts.sanitizeDocNumber
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.sales.SaleDetail
import com.bendey.restaurant.core.domain.sales.SalesRepository
import com.bendey.restaurant.core.domain.sales.VentasTab
import com.bendey.restaurant.core.domain.sales.incluyeElectronicos
import com.bendey.restaurant.core.domain.sales.canCancelNotaVenta
import com.bendey.restaurant.core.domain.sales.canRegisterRefund
import com.bendey.restaurant.core.domain.sales.canIssueElectronicFromNota
import com.bendey.restaurant.core.domain.sales.canVoidWithCreditNote
import com.bendey.restaurant.core.domain.permission.RestaurantFeature
import com.bendey.restaurant.core.domain.permission.RestaurantPermissions
import com.bendey.restaurant.core.domain.session.UserSessionStore
import com.bendey.restaurant.core.realtime.billing.BillingEventsClient
import com.bendey.restaurant.core.realtime.billing.BillingStatusEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

enum class VoidAction {
    CREDIT_NOTE,
    CANCEL_NOTA,

    /**
     * Devolver el dinero al cliente. Comparte el dialogo de motivo con las anulaciones porque pide lo
     * mismo —un motivo y una confirmacion—, pero NO es una anulacion: es la unica de las tres que
     * saca plata de la caja, y el dialogo lo dice con sus propias etiquetas.
     */
    REFUND,

    /** Reabrir el pedido de una venta ya anulada para cobrarlo de nuevo. Pide motivo (mín. 3) y PIN, pero no anula nada. */
    REOPEN,
}

enum class VentasDatePreset(val label: String) {
    TODAY("Hoy"),
    WEEK("7 días"),
    MONTH("Mes"),
    CUSTOM("Personalizado"),
}

data class VentasUiState(
    val loading: Boolean = false,
    val tab: VentasTab = VentasTab.TODAS,
    val sales: List<com.bendey.restaurant.core.domain.sales.SaleSummary> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val searchQuery: String = "",
    val fromDate: String = currentMonthStart(),
    val toDate: String = todayPeru(),
    val datePreset: VentasDatePreset = VentasDatePreset.MONTH,
    val paymentMethodFilter: String = "",
    val billingStatusFilter: String = "",
    // Como se atendio la venta: mesa, para llevar, delivery o directa. Vacio = todas.
    val orderTypeFilter: String = "",
    val checkoutMeta: CheckoutMeta? = null,
    val sunatEnabled: Boolean = false,
    val selectedSaleId: Int? = null,
    val detailLoading: Boolean = false,
    val detail: SaleDetail? = null,
    val detailPrinting: Boolean = false,
    val billingBusy: String? = null,
    val voidDialogOpen: Boolean = false,
    val voidAction: VoidAction? = null,
    val voidReason: String = "",
    /** PIN de autorización. Solo lo piden las anulaciones; la devolución de dinero no lo usa. */
    val voidPin: String = "",
    val voidSubmitting: Boolean = false,
    val emitDialogOpen: Boolean = false,
    val emitDocKind: String = "03",
    val emitSeriesId: Int? = null,
    val emitIssueDate: String = todayPeru(),
    val emitSubmitting: Boolean = false,
    val emitContactId: Int? = null,
    val emitCheckoutMeta: CheckoutMeta? = null,
    val emitMetaLoading: Boolean = false,
    // "Venta por consumo" al convertir: checkbox solo si la sucursal lo tiene habilitado. Se
    // prellena con el modo ACTUAL de la nota (sugerencia editable) — ver §6/§7 del diseño.
    val emitSaleDetailEnabled: Boolean = false,
    val emitConsumptionMode: Boolean = false,
    // Alta rápida de cliente desde el diálogo de conversión (sin salir de la vista).
    val emitClientFormOpen: Boolean = false,
    val emitClientForm: ContactFormInput = ContactFormInput(),
    val emitClientConsulting: Boolean = false,
    val emitClientSaving: Boolean = false,
    val emitClientError: String? = null,
    val receiptModalOpen: Boolean = false,
    val receiptPrintData: SalePrintData? = null,
    val receiptSaleNumber: String = "",
    val receiptTotal: Double = 0.0,
    val receiptHasPrinter: Boolean = false,
    val receiptBusy: String? = null,
    val error: String? = null,
    val snackMessage: String? = null,
    val exportBusy: String? = null,
    val allowsReportExport: Boolean = false,
    /** `o.ch`: habilita «Reabrir para cobrar de nuevo». */
    val canCharge: Boolean = false,
    /** Pedido recién reabierto: la pantalla navega a su mesa y lo consume. */
    val reopenedSessionId: Int? = null,
    val xmlViewOpen: Boolean = false,
    val xmlViewTitle: String = "",
    val xmlViewContent: String = "",
    val listSummary: com.bendey.restaurant.core.domain.sales.SaleListSummary = com.bendey.restaurant.core.domain.sales.SaleListSummary(),
    /** Anulaciones a medias (R10.9, solo lectura). null = aún no se consultó. */
    val stuckVoid: List<com.bendey.restaurant.core.domain.billing.StuckVoidCreditNote>? = null,
    val stuckVoidError: String? = null,
    val stuckVoidExpanded: Boolean = false,
) {
    val stuckVoidBanner: com.bendey.restaurant.core.domain.billing.StuckVoidBannerState
        get() = com.bendey.restaurant.core.domain.billing.stuckVoidBannerState(sunatEnabled, stuckVoid, stuckVoidError)

    // «Todas» y «Solo notas de venta» se piden siempre: traen notas de venta, que no dependen de
    // SUNAT. Los filtros que solo traen comprobantes electronicos necesitan la facturacion activa.
    val canFetchList: Boolean
        get() = tab == VentasTab.NOTAS || tab == VentasTab.TODAS || sunatEnabled
    val hasMore: Boolean get() = sales.size < total

    val electronicSeries: List<DocumentSeries>
        get() {
            val meta = emitCheckoutMeta ?: checkoutMeta
            return filterRestaurantCheckoutSeries(
                meta?.series.orEmpty(),
                sunatEnabled = meta?.sunatEnabled ?: sunatEnabled,
            ).filter {
                val code = it.sunatCode?.trim().orEmpty()
                code == "01" || code == "03"
            }
        }

    val filteredEmitSeries: List<DocumentSeries>
        get() = electronicSeries.filter { it.sunatCode?.trim() == emitDocKind }
}

@HiltViewModel
class VentasViewModel @Inject constructor(
    private val salesRepository: SalesRepository,
    private val billingRepository: BillingRepository,
    private val documentPrintService: DocumentPrintService,
    private val receiptPdfService: ReceiptPdfService,
    private val fileShareService: BendeyFileShareService,
    private val downloadSaver: BendeyDownloadSaver,
    private val billingEventsClient: BillingEventsClient,
    private val sessionStore: UserSessionStore,
    private val contactsRepository: ContactsRepository,
    private val settingsRepository: SettingsRepository,
    private val opsRepository: com.bendey.restaurant.core.domain.ops.OpsRepository,
) : ViewModel() {

    private val ecRucConfirm = EcRucConfirm()
    private val _uiState = MutableStateFlow(VentasUiState())
    val uiState: StateFlow<VentasUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            billingEventsClient.events.collect(::applyBillingEvent)
        }
        viewModelScope.launch {
            sessionStore.userSessionFlow
                .map { it?.allowsReportExport == true }
                .distinctUntilChanged()
                .collect { allowed -> _uiState.update { it.copy(allowsReportExport = allowed) } }
        }
        viewModelScope.launch {
            sessionStore.userSessionFlow
                .map { RestaurantPermissions.hasPermission(it?.restaurantPermissions.orEmpty(), RestaurantPermissions.PERM_ORDERS_CHARGE) }
                .distinctUntilChanged()
                .collect { can -> _uiState.update { it.copy(canCharge = can) } }
        }
        viewModelScope.launch {
            sessionStore.userSessionFlow
                .map { session ->
                    val perms = session?.restaurantPermissions.orEmpty()
                    val et = session?.user?.employeeType
                    RestaurantPermissions.canAccessFeature(perms, RestaurantFeature.VENTAS, et)
                }
                .distinctUntilChanged()
                .collect { canAccess ->
                    if (canAccess) {
                        warmCheckoutMeta()
                        syncBillingStream(_uiState.value.tab)
                        refresh()
                    } else {
                        _uiState.update { it.copy(loading = false, sales = emptyList(), error = null) }
                    }
                }
        }
    }

    override fun onCleared() {
        billingEventsClient.disconnect()
        super.onCleared()
    }

    fun selectTab(tab: VentasTab) {
        if (_uiState.value.tab == tab) return
        _uiState.update {
            it.copy(
                tab = tab,
                page = 1,
                sales = emptyList(),
                billingStatusFilter = "",
                paymentMethodFilter = "",
            )
        }
        syncBillingStream(tab)
        refresh()
    }

    /** Filtra por como se atendio la venta. Es transversal: sobrevive al cambio de documento. */
    fun selectOrderType(codigo: String) {
        if (_uiState.value.orderTypeFilter == codigo) return
        _uiState.update { it.copy(orderTypeFilter = codigo, page = 1, sales = emptyList()) }
        refresh()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query, page = 1) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350)
            refresh()
        }
    }

    fun setDatePreset(preset: VentasDatePreset) {
        val today = LocalDate.now()
        val formatter = dateFormatter
        val (from, to) = when (preset) {
            VentasDatePreset.TODAY -> today to today
            VentasDatePreset.WEEK -> today.minusDays(6) to today
            VentasDatePreset.MONTH -> today.withDayOfMonth(1) to today
            VentasDatePreset.CUSTOM -> {
                val state = _uiState.value
                LocalDate.parse(state.fromDate) to LocalDate.parse(state.toDate)
            }
        }
        _uiState.update {
            it.copy(
                datePreset = preset,
                fromDate = from.format(formatter),
                toDate = to.format(formatter),
                page = 1,
            )
        }
        if (preset != VentasDatePreset.CUSTOM) refresh()
    }

    fun setFromDate(value: String) {
        _uiState.update { it.copy(fromDate = value, datePreset = VentasDatePreset.CUSTOM, page = 1) }
        refresh()
    }

    fun setToDate(value: String) {
        _uiState.update { it.copy(toDate = value, datePreset = VentasDatePreset.CUSTOM, page = 1) }
        refresh()
    }

    fun setPaymentMethodFilter(code: String) {
        _uiState.update { it.copy(paymentMethodFilter = code, page = 1) }
        refresh()
    }

    fun setBillingStatusFilter(status: String) {
        _uiState.update { it.copy(billingStatusFilter = status, page = 1) }
        refresh()
    }

    private fun syncBillingStream(tab: VentasTab) {
        if (tab.incluyeElectronicos()) {
            billingEventsClient.connect()
        } else {
            billingEventsClient.disconnect()
        }
    }

    /** Consulta las anulaciones que quedaron a medias; solo con facturación electrónica activa. */
    fun refreshStuckVoid() {
        if (!_uiState.value.sunatEnabled) return
        viewModelScope.launch {
            when (val result = billingRepository.listStuckVoidCreditNotes()) {
                is AppResult.Success -> _uiState.update { it.copy(stuckVoid = result.data, stuckVoidError = null) }
                is AppResult.Error -> _uiState.update { it.copy(stuckVoidError = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun toggleStuckVoidExpanded() {
        _uiState.update { it.copy(stuckVoidExpanded = !it.stuckVoidExpanded) }
    }

    private fun warmCheckoutMeta() {
        viewModelScope.launch {
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id ?: return@launch
            when (val result = billingRepository.loadCheckoutMeta(branchId)) {
                is AppResult.Success -> {
                    val hasPrinter = documentPrintService.hasConfiguredPrinter()
                    _uiState.update {
                        it.copy(
                            checkoutMeta = result.data,
                            sunatEnabled = result.data.sunatEnabled,
                            receiptHasPrinter = hasPrinter,
                        )
                    }
                    refreshStuckVoid()
                }
                else -> Unit
            }
        }
    }

    private fun applyBillingEvent(event: BillingStatusEvent) {
        _uiState.update { state ->
            state.copy(
                sales = state.sales.map { sale ->
                    if (sale.id == event.saleId) sale.copy(billingStatus = event.status) else sale
                },
                detail = state.detail?.takeIf { it.id == event.saleId }?.copy(
                    billingStatus = event.status,
                ) ?: state.detail,
            )
        }
    }

    fun refresh() {
        refreshStuckVoid()
        viewModelScope.launch {
            val state = _uiState.value
            if (!state.canFetchList) {
                _uiState.update {
                    it.copy(loading = false, sales = emptyList(), total = 0, listSummary = com.bendey.restaurant.core.domain.sales.SaleListSummary())
                }
                return@launch
            }
            _uiState.update { it.copy(loading = true, error = null) }
            when (
                val result = salesRepository.listSales(
                    from = state.fromDate,
                    to = state.toDate,
                    tab = state.tab,
                    page = 1,
                    perPage = 30,
                    query = state.searchQuery,
                    paymentMethod = state.paymentMethodFilter,
                    billingStatus = state.billingStatusFilter,
                    orderType = state.orderTypeFilter,
                )
            ) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        loading = false,
                        sales = result.data.sales,
                        total = result.data.total,
                        listSummary = result.data.summary,
                        page = 1,
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(loading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.loading || !state.hasMore || !state.canFetchList) return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val nextPage = state.page + 1
            when (
                val result = salesRepository.listSales(
                    from = state.fromDate,
                    to = state.toDate,
                    tab = state.tab,
                    page = nextPage,
                    perPage = 30,
                    query = state.searchQuery,
                    paymentMethod = state.paymentMethodFilter,
                    billingStatus = state.billingStatusFilter,
                    orderType = state.orderTypeFilter,
                )
            ) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        loading = false,
                        sales = it.sales + result.data.sales,
                        total = result.data.total,
                        page = nextPage,
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(loading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openSaleDetail(saleId: Int) {
        _uiState.update { it.copy(selectedSaleId = saleId, detail = null, detailLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = salesRepository.getSaleDetail(saleId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(detailLoading = false, detail = result.data)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(detailLoading = false, error = result.message, selectedSaleId = null)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun dismissSaleDetail() {
        _uiState.update { it.copy(selectedSaleId = null, detail = null, detailLoading = false) }
    }

    // Sin PIN configurado no se abre el diálogo, misma convención que anular un pedido: escribir el
    // motivo y el PIN para recibir recién ahí un «configúrelo en Configuración» no le sirve a nadie.
    private fun conPinConfigurado(abrir: () -> Unit) {
        viewModelScope.launch {
            when (val settings = settingsRepository.getRestaurantSettings()) {
                is AppResult.Success -> {
                    if (!settings.data.hasDeletionPin) {
                        _uiState.update { it.copy(error = "Configure el PIN de autorización en Configuración") }
                        return@launch
                    }
                    abrir()
                }
                is AppResult.Error -> _uiState.update { it.copy(error = settings.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openVoidCreditNote() = conPinConfigurado {
        _uiState.update {
            it.copy(voidDialogOpen = true, voidAction = VoidAction.CREDIT_NOTE, voidReason = "", voidPin = "", error = null)
        }
    }

    fun openRefund() {
        _uiState.update {
            it.copy(voidDialogOpen = true, voidAction = VoidAction.REFUND, voidReason = "", voidPin = "", error = null)
        }
    }

    fun openCancelNota() = conPinConfigurado {
        _uiState.update {
            it.copy(voidDialogOpen = true, voidAction = VoidAction.CANCEL_NOTA, voidReason = "", voidPin = "", error = null)
        }
    }

    fun openReopen() = conPinConfigurado {
        _uiState.update {
            it.copy(voidDialogOpen = true, voidAction = VoidAction.REOPEN, voidReason = "", voidPin = "", error = null)
        }
    }

    fun consumeReopenedSession() {
        _uiState.update { it.copy(reopenedSessionId = null) }
    }

    private fun submitReopen(saleId: Int, reason: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(voidSubmitting = true, error = null) }
            when (val result = opsRepository.reopenSession(saleId, pin, reason)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            voidSubmitting = false,
                            voidDialogOpen = false,
                            voidAction = null,
                            voidReason = "",
                            voidPin = "",
                            selectedSaleId = null,
                            detail = null,
                            snackMessage = com.bendey.restaurant.core.domain.ops.ReopenRules.SUCCESS_MESSAGE,
                            reopenedSessionId = result.data.sessionId.takeIf { result.data.reopened && it > 0 },
                        )
                    }
                    refresh()
                }
                is AppResult.Error -> _uiState.update { it.copy(voidSubmitting = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun dismissVoidDialog() {
        if (_uiState.value.voidSubmitting) return
        _uiState.update { it.copy(voidDialogOpen = false, voidAction = null, voidReason = "", voidPin = "") }
    }

    fun setVoidReason(reason: String) {
        _uiState.update { it.copy(voidReason = reason) }
    }

    fun setVoidPin(pin: String) {
        _uiState.update { it.copy(voidPin = pin.filter { ch -> ch.isDigit() }.take(6)) }
    }

    fun confirmVoid() {
        val state = _uiState.value
        val detail = state.detail ?: return
        val reason = state.voidReason.trim()
        if (state.voidAction == VoidAction.REOPEN) {
            val problem = com.bendey.restaurant.core.domain.ops.ReopenRules.validate(reason, state.voidPin)
            if (problem != null) {
                _uiState.update { it.copy(error = problem) }
            } else {
                submitReopen(detail.id, reason, state.voidPin.trim())
            }
            return
        }
        if (reason.isBlank()) {
            _uiState.update { it.copy(error = "Indica el motivo de la anulación") }
            return
        }
        // El PIN cubre las anulaciones, no la devolución: son operaciones distintas y el backend
        // solo lo exige en las primeras. Pedirlo acá igual solo trabaría una que el servidor acepta.
        val pin = state.voidPin.trim()
        if (pin.isBlank() && state.voidAction != VoidAction.REFUND) {
            _uiState.update { it.copy(error = "Ingresa el PIN de autorización") }
            return
        }
        when (state.voidAction) {
            VoidAction.CREDIT_NOTE -> {
                if (!detail.canVoidWithCreditNote()) {
                    _uiState.update { it.copy(error = "Esta venta no puede anularse con ${LabelKey.DOC_CREDIT_NOTE.text.lowercase()}") }
                    return
                }
                submitVoidCreditNote(detail.id, reason, pin)
            }
            VoidAction.CANCEL_NOTA -> {
                if (!detail.canCancelNotaVenta()) {
                    _uiState.update { it.copy(error = "Esta nota no puede anularse") }
                    return
                }
                submitCancelNota(detail.id, reason, pin)
            }
            VoidAction.REFUND -> {
                if (!detail.canRegisterRefund()) {
                    _uiState.update { it.copy(error = "Esta venta no admite una devolución de dinero") }
                    return
                }
                submitRefund(detail.id, reason)
            }
            VoidAction.REOPEN, null -> Unit
        }
    }

    private fun submitVoidCreditNote(saleId: Int, reason: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(voidSubmitting = true, error = null) }
            when (val result = billingRepository.voidWithCreditNote(saleId, reason, pin)) {
                is AppResult.Success -> if (result.data.internalReturn) {
                    // Ecuador, consumidor final: no hay nota de crédito que mirar; el dinero y el stock
                    // vuelven y la factura sigue vigente ante la autoridad. Se queda en la pestaña actual.
                    _uiState.update {
                        it.copy(
                            voidSubmitting = false,
                            voidDialogOpen = false,
                            voidAction = null,
                            voidReason = "",
                            voidPin = "",
                            selectedSaleId = null,
                            detail = null,
                            snackMessage = result.data.message?.takeIf { m -> m.isNotBlank() }
                                ?: "Devolución interna registrada: la ${LabelKey.DOC_INVOICE.text.lowercase()} sigue vigente ante el ${LabelKey.TAX_AUTHORITY.text}.",
                        )
                    }
                    refresh()
                } else {
                    _uiState.update {
                        it.copy(
                            voidSubmitting = false,
                            voidDialogOpen = false,
                            voidAction = null,
                            voidReason = "",
                            voidPin = "",
                            selectedSaleId = null,
                            detail = null,
                            tab = VentasTab.CREDITOS,
                            snackMessage = result.data.message ?: "${LabelKey.DOC_CREDIT_NOTE.text} encolada",
                        )
                    }
                    syncBillingStream(VentasTab.CREDITOS)
                    refresh()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(voidSubmitting = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun submitCancelNota(saleId: Int, reason: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(voidSubmitting = true, error = null) }
            when (val result = salesRepository.cancelNotaVenta(saleId, reason, pin)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            voidSubmitting = false,
                            voidDialogOpen = false,
                            voidAction = null,
                            voidReason = "",
                            voidPin = "",
                            selectedSaleId = null,
                            detail = null,
                            snackMessage = result.data.message ?: "${LabelKey.DOC_SALES_NOTE.text} anulada",
                        )
                    }
                    refresh()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(voidSubmitting = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun submitRefund(saleId: Int, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(voidSubmitting = true, error = null) }
            when (val result = salesRepository.refundSale(saleId, reason)) {
                is AppResult.Success -> {
                    // El importe del mensaje sale de la respuesta, no del que se mostro al confirmar:
                    // el backend es el que sabe cuanto salio de verdad.
                    val monto = "%.2f".format(result.data.total)
                    _uiState.update {
                        it.copy(
                            voidSubmitting = false,
                            voidDialogOpen = false,
                            voidAction = null,
                            voidReason = "",
                            voidPin = "",
                            selectedSaleId = null,
                            detail = null,
                            snackMessage = "Devolucion registrada correctamente. Se devolvieron ${Money.prefix()}$monto.",
                        )
                    }
                    refresh()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(voidSubmitting = false, error = mensajeDeDevolucion(result.message))
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openEmitElectronic() {
        val detail = _uiState.value.detail ?: return
        if (!detail.canIssueElectronicFromNota(_uiState.value.sunatEnabled)) {
            _uiState.update { it.copy(snackMessage = "Esta nota no puede convertirse a comprobante") }
            return
        }
        _uiState.update {
            it.copy(
                emitDialogOpen = true,
                emitDocKind = "03",
                emitSeriesId = null,
                emitIssueDate = todayPeru(),
                emitContactId = null,
                emitCheckoutMeta = null,
                emitMetaLoading = true,
                emitSaleDetailEnabled = false,
                emitConsumptionMode = detail.detailMode == "consumption",
                error = null,
            )
        }
        viewModelScope.launch {
            val branchId = detail.branchId
                ?: sessionStore.userSessionFlow.first()?.activeBranch?.id
            if (branchId != null) {
                when (val cfg = settingsRepository.getSaleDetailConfig(branchId)) {
                    is AppResult.Success -> _uiState.update { it.copy(emitSaleDetailEnabled = cfg.data.enabled) }
                    else -> _uiState.update { it.copy(emitSaleDetailEnabled = false) }
                }
            }
            val meta = if (branchId != null) {
                when (val result = billingRepository.loadCheckoutMeta(branchId)) {
                    is AppResult.Success -> result.data
                    else -> _uiState.value.checkoutMeta
                }
            } else {
                _uiState.value.checkoutMeta
            }
            val contacts = meta?.contacts.orEmpty()
            val initialContactId = detail.contact?.id?.takeIf { it > 0 }
                ?: detail.contactId?.takeIf { it > 0 }
                ?: pickVariosContactId(contacts)
            val feSeries = filterRestaurantCheckoutSeries(
                meta?.series.orEmpty(),
                sunatEnabled = meta?.sunatEnabled ?: _uiState.value.sunatEnabled,
            ).filter {
                val code = it.sunatCode?.trim().orEmpty()
                code == "01" || code == "03"
            }
            val defaultSeries = feSeries.firstOrNull { it.sunatCode?.trim() == "03" } ?: feSeries.firstOrNull()
            _uiState.update {
                it.copy(
                    emitCheckoutMeta = meta,
                    emitMetaLoading = false,
                    emitDocKind = defaultSeries?.sunatCode?.trim()?.takeIf { c -> c == "01" || c == "03" } ?: "03",
                    emitSeriesId = defaultSeries?.id,
                    emitContactId = initialContactId,
                )
            }
        }
    }

    fun dismissEmitDialog() {
        if (_uiState.value.emitSubmitting) return
        _uiState.update {
            it.copy(
                emitDialogOpen = false,
                emitCheckoutMeta = null,
                emitMetaLoading = false,
                error = null,
            )
        }
    }

    fun setEmitContactId(contactId: Int?) {
        _uiState.update { it.copy(emitContactId = contactId) }
    }

    // ── Alta rápida de cliente dentro del diálogo de conversión ──────────────────────
    fun openEmitClientForm() {
        _uiState.update {
            it.copy(emitClientFormOpen = true, emitClientForm = ContactFormInput(), emitClientError = null)
        }
    }

    fun dismissEmitClientForm() {
        _uiState.update { it.copy(emitClientFormOpen = false, emitClientError = null) }
    }

    fun updateEmitClientForm(transform: (ContactFormInput) -> ContactFormInput) {
        _uiState.update { it.copy(emitClientForm = transform(it.emitClientForm)) }
    }

    fun consultEmitClientDoc() {
        val form = _uiState.value.emitClientForm
        if (!ContactDocType.supportsConsulta(form.docType.code)) {
            _uiState.update { it.copy(emitClientError = "Consulta disponible solo para ${LabelKey.NATIONAL_ID.text} o ${LabelKey.TAX_ID.text}") }
            return
        }
        val num = sanitizeDocNumber(form.docType, form.docNumber)
        viewModelScope.launch {
            val tenantRuc = sessionStore.tenantFlow.first()?.ruc.orEmpty().filter { it.isDigit() }
            ContactDocType.consultaError(form.docType, num, tenantRuc)?.let { msg ->
                _uiState.update { it.copy(emitClientError = msg) }
                return@launch
            }
            _uiState.update { it.copy(emitClientConsulting = true, emitClientError = null) }
            when (form.docType) {
                ContactDocType.RUC, ContactDocType.EC_RUC -> when (val result = contactsRepository.consultRuc(tenantRuc, num)) {
                    is AppResult.Success -> {
                        val data = result.data
                        val razonSocial = data.razonSocial
                        if (!data.success || razonSocial.isNullOrBlank()) {
                            _uiState.update { it.copy(emitClientConsulting = false, emitClientError = "No se encontró el ${LabelKey.TAX_ID.text}") }
                        } else {
                            _uiState.update {
                                it.copy(
                                    emitClientConsulting = false,
                                    emitClientForm = it.emitClientForm.copy(
                                        docNumber = num,
                                        businessName = razonSocial,
                                        address = data.direccion.orEmpty(),
                                        ubigeo = data.ubigeo?.takeIf { u -> u.length >= 6 }.orEmpty(),
                                    ),
                                )
                            }
                        }
                    }
                    is AppResult.Error -> _uiState.update { it.copy(emitClientConsulting = false, emitClientError = result.message) }
                    AppResult.Loading -> Unit
                }
                ContactDocType.DNI, ContactDocType.EC_CEDULA -> when (val result = contactsRepository.consultDni(tenantRuc, num)) {
                    is AppResult.Success -> {
                        val data = result.data
                        val nombreCompleto = data.nombreCompleto
                        if (!data.success || nombreCompleto.isNullOrBlank()) {
                            _uiState.update { it.copy(emitClientConsulting = false, emitClientError = if (form.docType == ContactDocType.EC_CEDULA) "No se encontró la cédula: escribe el nombre a mano" else "No se encontró el ${LabelKey.NATIONAL_ID.text}") }
                        } else {
                            _uiState.update {
                                it.copy(
                                    emitClientConsulting = false,
                                    emitClientForm = it.emitClientForm.copy(
                                        docNumber = num,
                                        businessName = nombreCompleto,
                                        address = data.direccion?.takeIf { d -> d.isNotBlank() } ?: it.emitClientForm.address,
                                    ),
                                )
                            }
                        }
                    }
                    is AppResult.Error -> _uiState.update { it.copy(emitClientConsulting = false, emitClientError = result.message) }
                    AppResult.Loading -> Unit
                }
                else -> _uiState.update { it.copy(emitClientConsulting = false) }
            }
        }
    }

    fun saveEmitClient() {
        val form = _uiState.value.emitClientForm
        if (form.businessName.trim().isEmpty() || form.docNumber.trim().isEmpty()) {
            _uiState.update { it.copy(emitClientError = "Nombre y documento son obligatorios") }
            return
        }
        ecRucConfirm.warningFor(form)?.let { warning ->
            _uiState.update { it.copy(emitClientError = warning) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(emitClientSaving = true, emitClientError = null) }
            val normalized = form.copy(docNumber = sanitizeDocNumber(form.docType, form.docNumber))
            when (val result = contactsRepository.createCustomer(normalized)) {
                is AppResult.Success -> {
                    val createdId = result.data.id
                    // Recarga la meta para que el cliente nuevo aparezca en el selector, y lo deja elegido.
                    val branchId = _uiState.value.detail?.branchId
                        ?: sessionStore.userSessionFlow.first()?.activeBranch?.id
                    val meta = if (branchId != null) {
                        when (val m = billingRepository.loadCheckoutMeta(branchId)) {
                            is AppResult.Success -> m.data
                            else -> _uiState.value.emitCheckoutMeta
                        }
                    } else {
                        _uiState.value.emitCheckoutMeta
                    }
                    _uiState.update {
                        it.copy(
                            emitClientSaving = false,
                            emitClientFormOpen = false,
                            emitCheckoutMeta = meta ?: it.emitCheckoutMeta,
                            emitContactId = createdId,
                            snackMessage = "Cliente registrado",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(emitClientSaving = false, emitClientError = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun setEmitDocKind(kind: String) {
        val series = _uiState.value.electronicSeries.filter { it.sunatCode?.trim() == kind }
        _uiState.update {
            it.copy(
                emitDocKind = kind,
                emitSeriesId = series.firstOrNull()?.id,
            )
        }
    }

    fun setEmitSeriesId(seriesId: Int) {
        _uiState.update { it.copy(emitSeriesId = seriesId) }
    }

    fun setEmitIssueDate(date: String) {
        _uiState.update { it.copy(emitIssueDate = date) }
    }

    fun setEmitConsumptionMode(enabled: Boolean) {
        _uiState.update { it.copy(emitConsumptionMode = enabled) }
    }

    fun confirmEmitElectronic() {
        val state = _uiState.value
        val detail = state.detail ?: return
        val seriesId = state.emitSeriesId
        if (seriesId == null) {
            _uiState.update { it.copy(error = "Selecciona una serie") }
            return
        }
        val meta = state.emitCheckoutMeta ?: state.checkoutMeta
        val contacts = meta?.contacts.orEmpty()
        val selectedContact = state.emitContactId?.let { id -> contacts.firstOrNull { it.id == id } }
            ?: detail.contact?.let { brief ->
                com.bendey.restaurant.core.domain.billing.ContactBrief(
                    id = brief.id ?: 0,
                    docType = brief.docType.orEmpty(),
                    docNumber = brief.docNumber.orEmpty(),
                    businessName = brief.businessName.orEmpty(),
                    active = true,
                )
            }
        val emitDocType = if (state.emitDocKind == "01") "FACTURA" else "BOLETA"
        if (selectedContact == null || !checkoutContactIsValid(selectedContact, emitDocType, state.emitDocKind)) {
            _uiState.update {
                it.copy(
                    error = if (invoiceRequiresTaxId(emitDocType, state.emitDocKind)) {
                        "La ${LabelKey.DOC_INVOICE.text.lowercase()} requiere un cliente con ${LabelKey.TAX_ID.text} (11 dígitos)"
                    } else {
                        "Selecciona un cliente"
                    },
                )
            }
            return
        }
        if (exceedsSunatMaxMontoSinRuc(detail.total, selectedContact, state.emitDocKind)) {
            _uiState.update { it.copy(error = sunatMaxMontoSinRucMessage(detail.total)) }
            return
        }
        // Ecuador: factura a consumidor final solo hasta el tope del país (50 USD). Perú: siempre null.
        countryBuyerError(selectedContact, detail.total)?.let { msg ->
            _uiState.update { it.copy(error = msg) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(emitSubmitting = true, error = null) }
            when (
                val result = salesRepository.issueElectronicFromNota(
                    saleId = detail.id,
                    seriesId = seriesId,
                    issueDate = state.emitIssueDate,
                    contactId = state.emitContactId?.takeIf { it > 0 },
                    detailMode = if (state.emitSaleDetailEnabled && state.emitConsumptionMode) "consumption" else "detailed",
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            emitSubmitting = false,
                            emitDialogOpen = false,
                            emitCheckoutMeta = null,
                            selectedSaleId = null,
                            detail = null,
                            snackMessage = result.data.message
                                ?: CountryText.localize("Comprobante generado · revise el envío a SUNAT en Facturación"),
                        )
                    }
                    selectTab(VentasTab.FACTURACION)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(emitSubmitting = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun sendToSunat() {
        val saleId = _uiState.value.detail?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(billingBusy = "send", error = null) }
            when (val result = billingRepository.sendToSunat(saleId)) {
                is AppResult.Success -> {
                    val status = result.data.billingStatus
                    _uiState.update { state ->
                        state.copy(
                            billingBusy = null,
                            snackMessage = result.data.message ?: CountryText.localize("Enviado a SUNAT"),
                            detail = state.detail?.copy(billingStatus = status ?: state.detail.billingStatus),
                            sales = state.sales.map { sale ->
                                if (sale.id == saleId) sale.copy(billingStatus = status ?: sale.billingStatus) else sale
                            },
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(billingBusy = null, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun resendToSunat() {
        val saleId = _uiState.value.detail?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(billingBusy = "resend", error = null) }
            when (val result = billingRepository.resendToSunat(saleId)) {
                is AppResult.Success -> {
                    val status = result.data.billingStatus
                    _uiState.update { state ->
                        state.copy(
                            billingBusy = null,
                            snackMessage = result.data.message ?: CountryText.localize("Reenviado a SUNAT"),
                            detail = state.detail?.copy(billingStatus = status ?: state.detail.billingStatus),
                            sales = state.sales.map { sale ->
                                if (sale.id == saleId) sale.copy(billingStatus = status ?: sale.billingStatus) else sale
                            },
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(billingBusy = null, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    /**
     * Descarga el PDF del comprobante generándolo LOCALMENTE (ticket o A4) y guardándolo en la
     * carpeta Descargas. Nunca se solicita el PDF al facturador: funciona aunque el comprobante
     * no se haya enviado a SUNAT o esté pendiente. El PDF local incluye QR y leyenda de
     * representación impresa cuando es electrónico.
     */
    fun downloadReceiptPdf(format: ReceiptPdfFormat) {
        val data = _uiState.value.receiptPrintData ?: _uiState.value.detail?.printData ?: run {
            _uiState.update { it.copy(snackMessage = "Sin datos para generar PDF") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(billingBusy = "pdf") }
            try {
                val file = receiptPdfService.generate(data, format)
                val suffix = if (format == ReceiptPdfFormat.TICKET) "ticket" else "a4"
                val safeNumber = data.number.replace(Regex("\\s+"), "")
                val displayName = "comprobante-$safeNumber-$suffix.pdf"
                val result = downloadSaver.saveToDownloads(file, displayName, "application/pdf")
                _uiState.update {
                    it.copy(
                        billingBusy = null,
                        snackMessage = when (result) {
                            ExportShareResult.Success -> "PDF guardado en Descargas"
                            is ExportShareResult.Failure -> result.userMessage
                        },
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(billingBusy = null, snackMessage = fileShareService.failureFrom(e).userMessage)
                }
            }
        }
    }

    fun downloadXmlSent(context: Context) {
        downloadBillingDocument(context, BillingDocumentKind.XML, openPdf = false)
    }

    fun downloadXmlGenerated(context: Context) {
        downloadBillingDocument(context, BillingDocumentKind.XML_GENERATED, openPdf = false)
    }

    fun downloadCdr(context: Context) {
        downloadBillingDocument(context, BillingDocumentKind.CDR, openPdf = false)
    }

    fun viewXmlSent() {
        viewBillingXml(BillingDocumentKind.XML, "XML enviado")
    }

    fun viewXmlGenerated() {
        viewBillingXml(BillingDocumentKind.XML_GENERATED, "XML generado")
    }

    fun dismissXmlView() {
        _uiState.update { it.copy(xmlViewOpen = false, xmlViewContent = "", xmlViewTitle = "") }
    }

    private fun viewBillingXml(kind: BillingDocumentKind, title: String) {
        val saleId = _uiState.value.detail?.id ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(billingBusy = kind.pathSegment) }
            when (val result = billingRepository.loadBillingDocumentText(saleId, kind)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        billingBusy = null,
                        xmlViewOpen = true,
                        xmlViewTitle = title,
                        xmlViewContent = result.data,
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(billingBusy = null, snackMessage = result.message ?: "XML no disponible")
                }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun downloadBillingDocument(context: Context, kind: BillingDocumentKind, openPdf: Boolean) {
        val saleId = _uiState.value.detail?.id ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(billingBusy = kind.pathSegment) }
            when (val result = billingRepository.downloadBillingDocument(saleId, kind)) {
                is AppResult.Success -> {
                    val shareResult = withContext(Dispatchers.Main) {
                        if (openPdf) {
                            fileShareService.openPdf(context, result.data)
                        } else {
                            shareBillingDocumentFile(
                                context,
                                fileShareService,
                                result.data,
                                kind.mimeType,
                                kind.defaultFileName,
                            )
                        }
                    }
                    _uiState.update {
                        when (shareResult) {
                            ExportShareResult.Success -> it.copy(
                                billingBusy = null,
                                snackMessage = when (kind) {
                                    BillingDocumentKind.PDF -> "PDF oficial abierto"
                                    BillingDocumentKind.CDR -> "CDR listo para compartir"
                                    else -> "XML listo para compartir"
                                },
                            )
                            is ExportShareResult.Failure -> it.copy(
                                billingBusy = null,
                                snackMessage = shareResult.userMessage,
                            )
                        }
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(billingBusy = null, snackMessage = result.message ?: "Documento no disponible")
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun exportListPdf(context: Context) {
        exportList(context, format = "pdf")
    }

    fun exportListExcel(context: Context) {
        exportList(context, format = "excel")
    }

    private fun exportList(context: Context, format: String) {
        val state = _uiState.value
        if (!state.canFetchList) {
            _uiState.update { it.copy(snackMessage = "Facturación electrónica no habilitada") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(exportBusy = format, error = null) }
            when (
                val result = salesRepository.listAllSalesForExport(
                    from = state.fromDate,
                    to = state.toDate,
                    tab = state.tab,
                    query = state.searchQuery,
                    paymentMethod = state.paymentMethodFilter,
                    billingStatus = state.billingStatusFilter,
                    orderType = state.orderTypeFilter,
                )
            ) {
                is AppResult.Success -> {
                    val shareResult = withContext(Dispatchers.Main) {
                        if (format == "pdf") {
                            exportSalesListPdf(context, fileShareService, state.tab, result.data, state.fromDate, state.toDate)
                        } else {
                            exportSalesListCsv(context, fileShareService, state.tab, result.data, state.fromDate, state.toDate)
                        }
                    }
                    _uiState.update {
                        it.copy(
                            exportBusy = null,
                            snackMessage = when (shareResult) {
                                ExportShareResult.Success ->
                                    if (format == "pdf") "Listado PDF exportado" else "Listado Excel exportado"
                                is ExportShareResult.Failure -> shareResult.userMessage
                            },
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(exportBusy = null, snackMessage = result.message ?: "No se pudo exportar")
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun reprintSelectedSale() {
        val detail = _uiState.value.detail ?: return
        val printData = detail.printData ?: run {
            _uiState.update { it.copy(snackMessage = "Esta venta no tiene datos de impresión") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(detailPrinting = true) }
            val printed = documentPrintService.printSaleDocument(printData, force = true)
            _uiState.update {
                it.copy(
                    detailPrinting = false,
                    snackMessage = printed?.message,
                )
            }
        }
    }

    fun openReceiptModal() {
        val detail = _uiState.value.detail ?: return
        val printData = detail.printData ?: run {
            _uiState.update { it.copy(snackMessage = "Sin datos para generar PDF") }
            return
        }
        viewModelScope.launch {
            val hasPrinter = documentPrintService.hasConfiguredPrinter()
            _uiState.update {
                it.copy(
                    receiptModalOpen = true,
                    receiptPrintData = printData,
                    receiptSaleNumber = detail.displayNumber,
                    receiptTotal = detail.total,
                    receiptHasPrinter = hasPrinter,
                )
            }
        }
    }

    fun dismissReceiptModal() {
        _uiState.update {
            it.copy(receiptModalOpen = false, receiptPrintData = null, receiptBusy = null)
        }
    }

    fun printFromReceiptModal() {
        val data = _uiState.value.receiptPrintData ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(receiptBusy = "print") }
            val ok = documentPrintService.printSaleDocument(data, force = true)
            _uiState.update {
                it.copy(
                    receiptBusy = null,
                    snackMessage = ok?.message,
                )
            }
        }
    }

    fun shareReceiptViaWhatsApp(context: Context) {
        val data = _uiState.value.receiptPrintData ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(receiptBusy = "share") }
            try {
                val file = receiptPdfService.generate(data, ReceiptPdfFormat.TICKET)
                val shareResult = withContext(Dispatchers.Main) {
                    fileShareService.sharePdfWhatsApp(context, file, "Comprobante ${data.number}")
                }
                if (shareResult is ExportShareResult.Failure) {
                    _uiState.update { it.copy(snackMessage = shareResult.userMessage) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackMessage = fileShareService.failureFrom(e).userMessage) }
            } finally {
                _uiState.update { it.copy(receiptBusy = null) }
            }
        }
    }

    fun openReceiptPdf(context: Context, format: ReceiptPdfFormat) {
        val data = _uiState.value.receiptPrintData ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(receiptBusy = "pdf") }
            try {
                val file = receiptPdfService.generate(data, format)
                val shareResult = withContext(Dispatchers.Main) {
                    fileShareService.openPdf(context, file)
                }
                if (shareResult is ExportShareResult.Failure) {
                    _uiState.update { it.copy(snackMessage = shareResult.userMessage) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackMessage = fileShareService.failureFrom(e).userMessage) }
            } finally {
                _uiState.update { it.copy(receiptBusy = null) }
            }
        }
    }

    fun consumeSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }
}

/**
 * Traduce el error del backend a algo accionable frente al mostrador.
 *
 * El backend responde con el motivo real —«la caja del cobro original ya fue cerrada»—, correcto pero
 * escrito para quien lee el codigo. Lo que le sirve al cajero es la salida: abre una caja. Se reconoce
 * por el texto porque el endpoint no manda un codigo; si algun dia lo agrega, esto se reemplaza.
 */
internal fun mensajeDeDevolucion(raw: String?): String {
    val texto = raw?.trim().orEmpty()
    val lower = texto.lowercase()
    return when {
        lower.contains("sesion de caja abierta") || lower.contains("sesión de caja abierta") ->
            "No hay una sesion de caja abierta para registrar la devolucion. Abre una caja antes de realizar esta operacion."
        lower.contains("ya tiene una devolucion") || lower.contains("ya tiene una devolución") ->
            "Esta venta ya tiene registrada una devolucion."
        lower.contains("no tiene un cobro registrado") ->
            "No existe un importe cobrado disponible para devolver."
        lower.contains("permiso") ->
            "No tienes permisos para registrar devoluciones de dinero."
        texto.isNotEmpty() -> texto
        else -> "No se pudo registrar la devolucion."
    }
}

private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

private fun todayPeru(): String = LocalDate.now().format(dateFormatter)

private fun currentMonthStart(): String = LocalDate.now().withDayOfMonth(1).format(dateFormatter)
