package com.bendey.restaurant.feature.mesas

import com.bendey.restaurant.core.domain.billing.checkoutContactIsValid
import com.bendey.restaurant.core.domain.billing.filterRestaurantCheckoutSeries
import com.bendey.restaurant.core.domain.billing.preferSeries
import com.bendey.restaurant.core.domain.billing.openingSeries
import com.bendey.restaurant.core.data.billing.CheckoutSeriesPreferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.data.feedback.CartFeedback
import com.bendey.restaurant.core.data.printer.DocumentPrintService
import com.bendey.restaurant.core.data.printer.ComandaPrintAlert
import com.bendey.restaurant.core.data.printer.KitchenPrintService
import com.bendey.restaurant.core.data.printer.comandaPrintFeedback
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.print.PrintOutcome
import com.bendey.restaurant.core.data.export.BendeyFileShareService
import com.bendey.restaurant.core.data.export.ExportShareResult
import com.bendey.restaurant.core.data.receipt.ReceiptPdfFormat
import com.bendey.restaurant.core.data.receipt.ReceiptPdfService
import com.bendey.restaurant.core.data.repository.checkoutPaymentPrecheckError
import com.bendey.restaurant.core.data.repository.defaultPaymentMethodCode
import com.bendey.restaurant.core.data.repository.cashSessionIdForCheckout
import com.bendey.restaurant.core.data.repository.requiresOpenCashSessionForCheckout
import com.bendey.restaurant.core.data.repository.parseCheckoutPayments
import com.bendey.restaurant.core.data.repository.pickDefaultNotaVentaSeries
import com.bendey.restaurant.core.data.repository.pickVariosContactId
import com.bendey.restaurant.core.domain.billing.BillSessionInput
import com.bendey.restaurant.core.domain.billing.BillSessionResult
import com.bendey.restaurant.core.domain.billing.BillingRepository
import com.bendey.restaurant.core.domain.billing.CheckoutDiscountMode
import com.bendey.restaurant.core.domain.billing.CheckoutMeta
import com.bendey.restaurant.core.domain.catalog.SettingsRepository
import com.bendey.restaurant.core.domain.billing.CheckoutPaymentDraft
import com.bendey.restaurant.core.domain.billing.ComandaCheckoutRow
import com.bendey.restaurant.core.domain.billing.partitionComandasFromSession
import com.bendey.restaurant.core.domain.billing.SplitUnits
import com.bendey.restaurant.core.domain.billing.VoidComandas
import com.bendey.restaurant.core.domain.billing.VoidedComanda
import com.bendey.restaurant.core.domain.billing.TaxConfig
import com.bendey.restaurant.core.domain.billing.resolveTaxRatePercent
import com.bendey.restaurant.core.domain.billing.CheckoutBase
import com.bendey.restaurant.core.domain.billing.calcCheckoutDiscountAmount
import com.bendey.restaurant.core.domain.billing.cartLineTotals
import com.bendey.restaurant.core.domain.billing.checkoutBase
import com.bendey.restaurant.core.domain.billing.calcPayableTotalWithServiceCharge
import com.bendey.restaurant.core.domain.billing.calcServiceChargePreview
import com.bendey.restaurant.core.domain.billing.paidCoversTotal
import com.bendey.restaurant.core.domain.billing.roundSunat
import com.bendey.restaurant.core.domain.billing.ContactBrief
import com.bendey.restaurant.core.domain.contacts.ContactDocType
import com.bendey.restaurant.core.domain.contacts.ContactFormInput
import com.bendey.restaurant.core.domain.contacts.ContactsRepository
import com.bendey.restaurant.core.domain.contacts.EcRucConfirm
import com.bendey.restaurant.core.domain.contacts.sanitizeDocNumber
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.permission.RestaurantPermissions
import com.bendey.restaurant.core.domain.catalog.ComboFormInput
import com.bendey.restaurant.core.domain.catalog.CombosRepository
import com.bendey.restaurant.core.domain.catalog.ModifierGroup
import com.bendey.restaurant.core.domain.catalog.ModifiersRepository
import com.bendey.restaurant.core.domain.catalog.ProductPresentation
import com.bendey.restaurant.core.domain.pos.loadComboComponentMetadata
import com.bendey.restaurant.core.domain.pos.resolveComboComponentProductNames
import com.bendey.restaurant.core.domain.pos.selectedComboProductIds
import com.bendey.restaurant.core.domain.pos.appendCartLine
import com.bendey.restaurant.core.domain.pos.buildComboConfigJson
import com.bendey.restaurant.core.domain.pos.buildComboConfigureKey
import com.bendey.restaurant.core.domain.pos.buildConfigureKey
import com.bendey.restaurant.core.domain.pos.calcUnitPriceWithModifiers
import com.bendey.restaurant.core.domain.pos.ComboCartConfig
import com.bendey.restaurant.core.domain.pos.ComboConfigureState
import com.bendey.restaurant.core.domain.pos.comboComponentModifiersList
import com.bendey.restaurant.core.domain.pos.comboNeedsConfiguration
import com.bendey.restaurant.core.domain.pos.decrementCartLine
import com.bendey.restaurant.core.domain.pos.getProductExtraGroups
import com.bendey.restaurant.core.domain.pos.manualCartLine
import com.bendey.restaurant.core.domain.pos.ManualProductInput
import com.bendey.restaurant.core.domain.pos.modifiersToJson
import com.bendey.restaurant.core.domain.pos.modifierSummaryText
import com.bendey.restaurant.core.domain.pos.PosCatalogTab
import com.bendey.restaurant.core.domain.pos.PosComboItem
import com.bendey.restaurant.core.domain.pos.ProductConfigureState
import com.bendey.restaurant.core.domain.pos.productNeedsConfiguration
import com.bendey.restaurant.core.domain.pos.selectPresentation
import com.bendey.restaurant.core.domain.pos.setOptionQuantity
import com.bendey.restaurant.core.domain.pos.toggleExtraSelection
import com.bendey.restaurant.core.domain.pos.setSlotOptionQuantity
import com.bendey.restaurant.core.domain.pos.toggleSlotOption
import com.bendey.restaurant.core.domain.pos.updateCartLineNotes
import com.bendey.restaurant.core.domain.pos.validateModifierSelection
import com.bendey.restaurant.core.domain.pos.validateSlotSelections
import com.bendey.restaurant.core.domain.pos.validateComboComponentModifiers
import com.bendey.restaurant.core.domain.products.ProductsRepository
import com.bendey.restaurant.core.domain.products.toFormInput
import com.bendey.restaurant.core.domain.catalog.ProductImageRepository
import com.bendey.restaurant.core.domain.restaurant.MesasRepository
import com.bendey.restaurant.core.domain.pos.toOrderItemInput
import com.bendey.restaurant.core.domain.restaurant.PosCartLine
import com.bendey.restaurant.core.domain.restaurant.PosProduct
import com.bendey.restaurant.core.domain.restaurant.PosRepository
import com.bendey.restaurant.core.domain.restaurant.ProductCategory
import com.bendey.restaurant.core.domain.restaurant.SessionComandaSummary
import com.bendey.restaurant.core.domain.restaurant.SessionOrderSummary
import com.bendey.restaurant.core.domain.restaurant.TableSessionDetail
import com.bendey.restaurant.core.domain.restaurant.toComandaLine
import com.bendey.restaurant.core.domain.session.UserSessionStore
import com.bendey.restaurant.core.domain.waiter.GUESTS_NOT_SAVED_MESSAGE
import com.bendey.restaurant.core.domain.waiter.IdempotencyKeyHolder
import com.bendey.restaurant.core.domain.waiter.SyncGuard
import com.bendey.restaurant.core.domain.waiter.buildSessionPatch
import com.bendey.restaurant.core.domain.waiter.cartSignature
import com.bendey.restaurant.core.domain.waiter.shouldAutoCloseEmptySession
import com.bendey.restaurant.core.domain.waiter.stampManualLines
import com.bendey.restaurant.core.realtime.UiPresence
import com.bendey.restaurant.core.realtime.recovery.RestaurantHydrators
import com.bendey.restaurant.core.realtime.store.SessionsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.math.round

data class MesaUiState(
    val loading: Boolean = true,
    val sending: Boolean = false,
    val printingPrecuenta: Boolean = false,
    val session: TableSessionDetail? = null,
    val products: List<PosProduct> = emptyList(),
    val productsTotal: Int = 0,
    val productsPage: Int = 1,
    val productsLoadingMore: Boolean = false,
    val categories: List<ProductCategory> = emptyList(),
    /** Alta rápida de producto abierta (null = cerrada). */
    val quickCreate: com.bendey.restaurant.core.ui.pos.ProductQuickCreateState? = null,
    /** Puede crear productos desde el catálogo (permiso de administración). */
    val canCreateProduct: Boolean = false,
    val preparationAreas: List<com.bendey.restaurant.core.domain.catalog.PreparationAreaItem> = emptyList(),
    val selectedCategoryId: Int? = null,
    val searchQuery: String = "",
    val catalogTab: PosCatalogTab = PosCatalogTab.PRODUCTS,
    val combos: List<PosComboItem> = emptyList(),
    val productConfigure: ProductConfigureState? = null,
    val comboConfigure: ComboConfigureState? = null,
    val cart: List<PosCartLine> = emptyList(),
    val checkoutOpen: Boolean = false,
    val checkoutMetaLoading: Boolean = false,
    val checkoutSubmitting: Boolean = false,
    val checkoutMeta: CheckoutMeta? = null,
    val checkoutSeriesId: Int? = null,
    val checkoutDocType: String = "NOTA DE VENTA",
    val checkoutContactId: Int? = null,
    val checkoutPayments: List<CheckoutPaymentDraft> = emptyList(),
    /** Propina voluntaria del cobro (no va en el comprobante). */
    val checkoutTip: com.bendey.restaurant.core.domain.tips.TipDraft = com.bendey.restaurant.core.domain.tips.TipDraft(),
    val tipStaff: List<com.bendey.restaurant.core.ui.checkout.TipStaffChoice> = emptyList(),
    val checkoutDiscountMode: CheckoutDiscountMode = CheckoutDiscountMode.PERCENT,
    val checkoutDiscountValue: String = "0",
    val allowCheckoutDiscount: Boolean = false,
    /** Control de descuentos encendido y sin permiso personal: sin descuento ni producto manual (precio libre). */
    val discountsLocked: Boolean = false,
    /** Ajustes → «Mostrar stock en el POS»: ícono de stock en las tarjetas de productos que controlan stock. */
    val showPosStock: Boolean = false,
    val checkoutSuccess: BillSessionResult? = null,
    val checkoutSessionClosed: Boolean = true,
    val checkoutPrintNote: String? = null,
    val selectedComandaIds: List<Int> = emptyList(),
    /** Dividir por unidades: cuántas unidades cobrar de cada línea elegida (sin entrada = la línea completa). */
    val billQuantities: Map<Int, Int> = emptyMap(),
    val splitBillEnabled: Boolean = false,
    // "Venta por consumo": el checkbox solo aparece si la sucursal lo tiene habilitado. El
    // backend igual revalida siempre — este ViewModel no decide nada por su cuenta.
    val saleDetailEnabled: Boolean = false,
    val consumptionMode: Boolean = false,
    // Recargo al Consumo (RC): solo para previsualizar y sumar al total a cobrar en el checkout
    // — el backend es quien lo calcula y congela de verdad al crear la venta (ver
    // core/domain/billing/ServiceChargePreview.kt).
    val serviceChargeEnabled: Boolean = false,
    val serviceChargeRate: Double = 0.0,
    val receiptHasPrinter: Boolean = false,
    val receiptBusy: String? = null,
    val reprintingOrderId: Int? = null,
    val reprintingAll: Boolean = false,
    val closingMesa: Boolean = false,
    val voidComanda: SessionComandaSummary? = null,
    val voidReason: String = "",
    val voidPin: String = "",
    /** Unidades a anular de [voidComanda] (1…N); 1 por defecto cuando la línea tiene varias. */
    val voidUnits: Int = 1,
    val voidSubmitting: Boolean = false,
    val comandaNoteTarget: SessionComandaSummary? = null,
    val comandaNoteText: String = "",
    val comandaNoteSubmitting: Boolean = false,
    val error: String? = null,
    val snackMessage: String? = null,
    /** Pedido enviado a cocina cuya comanda no salió en papel; el mozo debe enterarse y poder reimprimir. */
    val comandaPrintAlert: ComandaPrintAlert? = null,
    val reprintingFromAlert: Boolean = false,
    val canChargeOrders: Boolean = false,
    val canAnularComanda: Boolean = false,
    val canOperateCash: Boolean = false,
    /** Alta rápida de cliente sin salir del cobro — ver [ClientQuickAddDialog]. */
    val clientQuickAddOpen: Boolean = false,
    val clientQuickAddForm: ContactFormInput = ContactFormInput(),
    val clientQuickAddSaving: Boolean = false,
    val clientQuickAddConsulting: Boolean = false,
    val clientQuickAddError: String? = null,
    val tenantRuc: String = "",
    /** Guardando comensales/nota desde los chips de la cabecera. */
    val savingSessionDetails: Boolean = false,
) {
    private val taxConfig: TaxConfig
        get() = TaxConfig(
            taxRate = resolveTaxRatePercent(checkoutMeta?.taxRate),
            isNRUS = checkoutMeta?.isNRUS ?: false,
            hasAmazonBenefit = checkoutMeta?.hasAmazonBenefit ?: false,
        )

    /** Lo que cuesta la línea, con el impuesto aunque el precio no lo incluya. */
    fun cartLineTotal(line: PosCartLine): Double = cartLineTotals(line, taxConfig).total
    val cartTotal: Double get() = roundSunat(cart.sumOf(::cartLineTotal))
    val cartCount: Int get() = cart.sumOf { it.quantity }
    val sessionTotal: Double get() = session?.totalAmount ?: 0.0

    private val partitionedComandas get() = partitionComandasFromSession(session)
    val pendingComandaRows: List<ComandaCheckoutRow> get() = partitionedComandas.pending
    val billedComandaRows: List<ComandaCheckoutRow> get() = partitionedComandas.billed

    /** Líneas pendientes marcadas para este cobro. */
    val selectedPendingComandas: List<SessionComandaSummary>
        get() = pendingComandaRows.filter { selectedComandaIds.contains(it.comanda.id) }.map { it.comanda }

    private val checkoutBase: CheckoutBase
        get() = checkoutBase(
            cart = cart,
            comandas = if (splitBillEnabled) selectedPendingComandas else pendingComandaRows.map { it.comanda },
            sessionTotal = if (splitBillEnabled) null else sessionTotal,
            taxConfig = taxConfig,
            quantities = if (splitBillEnabled) billQuantities else emptyMap(),
        )

    val checkoutRawTotal: Double get() = checkoutBase.total

    val isFullPendingSelection: Boolean
        get() {
            val pending = pendingComandaRows
            if (pending.isEmpty()) return true
            return pending.all { selectedComandaIds.contains(it.comanda.id) } &&
                selectedComandaIds.size == pending.size &&
                !SplitUnits.hasPartial(selectedPendingComandas, billQuantities)
        }

    val allowDiscountInCheckout: Boolean
        get() = if (splitBillEnabled) allowCheckoutDiscount && isFullPendingSelection else allowCheckoutDiscount

    val showSplitBillOption: Boolean get() = pendingComandaRows.isNotEmpty()

    private val discountNumeric: Double
        get() = checkoutDiscountValue.replace(',', '.').trim().toDoubleOrNull() ?: 0.0

    val checkoutDiscountAmount: Double
        get() = calcCheckoutDiscountAmount(checkoutRawTotal, checkoutDiscountMode, discountNumeric)

    /**
     * Única fuente de verdad del RC en el ViewModel — ver la misma nota en `PosUiState`. Antes
     * MesaScreen calculaba esto por su cuenta (solo para pintar "RC 5%") mientras
     * `checkoutPayableTotal` —el que de verdad prellena el pago y valida el cobro— lo ignoraba.
     */
    val checkoutServiceChargeAmount: Double
        get() = calcServiceChargePreview(
            total = checkoutRawTotal,
            discountAmount = checkoutDiscountAmount,
            rate = serviceChargeRate,
            enabled = serviceChargeEnabled,
            taxRatePercent = taxConfig.taxRate,
            subtotalRatio = checkoutBase.subtotalRatio,
        )

    val checkoutPayableTotal: Double
        get() = calcPayableTotalWithServiceCharge(
            rawTotal = checkoutRawTotal,
            mode = checkoutDiscountMode,
            value = discountNumeric,
            serviceChargeRate = serviceChargeRate,
            serviceChargeEnabled = serviceChargeEnabled,
            taxRatePercent = taxConfig.taxRate,
            subtotalRatio = checkoutBase.subtotalRatio,
        )

    val sessionOrders: List<SessionOrderSummary> get() = session?.orders.orEmpty()
    val hasSentComandas: Boolean get() = sessionOrders.any { it.comandas.isNotEmpty() }
    val canClearCart: Boolean get() = cart.isNotEmpty() && !hasSentComandas
    val canCloseMesa: Boolean get() =
        canChargeOrders && sessionTotal <= 0 && cart.isEmpty() && !checkoutSubmitting && !sending
    val hasMoreProducts: Boolean get() = products.size < productsTotal
}

private fun roundMoney(value: Double): Double = round(value * 100.0) / 100.0

@HiltViewModel
class MesaViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val mesasRepository: MesasRepository,
    private val posRepository: PosRepository,
    private val billingRepository: BillingRepository,
    private val checkoutSeriesPreferences: CheckoutSeriesPreferences,
    private val kitchenPrintService: KitchenPrintService,
    private val documentPrintService: DocumentPrintService,
    private val receiptPdfService: ReceiptPdfService,
    private val fileShareService: BendeyFileShareService,
    private val cartFeedback: CartFeedback,
    private val sessionStore: UserSessionStore,
    private val productImageRepository: ProductImageRepository,
    private val productsRepository: ProductsRepository,
    private val digitalMenuRepository: com.bendey.restaurant.core.domain.digitalmenu.DigitalMenuRepository,
    private val preparationAreasRepository: com.bendey.restaurant.core.domain.catalog.PreparationAreasRepository,
    private val modifiersRepository: ModifiersRepository,
    private val combosRepository: CombosRepository,
    private val restaurantHydrators: RestaurantHydrators,
    private val sessionsStore: SessionsStore,
    private val contactsRepository: ContactsRepository,
    private val settingsRepository: SettingsRepository,
    private val opsRepository: com.bendey.restaurant.core.domain.ops.OpsRepository,
    productStockRepository: com.bendey.restaurant.core.domain.products.ProductStockRepository,
) : ViewModel() {

    val assetsBaseUrl: String?
        get() = productImageRepository.tenantAssetsBaseUrl()

    private val sessionId: Int = checkNotNull(savedStateHandle.get<Int>("sessionId"))

    private val ecRucConfirm = EcRucConfirm()
    private val _uiState = MutableStateFlow(MesaUiState())
    val uiState: StateFlow<MesaUiState> = _uiState.asStateFlow()

    /** Carga del catálogo en curso (búsqueda/categoría): una nueva cancela la anterior. */
    private var productsJob: Job? = null

    /**
     * Guard SINCRONO de "Enviar a cocina" y "Cobrar": se toma ANTES de lanzar la corrutina, así dos toques
     * seguidos (que llegan antes de que `sending`/`checkoutSubmitting` lleguen a la UI) no envían dos rondas.
     * Envío y cobro comparten el candado: no pueden correr a la vez.
     */
    private val orderSubmitGuard = SyncGuard()

    /** `Idempotency-Key` del carrito en curso: misma key en reintentos, nueva si cambia o tras éxito. */
    private val idempotencyKeys = IdempotencyKeyHolder()

    private val leaveGuard = SyncGuard()

    init {
        UiPresence.trackSession(sessionId, true)
        refreshAll()
        warmCheckoutMeta()
        // Control de descuentos: se vuelve a consultar al iniciar sesión (cambia el usuario o el token).
        viewModelScope.launch {
            sessionStore.userSessionFlow.map { it?.token }.distinctUntilChanged().collect { token ->
                if (token != null) refreshOpsControls()
            }
        }
        viewModelScope.launch {
            sessionStore.userSessionFlow.collect { session ->
                val perms = session?.restaurantPermissions.orEmpty()
                val employeeType = session?.user?.employeeType
                _uiState.update {
                    it.copy(
                        canChargeOrders = RestaurantPermissions.canChargeOrders(perms),
                        canAnularComanda = RestaurantPermissions.canAnularComanda(perms),
                        canCreateProduct = RestaurantPermissions.hasPermission(perms, RestaurantPermissions.PERM_ADMIN),
                        canOperateCash = RestaurantPermissions.canChargeCashByRole(employeeType, perms),
                    )
                }
            }
        }
        // Refleja patches WS aplicados a esta sesión en sessionsStore (restaurant.session.updated, etc.)
        // sin esperar al próximo loadSession() explícito — paridad con useMesaSession (Tauri).
        viewModelScope.launch {
            sessionsStore.state.collect { snapshot ->
                val patched = snapshot.entities[sessionId.toString()] ?: return@collect
                _uiState.update { if (it.session != patched) it.copy(session = patched) else it }
            }
        }
        viewModelScope.launch {
            sessionStore.tenantFlow.collect { tenant ->
                _uiState.update { it.copy(tenantRuc = tenant?.ruc.orEmpty()) }
            }
        }
    }

    override fun onCleared() {
        UiPresence.trackSession(sessionId, false)
        super.onCleared()
    }

    private fun warmCheckoutMeta() {
        viewModelScope.launch {
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id ?: return@launch
            when (val result = checkoutSeriesPreferences.applyTo(billingRepository.loadCheckoutMeta(branchId))) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        if (state.checkoutMeta != null) state else state.copy(checkoutMeta = result.data)
                    }
                    applyCheckoutDefaults(result.data)
                }
                else -> Unit
            }
            // "Por consumo" y RC: van acá y NO solo en loadCheckoutMeta() porque warmCheckoutMeta()
            // se dispara primero (al abrir la pantalla) y deja checkoutMeta != null — el guard de
            // loadCheckoutMeta() ("if checkoutMeta == null") nunca corría, así que estos ajustes
            // nunca se cargaban aunque la sucursal los tuviera activados (bug 2026-09-14).
            loadBranchCheckoutConfigs(branchId)
        }
    }

    /** Config de "por consumo" y Recargo al Consumo de la sucursal, para el checkout. */
    private fun loadBranchCheckoutConfigs(branchId: Int) {
        viewModelScope.launch {
            when (val cfg = settingsRepository.getSaleDetailConfig(branchId)) {
                is AppResult.Success -> _uiState.update { it.copy(saleDetailEnabled = cfg.data.enabled) }
                else -> _uiState.update { it.copy(saleDetailEnabled = false) }
            }
            when (val cfg = settingsRepository.getServiceChargeConfig(branchId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(serviceChargeEnabled = cfg.data.enabled, serviceChargeRate = cfg.data.rate)
                }
                else -> _uiState.update { it.copy(serviceChargeEnabled = false, serviceChargeRate = 0.0) }
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            loadSession()
            loadCatalog()
            _uiState.update { it.copy(loading = false) }
        }
    }

    fun refreshSession() {
        viewModelScope.launch { loadSession() }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        reloadProducts(debounceMs = if (query.isBlank()) 0L else SEARCH_DEBOUNCE_MS)
    }

    fun selectCategory(categoryId: Int?) {
        _uiState.update { it.copy(selectedCategoryId = categoryId) }
        reloadProducts()
    }

    /**
     * Antes cada letra del buscador disparaba su propia consulta («a», «an», «ant»…) y todas corrían:
     * con internet débil se encolaban y la pantalla esperaba varios segundos (El Braserito, 24-oct:
     * el servidor respondía en 0,02 s y el celular veía 3–8 s). Ahora se espera a que el usuario deje
     * de escribir y la búsqueda anterior se cancela (Retrofit corta la llamada HTTP al cancelar).
     */
    private fun reloadProducts(debounceMs: Long = 0L) {
        productsJob?.cancel()
        productsJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            loadProducts()
        }
    }

    fun loadMoreProducts() {
        val state = _uiState.value
        if (state.productsLoadingMore || !state.hasMoreProducts) return
        viewModelScope.launch { loadProducts(reset = false) }
    }

    fun setCatalogTab(tab: PosCatalogTab) {
        if (_uiState.value.catalogTab == tab) return
        _uiState.update { it.copy(catalogTab = tab, searchQuery = "") }
        productsJob?.cancel()
        viewModelScope.launch {
            if (tab == PosCatalogTab.PRODUCTS) {
                loadProducts()
            }
            if (tab == PosCatalogTab.COMBOS && _uiState.value.combos.isEmpty()) {
                loadCombos()
            }
        }
    }

    private fun loadCombos() {
        viewModelScope.launch {
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            when (val result = combosRepository.listPosCombos(branchId)) {
                is AppResult.Success -> _uiState.update { it.copy(combos = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun addToCart(product: PosProduct) = onProductClick(product)

    // ── Alta rápida de producto desde el catálogo (permiso de administración, igual que en escritorio) ──

    fun openQuickCreateProduct(initialName: String = "") {
        if (!_uiState.value.canCreateProduct) return
        _uiState.update { it.copy(quickCreate = com.bendey.restaurant.core.ui.pos.ProductQuickCreateState(initialName = initialName)) }
        if (_uiState.value.preparationAreas.isEmpty()) {
            viewModelScope.launch {
                when (val areas = preparationAreasRepository.listPreparationAreas(activeOnly = true)) {
                    is AppResult.Success -> _uiState.update { it.copy(preparationAreas = areas.data) }
                    else -> Unit
                }
            }
        }
    }

    fun dismissQuickCreateProduct() {
        if (_uiState.value.quickCreate?.saving == true) return
        _uiState.update { it.copy(quickCreate = null) }
    }

    fun submitQuickCreateProduct(form: com.bendey.restaurant.core.domain.products.ProductFormInput) {
        val current = _uiState.value.quickCreate ?: return
        if (current.saving) return
        viewModelScope.launch {
            _uiState.update { it.copy(quickCreate = current.copy(saving = true, error = null)) }
            when (val result = productsRepository.createProduct(form)) {
                is AppResult.Success -> {
                    val created = result.data
                    var snack: String? = null
                    if (digitalMenuRepository.setMenuChannelEnabled(created.id, form.menuChannelEnabled) is AppResult.Error) {
                        snack = "Producto creado; no se pudo guardar el canal menú digital"
                    }
                    _uiState.update { it.copy(quickCreate = null) }
                    // Se busca por su código (único, recién generado) para agregarlo con los datos del catálogo.
                    val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
                    val match = (posRepository.loadProducts(
                        query = created.code,
                        categoryId = null,
                        page = 1,
                        branchId = branchId,
                        catalogOnly = true,
                    ) as? AppResult.Success)?.data?.first?.firstOrNull { it.id == created.id }
                    if (match != null) {
                        onProductClick(match)
                        if (snack == null) snack = "«${created.name}» agregado"
                    } else {
                        snack = "Producto creado; búscalo en el catálogo para agregarlo"
                    }
                    _uiState.update { it.copy(snackMessage = snack) }
                    reloadProducts()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(quickCreate = current.copy(saving = false, error = result.message))
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onProductClick(product: PosProduct) {
        if (!product.availableForSale) {
            _uiState.update { it.copy(error = "${product.name} no está disponible") }
            return
        }
        if (productNeedsConfiguration(product)) openProductConfigure(product) else addSimpleProduct(product)
    }

    fun onComboClick(combo: PosComboItem) {
        if (comboNeedsConfiguration(combo)) openComboConfigure(combo)
        else viewModelScope.launch { resolveAndAddCombo(combo, ComboCartConfig()) }
    }

    private fun openProductConfigure(product: PosProduct) {
        _uiState.update { it.copy(productConfigure = ProductConfigureState(product = product), error = null) }
        viewModelScope.launch {
            val detail = productsRepository.getProductDetail(product.id)
            val groups = modifiersRepository.listModifierGroups()
            when {
                detail is AppResult.Error -> _uiState.update {
                    it.copy(productConfigure = it.productConfigure?.copy(loading = false, error = detail.message))
                }
                groups is AppResult.Error -> _uiState.update {
                    it.copy(productConfigure = it.productConfigure?.copy(loading = false, error = groups.message))
                }
                detail is AppResult.Success && groups is AppResult.Success -> {
                    val form = detail.data.toFormInput()
                    val extraGroups = getProductExtraGroups(form.modifierGroupIds, groups.data, product)
                    val initialSelected = form.presentations
                        .firstOrNull { it.active && it.name.isNotBlank() }
                        ?.let { selectPresentation(emptyList(), it) } ?: emptyList()
                    _uiState.update {
                        it.copy(
                            productConfigure = it.productConfigure?.copy(
                                loading = false,
                                presentations = form.presentations,
                                extraGroups = extraGroups,
                                selected = initialSelected,
                            ),
                        )
                    }
                }
                else -> Unit
            }
        }
    }

    fun dismissProductConfigure() { _uiState.update { it.copy(productConfigure = null) } }
    fun updateProductConfigureNote(note: String) {
        _uiState.update { it.copy(productConfigure = it.productConfigure?.copy(kitchenNote = note, error = null)) }
    }
    fun selectProductPresentation(presentation: ProductPresentation) {
        _uiState.update { state ->
            val cfg = state.productConfigure ?: return@update state
            state.copy(productConfigure = cfg.copy(selected = selectPresentation(cfg.selected, presentation), error = null))
        }
    }
    fun toggleProductExtra(group: ModifierGroup, optionId: Int) {
        _uiState.update { state ->
            val cfg = state.productConfigure ?: return@update state
            state.copy(productConfigure = cfg.copy(selected = toggleExtraSelection(cfg.selected, group, optionId), error = null))
        }
    }

    fun setProductExtraQuantity(group: ModifierGroup, optionId: Int, quantity: Int) {
        _uiState.update { state ->
            val cfg = state.productConfigure ?: return@update state
            state.copy(
                productConfigure = cfg.copy(
                    selected = setOptionQuantity(cfg.selected, group, optionId, quantity),
                    error = null,
                ),
            )
        }
    }

    fun confirmProductConfigure() {
        val cfg = _uiState.value.productConfigure ?: return
        val validation = validateModifierSelection(cfg.presentations, cfg.extraGroups, cfg.selected, cfg.product)
        if (validation != null) {
            _uiState.update { it.copy(productConfigure = cfg.copy(error = validation)) }
            return
        }
        val unitPrice = calcUnitPriceWithModifiers(cfg.product.salePrice, cfg.selected)
        val line = PosCartLine(
            cartKey = buildConfigureKey(cfg.selected, cfg.kitchenNote),
            product = cfg.product,
            quantity = 1,
            notes = cfg.kitchenNote,
            unitPrice = unitPrice,
            modifiersJson = modifiersToJson(cfg.selected).takeIf { it.isNotBlank() },
            subtitle = modifierSummaryText(cfg.selected).takeIf { it.isNotBlank() },
        )
        cartFeedback.playAddToCart()
        _uiState.update {
            it.copy(cart = appendCartLine(it.cart, line), productConfigure = null)
        }
    }

    private fun openComboConfigure(combo: PosComboItem) {
        _uiState.update { it.copy(comboConfigure = ComboConfigureState(combo = combo), error = null) }
        viewModelScope.launch {
            when (val result = combosRepository.getCombo(combo.id)) {
                is AppResult.Success -> {
                    val form = result.data
                    val productNames = resolveComboComponentProductNames(
                        productsRepository = productsRepository,
                        form = form,
                        catalogProducts = _uiState.value.products,
                    )
                    _uiState.update {
                        it.copy(
                            comboConfigure = it.comboConfigure?.copy(
                                loading = false,
                                form = form,
                                componentProductNames = productNames,
                            ),
                        )
                    }
                    loadComboComponentModifierGroups()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(comboConfigure = it.comboConfigure?.copy(loading = false, error = result.message))
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun dismissComboConfigure() { _uiState.update { it.copy(comboConfigure = null) } }
    fun updateComboConfigureNote(note: String) {
        _uiState.update { it.copy(comboConfigure = it.comboConfigure?.copy(kitchenNote = note, error = null)) }
    }
    fun toggleComboSlot(slot: com.bendey.restaurant.core.domain.catalog.ComboSlot, optionId: Int) {
        _uiState.update { state ->
            val cfg = state.comboConfigure ?: return@update state
            state.copy(comboConfigure = cfg.copy(selections = toggleSlotOption(cfg.selections, slot, optionId), error = null))
        }
        previewComboPrice()
        loadComboComponentModifierGroups()
    }
    fun setComboSlotQuantity(slot: com.bendey.restaurant.core.domain.catalog.ComboSlot, optionId: Int, quantity: Int) {
        _uiState.update { state ->
            val cfg = state.comboConfigure ?: return@update state
            state.copy(comboConfigure = cfg.copy(selections = setSlotOptionQuantity(cfg.selections, slot, optionId, quantity), error = null))
        }
        previewComboPrice()
        loadComboComponentModifierGroups()
    }
    fun toggleComboComponentModifier(productId: Int, group: ModifierGroup, optionId: Int) {
        _uiState.update { state ->
            val cfg = state.comboConfigure ?: return@update state
            val current = cfg.componentModifiers[productId].orEmpty()
            val updated = toggleExtraSelection(current, group, optionId)
            state.copy(
                comboConfigure = cfg.copy(
                    componentModifiers = cfg.componentModifiers + (productId to updated),
                    error = null,
                ),
            )
        }
        previewComboPrice()
    }
    fun setComboComponentModifierQuantity(productId: Int, group: ModifierGroup, optionId: Int, quantity: Int) {
        _uiState.update { state ->
            val cfg = state.comboConfigure ?: return@update state
            val current = cfg.componentModifiers[productId].orEmpty()
            state.copy(
                comboConfigure = cfg.copy(
                    componentModifiers = cfg.componentModifiers + (productId to setOptionQuantity(current, group, optionId, quantity)),
                    error = null,
                ),
            )
        }
        previewComboPrice()
    }
    fun selectComboComponentPresentation(productId: Int, presentation: ProductPresentation) {
        _uiState.update { state ->
            val cfg = state.comboConfigure ?: return@update state
            val current = cfg.componentModifiers[productId].orEmpty()
            state.copy(
                comboConfigure = cfg.copy(
                    componentModifiers = cfg.componentModifiers + (productId to selectPresentation(current, presentation)),
                    error = null,
                ),
            )
        }
        previewComboPrice()
    }
    private fun loadComboComponentModifierGroups() {
        viewModelScope.launch {
            val cfg = _uiState.value.comboConfigure ?: return@launch
            val form = cfg.form ?: return@launch
            val productIds = selectedComboProductIds(form, cfg.selections)
            if (productIds.isEmpty()) {
                _uiState.update {
                    it.copy(
                        comboConfigure = it.comboConfigure?.copy(
                            componentModifierGroups = emptyMap(),
                            componentPresentations = emptyMap(),
                        ),
                    )
                }
                return@launch
            }
            val metadata = loadComboComponentMetadata(
                productsRepository = productsRepository,
                modifiersRepository = modifiersRepository,
                productIds = productIds,
                existingNames = cfg.componentProductNames,
            )
            _uiState.update { state ->
                val current = state.comboConfigure ?: return@update state
                state.copy(
                    comboConfigure = current.copy(
                        componentModifierGroups = metadata.modifierGroups,
                        componentProductNames = metadata.productNames,
                        componentPresentations = metadata.presentations,
                    ),
                )
            }
        }
    }
    private fun previewComboPrice() {
        val cfg = _uiState.value.comboConfigure ?: return
        if (cfg.form == null) return
        viewModelScope.launch {
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id ?: return@launch
            val configJson = buildComboConfigJson(
                ComboCartConfig(
                    selections = cfg.selections,
                    componentModifiers = comboComponentModifiersList(cfg.componentModifiers),
                ),
            )
            when (val result = combosRepository.resolveCombo(cfg.combo.id, branchId, configJson)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(comboConfigure = it.comboConfigure?.copy(resolvedPrice = result.data.unitPrice))
                }
                else -> Unit
            }
        }
    }
    fun confirmComboConfigure() {
        val cfg = _uiState.value.comboConfigure ?: return
        val validation = cfg.form?.slots?.let { validateSlotSelections(it, cfg.selections) }
            ?: validateComboComponentModifiers(cfg.componentModifierGroups, cfg.componentModifiers, cfg.componentProductNames)
        if (validation != null) {
            _uiState.update { it.copy(comboConfigure = cfg.copy(error = validation)) }
            return
        }
        viewModelScope.launch {
            resolveAndAddCombo(
                cfg.combo,
                ComboCartConfig(
                    selections = cfg.selections,
                    componentModifiers = comboComponentModifiersList(cfg.componentModifiers),
                ),
                cfg.kitchenNote,
                cfg.resolvedPrice,
            )
            _uiState.update { it.copy(comboConfigure = null) }
        }
    }

    private suspend fun resolveAndAddCombo(
        combo: PosComboItem,
        config: ComboCartConfig,
        notes: String = "",
        knownPrice: Double? = null,
    ) {
        val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id ?: run {
            _uiState.update { it.copy(error = "Selecciona una sucursal") }
            return
        }
        val configJson = buildComboConfigJson(config)
        val resolved = when (val result = combosRepository.resolveCombo(combo.id, branchId, configJson)) {
            is AppResult.Success -> result.data
            is AppResult.Error -> {
                _uiState.update { it.copy(error = result.message) }
                return
            }
            AppResult.Loading -> return
        }
        val unitPrice = knownPrice ?: resolved.unitPrice
        val line = PosCartLine(
            cartKey = buildComboConfigureKey(combo.id, config, notes, unitPrice),
            product = PosProduct(
                id = -combo.id,
                code = "COMBO-${combo.id}",
                name = combo.name,
                salePrice = unitPrice,
                categoryId = null,
                imageUrl = combo.imageUrl,
                igvAffectationType = null,
                priceIncludesIgv = true,
            ),
            quantity = 1,
            notes = notes,
            itemKind = "combo",
            unitPrice = unitPrice,
            comboId = combo.id,
            comboConfigJson = configJson,
            comboSummaryLines = resolved.summaryLines,
        )
        cartFeedback.playAddToCart()
        _uiState.update { it.copy(cart = appendCartLine(it.cart, line)) }
    }

    private fun addSimpleProduct(product: PosProduct) {
        cartFeedback.playAddToCart()
        _uiState.update { state ->
            state.copy(
                cart = appendCartLine(state.cart, PosCartLine(cartKey = "p-${product.id}", product = product, quantity = 1)),
                error = null,
            )
        }
    }

    fun incrementCartLine(line: PosCartLine) {
        cartFeedback.playAddToCart()
        _uiState.update { state ->
            state.copy(cart = appendCartLine(state.cart, line.copy(quantity = 1)))
        }
    }

    fun decrementLine(cartKey: String) {
        _uiState.update { state ->
            state.copy(cart = decrementCartLine(state.cart, cartKey))
        }
    }

    fun removeLine(cartKey: String) {
        _uiState.update { it.copy(cart = it.cart.filter { line -> line.key != cartKey }) }
    }

    fun clearCart() {
        if (!_uiState.value.canClearCart) return
        cartFeedback.playAddToCart()
        // Sin aviso: el carrito vacío ya es visible (R8 paso 8).
        _uiState.update { it.copy(cart = emptyList()) }
    }

    fun updateCartLineNotes(cartKey: String, notes: String) {
        _uiState.update { it.copy(cart = updateCartLineNotes(it.cart, cartKey, notes)) }
    }

    fun openVoidComanda(comanda: SessionComandaSummary) {
        if (!_uiState.value.canAnularComanda) return
        _uiState.update {
            it.copy(voidComanda = comanda, voidReason = "", voidPin = "", voidUnits = 1, error = null)
        }
    }

    fun dismissVoidDialog() {
        if (_uiState.value.voidSubmitting) return
        _uiState.update { it.copy(voidComanda = null, voidReason = "", voidPin = "", voidUnits = 1) }
    }

    /** Comanda de anulación en el área de la línea (si corresponde). No frena nada: solo avisa si falla. */
    private fun printVoidedComanda(voided: VoidedComanda?, reason: String) {
        if (voided == null) return
        viewModelScope.launch {
            val userName = sessionStore.userSessionFlow.first()?.user?.name
            val session = _uiState.value.session
            val outcome = kitchenPrintService.printVoidedComanda(
                voided = voided,
                reason = reason,
                cancelledBy = userName,
                tableName = session?.tableName,
                orderNumber = session?.orders?.firstOrNull { it.id == voided.orderId }?.orderNumber ?: 0,
                waiterName = session?.waiterName ?: userName,
            )
            if (outcome != null && !outcome.isPrinted) _uiState.update { it.copy(snackMessage = "Se anuló, pero no se imprimió la comanda de anulación") }
        }
    }

    fun setVoidUnits(units: Int) {
        val max = _uiState.value.voidComanda?.let { VoidComandas.maxUnits(it.quantity) } ?: return
        _uiState.update { it.copy(voidUnits = units.coerceIn(1, max)) }
    }

    fun setVoidReason(reason: String) {
        _uiState.update { it.copy(voidReason = reason) }
    }

    fun setVoidPin(pin: String) {
        _uiState.update { it.copy(voidPin = pin.filter { it.isDigit() }.take(6)) }
    }

    fun confirmVoidComanda() {
        val state = _uiState.value
        val comanda = state.voidComanda ?: return
        val reason = state.voidReason.trim()
        val pin = state.voidPin.trim()
        if (reason.isBlank() || pin.isBlank()) {
            _uiState.update { it.copy(error = "Indica el motivo y el PIN") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(voidSubmitting = true, error = null) }
            when (val result = posRepository.cancelComanda(comanda.id, reason, pin, VoidComandas.quantityParam(comanda.quantity, state.voidUnits))) {
                is AppResult.Success -> {
                    printVoidedComanda(result.data, reason)
                    loadSession()
                    _uiState.update {
                        it.copy(
                            voidSubmitting = false,
                            voidComanda = null,
                            voidReason = "",
                            voidPin = "",
                            snackMessage = "Comanda anulada",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(voidSubmitting = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openComandaNoteEditor(comanda: SessionComandaSummary) {
        _uiState.update {
            it.copy(comandaNoteTarget = comanda, comandaNoteText = comanda.notes.orEmpty(), error = null)
        }
    }

    fun dismissComandaNoteEditor() {
        if (_uiState.value.comandaNoteSubmitting) return
        _uiState.update { it.copy(comandaNoteTarget = null, comandaNoteText = "") }
    }

    fun setComandaNoteText(text: String) {
        _uiState.update { it.copy(comandaNoteText = text) }
    }

    fun confirmComandaNote() {
        val comanda = _uiState.value.comandaNoteTarget ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(comandaNoteSubmitting = true, error = null) }
            when (val result = posRepository.updateComandaNotes(comanda.id, _uiState.value.comandaNoteText)) {
                is AppResult.Success -> {
                    loadSession()
                    _uiState.update {
                        it.copy(
                            comandaNoteSubmitting = false,
                            comandaNoteTarget = null,
                            comandaNoteText = "",
                            snackMessage = "Notas actualizadas",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(comandaNoteSubmitting = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun closeMesa(onSuccess: () -> Unit) {
        if (!_uiState.value.canCloseMesa) return
        viewModelScope.launch {
            _uiState.update { it.copy(closingMesa = true, error = null) }
            when (val result = mesasRepository.closeSession(sessionId)) {
                is AppResult.Success -> {
                    // Sin aviso: la pantalla se cierra y el mapa de mesas ya muestra la mesa libre (R8 paso 8).
                    _uiState.update { it.copy(closingMesa = false) }
                    onSuccess()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(closingMesa = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    /**
     * Cambia comensales y/o nota desde los chips de la cabecera (R8 paso 2). Relî la sesión: el servidor es la
     * fuente de verdad, así que si no guardó los comensales no se afirma que sí.
     */
    fun saveSessionDetails(guests: Int? = null, notes: String? = null, onDone: () -> Unit = {}) {
        val current = _uiState.value.session ?: return
        if (_uiState.value.savingSessionDetails) return
        _uiState.update { it.copy(savingSessionDetails = true, error = null) }
        viewModelScope.launch {
            when (val result = mesasRepository.updateSessionDetails(sessionId, buildSessionPatch(current, guests, notes))) {
                is AppResult.Success -> {
                    loadSession()
                    val fresh = _uiState.value.session
                    _uiState.update {
                        it.copy(
                            savingSessionDetails = false,
                            snackMessage = if (guests != null && fresh != null && fresh.guests != guests) {
                                GUESTS_NOT_SAVED_MESSAGE
                            } else {
                                it.snackMessage
                            },
                        )
                    }
                    onDone()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(savingSessionDetails = false, error = result.message)
                }
                AppResult.Loading -> _uiState.update { it.copy(savingSessionDetails = false) }
            }
        }
    }

    /**
     * Salir de la mesa. Abrir la mesa al tocarla crea la sesión antes de saber si habrá pedido: si se sale
     * sin pedir nada (sin líneas vigentes, sin total, sin carrito) se cierra con el mecanismo existente
     * (`close-empty`, sin PIN) para no dejar mesas fantasma. NUNCA con ítems: el backend también lo rechaza.
     * Falle o no el cierre, el mozo sale igual.
     */
    fun leaveMesa(onLeave: () -> Unit) {
        val state = _uiState.value
        val busy = state.sending || state.checkoutSubmitting || state.checkoutOpen || state.closingMesa
        if (!shouldAutoCloseEmptySession(state.session, state.cart.size, busy)) {
            onLeave()
            return
        }
        if (!leaveGuard.tryAcquire()) return
        viewModelScope.launch {
            try {
                withTimeoutOrNull(CLOSE_EMPTY_TIMEOUT_MS) { mesasRepository.closeEmptySession(sessionId) }
                // El mapa de mesas se entera por WebSocket; esto lo asegura si el evento tarda.
                withTimeoutOrNull(CLOSE_EMPTY_TIMEOUT_MS) { restaurantHydrators.hydrateTables(floorId = null) }
            } finally {
                leaveGuard.release()
                onLeave()
            }
        }
    }

    /** Diálogo «Stock de X» abierto desde la tarjeta del producto. */
    private val productStockPresenter = com.bendey.restaurant.core.domain.products.ProductStockPresenter(viewModelScope, productStockRepository)
    val productStock: StateFlow<com.bendey.restaurant.core.domain.products.ProductStockDialogState?> = productStockPresenter.state
    fun openProductStock(product: PosProduct) = productStockPresenter.open(product.id, product.name)
    fun dismissProductStock() = productStockPresenter.dismiss()

    private suspend fun refreshOpsControls() {
        val fresh = (opsRepository.getOpsControls(forceRefresh = true) as? AppResult.Success)?.data
        val locked = com.bendey.restaurant.core.domain.ops.OpsControlsRules.discountsLocked(fresh ?: opsRepository.peekOpsControls())
        val showStock = (fresh ?: opsRepository.peekOpsControls())?.showPosStock == true
        _uiState.update { it.copy(discountsLocked = locked, showPosStock = showStock) }
    }

    fun addManualProduct(input: ManualProductInput) {
        if (com.bendey.restaurant.core.domain.ops.OpsControlsRules.discountsLocked(opsRepository.peekOpsControls())) {
            _uiState.update { it.copy(error = "No puedes poner un precio libre. ${com.bendey.restaurant.core.domain.ops.OpsControlsCopy.LOCKED_HINT}.") }
            return
        }
        val price = input.unitPrice.replace(",", ".").trim().toDoubleOrNull()
        if (input.description.trim().isBlank() || price == null || price < 0) {
            _uiState.update { it.copy(error = "Completa descripción y precio válido") }
            return
        }
        val line = manualCartLine(input)
        _uiState.update { it.copy(cart = appendCartLine(it.cart, line), error = null) }
        cartFeedback.playAddToCart()
    }

    fun sendComanda() {
        // Bloqueo SÍNCRONO: antes de la corrutina y de cualquier comprobación asíncrona.
        if (_uiState.value.sending || !orderSubmitGuard.tryAcquire()) return
        val state = _uiState.value
        if (state.cart.isEmpty()) {
            orderSubmitGuard.release()
            _uiState.update { it.copy(error = "Agrega productos al carrito") }
            return
        }
        _uiState.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            try {
                sendCartItems(state)
            } finally {
                orderSubmitGuard.release()
            }
        }
    }

    fun printPrecuenta() {
        viewModelScope.launch {
            _uiState.update { it.copy(printingPrecuenta = true, error = null) }
            when (val result = mesasRepository.getPrecuenta(sessionId)) {
                is AppResult.Success -> {
                    val outcome = kitchenPrintService.printPrecuenta(result.data)
                    _uiState.update {
                        it.copy(
                            printingPrecuenta = false,
                            // Texto unificado (R10.4): OK / FAILED(motivo) / sin configurar / servidor inalcanzable o caído.
                            snackMessage = outcome.message,
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(printingPrecuenta = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openCheckout() {
        val state = _uiState.value
        if (state.cart.isEmpty() && state.pendingComandaRows.isEmpty()) {
            _uiState.update { it.copy(error = "No hay monto por cobrar") }
            return
        }
        viewModelScope.launch {
            val session = sessionStore.userSessionFlow.first()
            val allowDiscount = RestaurantPermissions.canApplyCheckoutDiscount(
                session?.restaurantPermissions.orEmpty(),
                session?.user?.employeeType,
            )
            val method = defaultPaymentMethodCode(state.checkoutMeta?.paymentMethods.orEmpty(), state.canOperateCash)
            val locked = com.bendey.restaurant.core.domain.ops.OpsControlsRules.discountsLocked(opsRepository.peekOpsControls())
            _uiState.update {
                it.copy(
                    checkoutOpen = true,
                    checkoutTip = com.bendey.restaurant.core.domain.tips.TipDraft(),
                    discountsLocked = locked,
                    allowCheckoutDiscount = allowDiscount && !locked,
                    checkoutDiscountMode = CheckoutDiscountMode.PERCENT,
                    checkoutDiscountValue = "0",
                    splitBillEnabled = false,
                    selectedComandaIds = emptyList(),
                    billQuantities = emptyMap(),
                    // Antes: `roundMoney(state.sessionTotal + state.cartTotal)` — el subtotal PELADO,
                    // sin pasar por `checkoutPayableTotal` (el que sí suma el RC). El total del hero
                    // del diálogo sí mostraba el RC bien (lo calcula CheckoutDialog aparte, a partir
                    // de `checkoutServiceChargeAmount`), pero el campo de pago se prellenaba corto —
                    // mismo síntoma que ya se había corregido en Pos, que sí usa
                    // `checkoutPayableTotal` acá. Se recalcula con discountMode/Value YA reseteados a
                    // 0 (no los de una venta anterior) para no arrastrar un descuento viejo.
                    // Sin la meta de cobro (métodos) aún no se sabe cuál NO es efectivo: se deja vacío y
                    // `applyCheckoutDefaults` lo llena al llegar la meta con el default correcto del rol. Antes
                    // se prellenaba "cash" y a un mozo le quedaba el efectivo por defecto.
                    checkoutPayments = if (state.checkoutMeta == null) {
                        emptyList()
                    } else {
                        listOf(
                            CheckoutPaymentDraft(
                                method = method,
                                amount = formatAmount(
                                    it.copy(
                                        checkoutDiscountMode = CheckoutDiscountMode.PERCENT,
                                        checkoutDiscountValue = "0",
                                    ).checkoutPayableTotal,
                                ),
                            ),
                        )
                    },
                    error = null,
                )
            }
            if (state.checkoutMeta == null) {
                loadCheckoutMeta()
            } else {
                applyCheckoutDefaults(state.checkoutMeta)
            }
        }
    }

    fun dismissCheckout() {
        _uiState.update { it.copy(checkoutOpen = false, error = null) }
    }

    fun setCheckoutTip(tip: com.bendey.restaurant.core.domain.tips.TipDraft) {
        _uiState.update { it.copy(checkoutTip = tip) }
        if (_uiState.value.tipStaff.isEmpty()) loadTipStaff()
    }

    private var tipStaffLoading = false

    /** Personal al que se puede dirigir la propina (solo cuando el cajero escribe una). */
    private fun loadTipStaff() {
        if (tipStaffLoading) return
        tipStaffLoading = true
        viewModelScope.launch {
            when (val r = mesasRepository.loadStaff()) {
                is AppResult.Success -> _uiState.update {
                    it.copy(tipStaff = r.data.map { s -> com.bendey.restaurant.core.ui.checkout.TipStaffChoice(s.id, s.displayName) })
                }
                else -> Unit
            }
            tipStaffLoading = false
        }
    }

    fun setCheckoutSeries(seriesId: Int, docType: String) {
        _uiState.update {
            it.copy(
                checkoutSeriesId = seriesId,
                checkoutDocType = docType,
                // Queda primera entre las de su tipo: al ir y volver de boleta a factura no hay que elegirla otra vez.
                checkoutMeta = it.checkoutMeta?.let { meta -> meta.copy(series = preferSeries(meta.series, setOf(seriesId))) },
            )
        }
        viewModelScope.launch { checkoutSeriesPreferences.remember(_uiState.value.checkoutMeta, seriesId, docType) }
    }

    fun setCheckoutContact(contactId: Int) {
        _uiState.update { it.copy(checkoutContactId = contactId) }
    }

    /** Abre el alta rápida de cliente — igual que el botón "Nuevo" en Bendey Resto Tauri. */
    fun openClientQuickAdd() {
        _uiState.update {
            it.copy(
                clientQuickAddOpen = true,
                clientQuickAddForm = ContactFormInput(),
                clientQuickAddError = null,
            )
        }
    }

    fun dismissClientQuickAdd() {
        _uiState.update { it.copy(clientQuickAddOpen = false) }
    }

    fun updateClientQuickAddForm(transform: (ContactFormInput) -> ContactFormInput) {
        _uiState.update { it.copy(clientQuickAddForm = transform(it.clientQuickAddForm)) }
    }

    /** Autocompleta razón social/dirección vía RENIEC/SUNAT — mismo flujo que Clientes. */
    fun consultClientQuickAdd() {
        val state = _uiState.value
        val form = state.clientQuickAddForm
        if (!ContactDocType.supportsConsulta(form.docType.code)) return
        val num = sanitizeDocNumber(form.docType, form.docNumber)
        val tenantRuc = state.tenantRuc.filter { it.isDigit() }
        ContactDocType.consultaError(form.docType, num, tenantRuc)?.let { msg ->
            _uiState.update { it.copy(clientQuickAddError = msg) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(clientQuickAddConsulting = true, clientQuickAddError = null) }
            when (form.docType) {
                ContactDocType.RUC, ContactDocType.EC_RUC -> when (val result = contactsRepository.consultRuc(tenantRuc, num)) {
                    is AppResult.Success -> {
                        val data = result.data
                        val razonSocial = data.razonSocial
                        if (!data.success || razonSocial.isNullOrBlank()) {
                            _uiState.update { it.copy(clientQuickAddConsulting = false, clientQuickAddError = "No se encontró el ${LabelKey.TAX_ID.text}") }
                        } else {
                            _uiState.update {
                                it.copy(
                                    clientQuickAddConsulting = false,
                                    clientQuickAddForm = it.clientQuickAddForm.copy(
                                        docNumber = num,
                                        businessName = razonSocial,
                                        address = data.direccion.orEmpty(),
                                    ),
                                )
                            }
                        }
                    }
                    is AppResult.Error -> _uiState.update {
                        it.copy(clientQuickAddConsulting = false, clientQuickAddError = result.message)
                    }
                    AppResult.Loading -> Unit
                }
                ContactDocType.DNI, ContactDocType.EC_CEDULA -> when (val result = contactsRepository.consultDni(tenantRuc, num)) {
                    is AppResult.Success -> {
                        val data = result.data
                        val nombreCompleto = data.nombreCompleto
                        if (!data.success || nombreCompleto.isNullOrBlank()) {
                            _uiState.update { it.copy(clientQuickAddConsulting = false, clientQuickAddError = if (form.docType == ContactDocType.EC_CEDULA) "No se encontró la cédula: escribe el nombre a mano" else "No se encontró el ${LabelKey.NATIONAL_ID.text}") }
                        } else {
                            _uiState.update {
                                it.copy(
                                    clientQuickAddConsulting = false,
                                    clientQuickAddForm = it.clientQuickAddForm.copy(
                                        docNumber = num,
                                        businessName = nombreCompleto,
                                        address = data.direccion?.takeIf { d -> d.isNotBlank() } ?: it.clientQuickAddForm.address,
                                    ),
                                )
                            }
                        }
                    }
                    is AppResult.Error -> _uiState.update {
                        it.copy(clientQuickAddConsulting = false, clientQuickAddError = result.message)
                    }
                    AppResult.Loading -> Unit
                }
                else -> _uiState.update { it.copy(clientQuickAddConsulting = false) }
            }
        }
    }

    /**
     * Crea el cliente y lo deja elegido en el cobro — sin recargar `checkoutMeta` (eso perdería
     * la serie/pagos que el usuario ya haya llenado); solo se agrega el contacto nuevo a la lista
     * que ya está en memoria. Mismo patrón que `onCreated` en `ClientQuickAddModal.tsx` de Tauri.
     */
    fun saveClientQuickAdd() {
        val state = _uiState.value
        val form = state.clientQuickAddForm
        if (form.businessName.trim().isEmpty() || form.docNumber.trim().isEmpty()) {
            _uiState.update { it.copy(clientQuickAddError = "Nombre y documento son obligatorios") }
            return
        }
        ecRucConfirm.warningFor(form)?.let { warning ->
            _uiState.update { it.copy(clientQuickAddError = warning) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(clientQuickAddSaving = true, clientQuickAddError = null) }
            val normalized = form.copy(docNumber = sanitizeDocNumber(form.docType, form.docNumber))
            when (val result = contactsRepository.createCustomer(normalized)) {
                is AppResult.Success -> {
                    val created = result.data
                    val brief = ContactBrief(
                        id = created.id,
                        docType = created.docType,
                        docNumber = created.docNumber,
                        businessName = created.businessName,
                        active = created.active,
                    )
                    _uiState.update {
                        it.copy(
                            clientQuickAddSaving = false,
                            clientQuickAddOpen = false,
                            checkoutContactId = created.id,
                            checkoutMeta = it.checkoutMeta?.copy(
                                contacts = it.checkoutMeta.contacts.filterNot { c -> c.id == brief.id } + brief,
                            ),
                            snackMessage = "Cliente creado",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(clientQuickAddSaving = false, clientQuickAddError = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun setCheckoutDiscountMode(mode: CheckoutDiscountMode) {
        _uiState.update { syncSinglePaymentAmount(it.copy(checkoutDiscountMode = mode)) }
    }

    fun setCheckoutDiscountValue(value: String) {
        _uiState.update { syncSinglePaymentAmount(it.copy(checkoutDiscountValue = value)) }
    }

    fun setCheckoutPayments(payments: List<CheckoutPaymentDraft>) {
        _uiState.update { it.copy(checkoutPayments = payments) }
    }

    fun setSelectedComandaIds(ids: List<Int>) {
        _uiState.update { state ->
            val next = state.copy(selectedComandaIds = ids)
            val withDiscount = if (next.splitBillEnabled && !next.allowDiscountInCheckout) {
                next.copy(checkoutDiscountValue = "0")
            } else {
                next
            }
            syncSinglePaymentAmount(withDiscount)
        }
    }

    /** Selector «− 1 de 3 +» de una línea marcada al dividir la cuenta. */
    fun setBillQuantity(comanda: SessionComandaSummary, value: Int) {
        _uiState.update { state ->
            val next = state.copy(billQuantities = SplitUnits.set(state.billQuantities, comanda, value))
            val withDiscount = if (next.splitBillEnabled && !next.allowDiscountInCheckout) next.copy(checkoutDiscountValue = "0") else next
            syncSinglePaymentAmount(withDiscount)
        }
    }

    fun setSplitBillEnabled(enabled: Boolean) {
        _uiState.update { state ->
            val next = state.copy(
                splitBillEnabled = enabled,
                selectedComandaIds = if (enabled) {
                    state.pendingComandaRows.map { it.comanda.id }
                } else {
                    emptyList()
                },
                checkoutDiscountValue = if (enabled) state.checkoutDiscountValue else "0",
                billQuantities = emptyMap(),
            )
            syncSinglePaymentAmount(next)
        }
    }

    fun confirmCheckout() {
        val state = _uiState.value
        val seriesId = state.checkoutSeriesId
        val contactId = state.checkoutContactId
        val payable = state.checkoutPayableTotal
        val paymentLines = parseCheckoutPayments(state.checkoutPayments)
        if (state.splitBillEnabled && state.selectedComandaIds.isEmpty() && state.cart.isEmpty()) {
            _uiState.update { it.copy(error = "Selecciona al menos una comanda para cobrar") }
            return
        }
        if (seriesId == null) {
            _uiState.update { it.copy(error = "Selecciona una serie") }
            return
        }
        if (contactId == null) {
            _uiState.update { it.copy(error = "Selecciona un cliente") }
            return
        }
        val series = state.checkoutMeta?.series?.firstOrNull { it.id == seriesId }
        val contact = state.checkoutMeta?.contacts?.firstOrNull { it.id == contactId }
        if (contact != null && !checkoutContactIsValid(contact, state.checkoutDocType, series?.sunatCode)) {
            _uiState.update {
                it.copy(error = "La ${LabelKey.DOC_INVOICE.text.lowercase()} requiere un cliente con ${LabelKey.TAX_ID.text}")
            }
            return
        }
        // Ecuador: factura a consumidor final solo hasta el tope del país (50 USD). Perú: siempre null.
        com.bendey.restaurant.core.domain.billing.countryBuyerError(
            state.checkoutMeta?.contacts?.firstOrNull { it.id == contactId },
            payable,
        )?.let { msg ->
            _uiState.update { it.copy(error = msg) }
            return
        }
        if (paymentLines == null) {
            _uiState.update { it.copy(error = "Revisa los montos de pago") }
            return
        }
        val paid = paymentLines.sumOf { it.amount }
        if (!paidCoversTotal(paid, payable)) {
            _uiState.update { it.copy(error = "El monto pagado debe cubrir el total") }
            return
        }
        com.bendey.restaurant.core.domain.tips.TipRules.validate(state.checkoutTip.amount)?.let { msg ->
            _uiState.update { it.copy(error = msg) }
            return
        }
        val tipInput = com.bendey.restaurant.core.domain.tips.TipRules.toInput(
            state.checkoutTip,
            paymentLines.firstOrNull()?.method ?: "cash",
        )
        // Mismo candado síncrono que "Enviar a cocina": un doble toque en "Cobrar" no puede cobrar dos veces
        // ni mezclarse con un envío en curso.
        if (!orderSubmitGuard.tryAcquire()) return
        viewModelScope.launch {
            _uiState.update { it.copy(checkoutSubmitting = true, error = null) }
            // Validar el cobro (método, permiso de efectivo, caja abierta) ANTES de enviar la comanda a
            // cocina: si falla, el pedido no debe haber salido y el diálogo conserva lo tecleado.
            val methods = state.checkoutMeta?.paymentMethods.orEmpty()
            val cashSessionId = sessionStore.cashSessionFlow.first()?.sessionId
            val precheckError = checkoutPaymentPrecheckError(
                canOperateCash = state.canOperateCash,
                methods = methods,
                bankAccounts = state.checkoutMeta?.bankAccounts.orEmpty(),
                payments = paymentLines,
                hasOpenCashSession = cashSessionId != null,
            )
            if (precheckError != null) {
                _uiState.update { it.copy(checkoutSubmitting = false, error = precheckError) }
                return@launch
            }
            val needsCashSession = requiresOpenCashSessionForCheckout(
                methods = methods,
                payments = paymentLines,
            )
            var orderComandaIds = emptyList<Int>()
            if (state.cart.isNotEmpty()) {
                val newIds = sendCartItems(state)
                if (newIds == null) {
                    _uiState.update { it.copy(checkoutSubmitting = false) }
                    return@launch
                }
                orderComandaIds = newIds
            }
            val sessionSnapshot = _uiState.value.session
            val pendingIds = partitionComandasFromSession(sessionSnapshot).pending.map { it.comanda.id }
            val idsToBill = if (state.splitBillEnabled) {
                (state.selectedComandaIds + orderComandaIds).distinct()
            } else {
                pendingIds
            }
            val closeSession = if (state.splitBillEnabled) {
                pendingIds.isNotEmpty() && pendingIds.all { idsToBill.contains(it) } &&
                    !SplitUnits.hasPartial(state.selectedPendingComandas, state.billQuantities)
            } else {
                true
            }
            val discountAmount = if (state.allowDiscountInCheckout && state.checkoutDiscountAmount > 0) {
                roundSunat(state.checkoutDiscountAmount)
            } else {
                null
            }
            when (
                val result = billingRepository.billSession(
                    sessionId = sessionId,
                    input = BillSessionInput(
                        seriesId = seriesId,
                        docType = state.checkoutDocType,
                        contactId = contactId,
                        cashSessionId = cashSessionIdForCheckout(state.canOperateCash, needsCashSession, cashSessionId),
                        closeSession = closeSession,
                        comandaIds = idsToBill,
                        comandaQuantities = if (state.splitBillEnabled) {
                            SplitUnits.payload(state.selectedPendingComandas, state.billQuantities)
                        } else {
                            emptyList()
                        },
                        discountAmount = discountAmount,
                        payments = paymentLines,
                        detailMode = if (state.saleDetailEnabled && state.consumptionMode) "consumption" else "detailed",
                        tip = tipInput,
                    ),
                )
            ) {
                is AppResult.Success -> {
                    loadSession()
                    val printNote = documentPrintNote(documentPrintService.printSaleDocument(result.data.printData))
                    val hasPrinter = documentPrintService.hasConfiguredPrinter()
                    _uiState.update {
                        it.copy(
                            checkoutSubmitting = false,
                            checkoutOpen = false,
                            checkoutSuccess = result.data,
                            checkoutSessionClosed = closeSession,
                            checkoutPrintNote = printNote,
                            receiptHasPrinter = hasPrinter,
                            cart = emptyList(),
                            splitBillEnabled = false,
                            selectedComandaIds = emptyList(),
                            billQuantities = emptyMap(),
                            // Sin aviso: el modal del comprobante ya confirma la venta (R8 paso 8). También
                            // descarta el "Comanda enviada" de la ronda que se mandó en este mismo cobro.
                            snackMessage = result.data.tipWarning,
                            checkoutTip = com.bendey.restaurant.core.domain.tips.TipDraft(),
                            // Al dividir la cuenta, el siguiente cobro es de otra persona: no hereda comprobante ni cliente.
                            checkoutSeriesId = null,
                            checkoutContactId = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    loadSession()
                    val pending = if (state.splitBillEnabled) {
                        partitionComandasFromSession(_uiState.value.session).pending.map { it.comanda.id }
                    } else {
                        emptyList()
                    }
                    _uiState.update {
                        it.copy(
                            checkoutSubmitting = false,
                            error = result.message,
                            selectedComandaIds = pending,
                            billQuantities = emptyMap(),
                        )
                    }
                }
                AppResult.Loading -> Unit
            }
        }.invokeOnCompletion { orderSubmitGuard.release() }
    }

    fun dismissCheckoutSuccess() {
        _uiState.update {
            it.copy(
                checkoutSuccess = null,
                checkoutPrintNote = null,
                receiptBusy = null,
            )
        }
    }

    fun reprintReceipt() {
        val data = _uiState.value.checkoutSuccess?.printData ?: return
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

    fun shareReceiptViaWhatsApp(context: android.content.Context) {
        val data = _uiState.value.checkoutSuccess?.printData ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(receiptBusy = "share") }
            try {
                val file = receiptPdfService.generate(data, ReceiptPdfFormat.TICKET)
                val shareResult = kotlinx.coroutines.withContext(Dispatchers.Main) {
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

    fun loadReceiptPdf(format: ReceiptPdfFormat, onReady: (File?) -> Unit) {
        val data = _uiState.value.checkoutSuccess?.printData
        if (data == null) {
            onReady(null)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = receiptPdfService.generate(data, format)
                kotlinx.coroutines.withContext(Dispatchers.Main) { onReady(file) }
            } catch (_: Exception) {
                kotlinx.coroutines.withContext(Dispatchers.Main) { onReady(null) }
            }
        }
    }

    fun openReceiptPdf(context: android.content.Context, format: ReceiptPdfFormat) {
        val data = _uiState.value.checkoutSuccess?.printData ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(receiptBusy = "pdf") }
            try {
                val file = receiptPdfService.generate(data, format)
                val shareResult = kotlinx.coroutines.withContext(Dispatchers.Main) {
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

    fun reprintComanda(order: SessionOrderSummary) {
        val session = _uiState.value.session ?: return
        if (order.comandas.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(reprintingOrderId = order.id) }
            val userName = sessionStore.userSessionFlow.first()?.user?.name
            val result = kitchenPrintService.reprintComandaRound(
                tableName = session.tableName,
                orderNumber = order.orderNumber,
                waiterName = session.waiterName ?: userName,
                comandas = order.comandas.map { it.toComandaLine() },
            )
            // Una ronda que no había salido y ahora sí: queda confirmada (la anulación depende de eso).
            if (result?.isPrinted == true) posRepository.markTableOrderPrinted(order.id)
            _uiState.update {
                it.copy(
                    reprintingOrderId = null,
                    snackMessage = result?.message,
                )
            }
        }
    }

    fun reprintAllComandas() {
        val session = _uiState.value.session ?: return
        val orders = session.orders.filter { it.comandas.isNotEmpty() }
        if (orders.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(reprintingAll = true) }
            val userName = sessionStore.userSessionFlow.first()?.user?.name
            val result = kitchenPrintService.reprintAllComandaRounds(
                tableName = session.tableName,
                waiterName = session.waiterName ?: userName,
                orders = orders.map { it.orderNumber to it.comandas.map { c -> c.toComandaLine() } },
            )
            _uiState.update {
                it.copy(
                    reprintingAll = false,
                    snackMessage = result?.message,
                )
            }
        }
    }

    fun dismissComandaPrintAlert() {
        _uiState.update { it.copy(comandaPrintAlert = null, reprintingFromAlert = false) }
    }

    fun reprintFromComandaPrintAlert() {
        val alert = _uiState.value.comandaPrintAlert ?: return
        if (!alert.canReprint || _uiState.value.reprintingFromAlert) return
        viewModelScope.launch {
            _uiState.update { it.copy(reprintingFromAlert = true) }
            val result = kitchenPrintService.reprintComandaRound(
                tableName = alert.tableName,
                orderNumber = alert.orderNumber,
                waiterName = alert.waiterName,
                comandas = alert.comandas,
            )
            // Solo se confirma como impresa una ronda que de verdad salió en papel.
            if (result?.isPrinted == true) alert.orderId?.let { posRepository.markTableOrderPrinted(it) }
            _uiState.update {
                if (result?.isPrinted == true) {
                    it.copy(
                        comandaPrintAlert = null,
                        reprintingFromAlert = false,
                        snackMessage = "Comanda #${alert.orderNumber} reimpresa",
                    )
                } else {
                    // El diálogo sigue abierto: un snack quedaría detrás de él.
                    it.copy(
                        reprintingFromAlert = false,
                        comandaPrintAlert = alert.copy(
                            message = result?.message ?: alert.message,
                        ),
                    )
                }
            }
        }
    }

    fun consumeSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun loadCheckoutMeta() {
        viewModelScope.launch {
            _uiState.update { it.copy(checkoutMetaLoading = true) }
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            if (branchId == null) {
                _uiState.update {
                    it.copy(checkoutMetaLoading = false, error = "Selecciona una sucursal")
                }
                return@launch
            }
            when (val result = checkoutSeriesPreferences.applyTo(billingRepository.loadCheckoutMeta(branchId))) {
                is AppResult.Success -> {
                    applyCheckoutDefaults(result.data)
                    _uiState.update { it.copy(checkoutMetaLoading = false, checkoutMeta = result.data) }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(checkoutMetaLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
            loadBranchCheckoutConfigs(branchId)
        }
    }

    fun setConsumptionMode(enabled: Boolean) {
        _uiState.update { it.copy(consumptionMode = enabled) }
    }

    private fun applyCheckoutDefaults(meta: CheckoutMeta?) {
        if (meta == null) return
        val filteredSeries = filterRestaurantCheckoutSeries(meta.series, meta.sunatEnabled)
        val defaultSeries = pickDefaultNotaVentaSeries(filteredSeries)
        val defaultContact = pickVariosContactId(meta.contacts)
        val defaultMethod = defaultPaymentMethodCode(meta.paymentMethods, _uiState.value.canOperateCash)
        _uiState.update { state ->
            val opening = openingSeries(filteredSeries, state.checkoutSeriesId, defaultSeries)
            state.copy(
                checkoutSeriesId = opening?.id,
                checkoutDocType = opening?.docType ?: state.checkoutDocType,
                checkoutContactId = state.checkoutContactId ?: defaultContact,
                checkoutPayments = if (state.checkoutPayments.isEmpty()) {
                    listOf(
                        CheckoutPaymentDraft(
                            method = defaultMethod,
                            amount = formatAmount(state.checkoutPayableTotal),
                        ),
                    )
                } else {
                    state.checkoutPayments
                },
            )
        }
    }

    private fun syncSinglePaymentAmount(state: MesaUiState): MesaUiState {
        if (state.checkoutPayments.size != 1) return state
        return state.copy(
            checkoutPayments = listOf(
                state.checkoutPayments.first().copy(
                    amount = formatAmount(state.checkoutPayableTotal),
                ),
            ),
        )
    }

    private suspend fun sendCartItems(state: MesaUiState): List<Int>? {
        val userName = sessionStore.userSessionFlow.first()?.user?.name
        // Los productos manuales llevan la marca de quién los agregó (en la nota del ítem), puesta aquí
        // para que el mozo no pueda quitarla editando el carrito.
        val items = stampManualLines(state.cart, userName).map { it.toOrderItemInput() }
        // UNA key por intento de carrito: si el envío se repite (timeout, reintento) el servidor devuelve la
        // misma ronda en vez de crear otra y duplicar platos en cocina.
        val idempotencyKey = idempotencyKeys.keyFor(cartSignature(state.cart))
        return when (val result = posRepository.addOrder(sessionId, items, idempotencyKey)) {
            is AppResult.Success -> {
                idempotencyKeys.onSuccess()
                val order = result.data
                val session = state.session
                val waiterName = session?.waiterName ?: userName
                val outcome = kitchenPrintService.printComandaRoundOutcome(
                    tableName = session?.tableName,
                    orderNumber = order.orderNumber,
                    waiterName = waiterName,
                    comandas = order.comandas,
                )
                val feedback = comandaPrintFeedback(
                    outcome,
                    order.orderNumber,
                    itemCount = order.comandas.sumOf { it.quantity.toInt() },
                )
                // Solo se confirma como impresa una ronda que de verdad salió en papel. Sin esta marca,
                // al anular una de sus líneas el sistema la cree «no impresa» y no sale la comanda de
                // anulación, ni en este equipo ni en la PC servidor de impresión.
                if (feedback.markPrinted) posRepository.markTableOrderPrinted(order.orderId)
                loadSession()
                _uiState.update {
                    it.copy(
                        cart = emptyList(),
                        snackMessage = feedback.snack ?: it.snackMessage,
                        comandaPrintAlert = feedback.alert?.let { message ->
                            ComandaPrintAlert(
                                message = message,
                                canReprint = feedback.canReprint,
                                tableName = session?.tableName,
                                orderNumber = order.orderNumber,
                                waiterName = waiterName,
                                comandas = order.comandas,
                                orderId = order.orderId,
                            )
                        },
                    )
                }
                order.comandas.map { it.id }
            }
            is AppResult.Error -> {
                _uiState.update { it.copy(error = result.message, sending = false) }
                null
            }
            AppResult.Loading -> null
        }.also {
            _uiState.update { state -> state.copy(sending = false) }
        }
    }

    private suspend fun loadSession() {
        // Vía RestaurantHydrators (único módulo HTTP de Recovery) — también hidrata sessionsStore
        // compartido, de modo que otras pantallas/handlers WS vean el mismo estado.
        val detail = restaurantHydrators.hydrateSession(sessionId)
        if (detail != null) {
            _uiState.update { it.copy(session = detail) }
        } else {
            _uiState.update { it.copy(error = "No se pudo cargar la sesión") }
        }
    }

    private suspend fun loadCatalog() {
        when (val categoriesResult = posRepository.loadCategories()) {
            is AppResult.Success -> _uiState.update { it.copy(categories = categoriesResult.data) }
            is AppResult.Error -> _uiState.update { it.copy(error = categoriesResult.message) }
            AppResult.Loading -> Unit
        }
        loadProducts()
    }

    private suspend fun loadProducts(reset: Boolean = true) {
        val snapshot = _uiState.value
        val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
        val query = snapshot.searchQuery.trim()
        val categoryId = snapshot.selectedCategoryId
        if (!reset) {
            if (snapshot.productsLoadingMore || !snapshot.hasMoreProducts) return
            _uiState.update { it.copy(productsLoadingMore = true) }
        }
        val page = if (reset) 1 else snapshot.productsPage + 1
        when (val result = posRepository.loadProducts(
            query = query,
            categoryId = categoryId,
            page = page,
            branchId = branchId,
            catalogOnly = true,
        )) {
            is AppResult.Success -> {
                val (newProducts, total) = result.data
                _uiState.update { current ->
                    if (current.searchQuery.trim() != query || current.selectedCategoryId != categoryId) {
                        current.copy(productsLoadingMore = false)
                    } else {
                        current.copy(
                            productsLoadingMore = false,
                            products = if (reset) newProducts else current.products + newProducts,
                            productsTotal = total,
                            productsPage = page,
                        )
                    }
                }
            }
            is AppResult.Error -> _uiState.update {
                it.copy(productsLoadingMore = false, error = result.message)
            }
            AppResult.Loading -> Unit
        }
    }

    private fun formatAmount(value: Double): String {
        val rounded = roundMoney(value)
        return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
    }

    private companion object {
        /** Cerrar una mesa vacía al salir no debe retener al mozo si la red va lenta. */
        const val CLOSE_EMPTY_TIMEOUT_MS = 4_000L

        /** Pausa tras la última letra antes de buscar. */
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}

/** Nota del comprobante tras el cobro: null = no se intentó imprimir (impresión automática apagada). */
private fun documentPrintNote(result: PrintOutcome?): String? = result?.message
