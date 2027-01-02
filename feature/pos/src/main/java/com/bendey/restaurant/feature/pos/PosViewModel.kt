package com.bendey.restaurant.feature.pos

import com.bendey.restaurant.core.domain.billing.preferSeries
import com.bendey.restaurant.core.domain.billing.openingSeries
import com.bendey.restaurant.core.data.billing.CheckoutSeriesPreferences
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
import com.bendey.restaurant.core.domain.billing.BillQuickSaleInput
import com.bendey.restaurant.core.domain.billing.BillSessionInput
import com.bendey.restaurant.core.domain.billing.BillSessionResult
import com.bendey.restaurant.core.domain.billing.BillingRepository
import com.bendey.restaurant.core.domain.billing.CheckoutDiscountMode
import com.bendey.restaurant.core.domain.billing.CheckoutMeta
import com.bendey.restaurant.core.domain.billing.CheckoutPaymentDraft
import com.bendey.restaurant.core.domain.billing.VoidComandas
import com.bendey.restaurant.core.domain.billing.VoidedComanda
import com.bendey.restaurant.core.domain.billing.CheckoutBase
import com.bendey.restaurant.core.domain.billing.calcCheckoutDiscountAmount
import com.bendey.restaurant.core.domain.billing.cartLineTotals
import com.bendey.restaurant.core.domain.billing.checkoutBase
import com.bendey.restaurant.core.domain.billing.isComandaBillable
import com.bendey.restaurant.core.domain.billing.calcPayableTotalWithServiceCharge
import com.bendey.restaurant.core.domain.billing.calcServiceChargePreview
import com.bendey.restaurant.core.domain.billing.partitionComandasFromSession
import com.bendey.restaurant.core.domain.billing.TaxConfig
import com.bendey.restaurant.core.domain.billing.resolveTaxRatePercent
import com.bendey.restaurant.core.domain.billing.roundSunat
import com.bendey.restaurant.core.domain.pos.ComboConfigureState
import com.bendey.restaurant.core.domain.pos.ProductConfigureState
import com.bendey.restaurant.core.domain.catalog.ComboFormInput
import com.bendey.restaurant.core.domain.catalog.CombosRepository
import com.bendey.restaurant.core.domain.catalog.ModifierGroup
import com.bendey.restaurant.core.domain.catalog.ModifiersRepository
import com.bendey.restaurant.core.domain.catalog.PreparationAreaItem
import com.bendey.restaurant.core.domain.catalog.PreparationAreasRepository
import com.bendey.restaurant.core.domain.billing.BILLING_NOT_ENABLED_MESSAGE
import com.bendey.restaurant.core.domain.billing.checkoutContactIsValid
import com.bendey.restaurant.core.domain.billing.filterRestaurantCheckoutSeries
import com.bendey.restaurant.core.domain.billing.isElectronicBillingSunatCode
import com.bendey.restaurant.core.domain.billing.paidCoversTotal
import com.bendey.restaurant.core.domain.subscription.BILLING_MODULE_KEY
import com.bendey.restaurant.core.domain.subscription.hasModule
import com.bendey.restaurant.core.domain.catalog.SettingsRepository
import com.bendey.restaurant.core.domain.billing.ContactBrief
import com.bendey.restaurant.core.domain.contacts.ContactDocType
import com.bendey.restaurant.core.domain.contacts.ContactFormInput
import com.bendey.restaurant.core.domain.contacts.ContactsRepository
import com.bendey.restaurant.core.domain.contacts.EcRucConfirm
import com.bendey.restaurant.core.domain.contacts.sanitizeDocNumber
import com.bendey.restaurant.core.domain.pos.comboComponentModifiersList
import com.bendey.restaurant.core.domain.pos.loadComboComponentMetadata
import com.bendey.restaurant.core.domain.pos.resolveComboComponentProductNames
import com.bendey.restaurant.core.domain.pos.selectedComboProductIds
import com.bendey.restaurant.core.domain.pos.buildComboConfigJson
import com.bendey.restaurant.core.domain.pos.buildComboConfigureKey
import com.bendey.restaurant.core.domain.pos.buildConfigureKey
import com.bendey.restaurant.core.domain.pos.calcUnitPriceWithModifiers
import com.bendey.restaurant.core.domain.pos.CartModifierEntry
import com.bendey.restaurant.core.domain.pos.ComboCartConfig
import com.bendey.restaurant.core.domain.pos.ComboSlotSelection
import com.bendey.restaurant.core.domain.pos.comboNeedsConfiguration
import com.bendey.restaurant.core.domain.pos.decrementCartLine
import com.bendey.restaurant.core.domain.pos.getProductExtraGroups
import com.bendey.restaurant.core.domain.pos.manualCartLine
import com.bendey.restaurant.core.domain.pos.ManualProductInput
import com.bendey.restaurant.core.domain.pos.modifiersToJson
import com.bendey.restaurant.core.domain.pos.modifierSummaryText
import com.bendey.restaurant.core.domain.pos.PosCatalogTab
import com.bendey.restaurant.core.domain.pos.PosComboItem
import com.bendey.restaurant.core.domain.pos.productNeedsConfiguration
import com.bendey.restaurant.core.domain.pos.setOptionQuantity
import com.bendey.restaurant.core.domain.pos.updateCartLineNotes
import com.bendey.restaurant.core.domain.pos.updateCartLineUnitPrice
import com.bendey.restaurant.core.domain.catalog.ProductPresentation
import com.bendey.restaurant.core.domain.pos.appendCartLine
import com.bendey.restaurant.core.domain.pos.selectPresentation
import com.bendey.restaurant.core.domain.pos.toggleExtraSelection
import com.bendey.restaurant.core.domain.pos.setSlotOptionQuantity
import com.bendey.restaurant.core.domain.pos.toggleSlotOption
import com.bendey.restaurant.core.domain.pos.toOrderItemInput
import com.bendey.restaurant.core.domain.pos.validateModifierSelection
import com.bendey.restaurant.core.domain.pos.validateSlotSelections
import com.bendey.restaurant.core.domain.pos.validateComboComponentModifiers
import com.bendey.restaurant.core.domain.catalog.ProductImageRepository
import com.bendey.restaurant.core.domain.products.ProductsRepository
import com.bendey.restaurant.core.domain.products.toFormInput
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.permission.RestaurantPermissions
import com.bendey.restaurant.core.domain.restaurant.DeliveryDriverBrief
import com.bendey.restaurant.core.domain.catalog.DeliveryRepository
import com.bendey.restaurant.core.domain.delivery.CashTenderedCheck
import com.bendey.restaurant.core.domain.delivery.DeliverySettings
import com.bendey.restaurant.core.domain.delivery.SessionPayment
import com.bendey.restaurant.core.domain.delivery.blocksSaving
import com.bendey.restaurant.core.domain.delivery.cashTenderedMessage
import com.bendey.restaurant.core.domain.delivery.checkCashTenderedAgainstSaved
import com.bendey.restaurant.core.domain.delivery.deliveryFeeFieldText
import com.bendey.restaurant.core.domain.delivery.showsPosPaymentForm
import com.bendey.restaurant.core.domain.restaurant.MesasRepository
import com.bendey.restaurant.core.domain.restaurant.OpenOrderSummary
import com.bendey.restaurant.core.domain.restaurant.OrderItemInput
import com.bendey.restaurant.core.domain.restaurant.PosCartLine
import com.bendey.restaurant.core.domain.restaurant.PosProduct
import com.bendey.restaurant.core.domain.restaurant.PosRepository
import com.bendey.restaurant.core.domain.restaurant.PosSessionInput
import com.bendey.restaurant.core.domain.restaurant.ProductCategory
import com.bendey.restaurant.core.domain.restaurant.SessionComandaSummary
import com.bendey.restaurant.core.domain.restaurant.SessionOrderSummary
import com.bendey.restaurant.core.domain.restaurant.toComandaLine
import com.bendey.restaurant.core.domain.session.UserSessionStore
import com.bendey.restaurant.core.realtime.UiPresence
import com.bendey.restaurant.core.realtime.recovery.RestaurantHydrators
import com.bendey.restaurant.core.realtime.store.OrdersStore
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
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.round

/** Paridad web: quick_sale, takeaway, delivery */
enum class PosOrderType(val apiValue: String, val label: String) {
    QUICK_SALE("quick_sale", "Directa"),
    TAKEAWAY("takeaway", "Llevar"),
    DELIVERY("delivery", "Delivery"),
}

enum class PosOrderDetailsModal {
    TAKEAWAY,
    DELIVERY,
}

data class PosOrderDetails(
    val customerName: String = "",
    val customerPhone: String = "",
    val orderNotes: String = "",
    val deliveryAddress: String = "",
    val deliveryReference: String = "",
    val deliveryDriverId: Int? = null,
    val estimatedMinutes: String = "30",
    /** D2b: "Pago: Efectivo contra entrega" (false = Sin definir). Solo aplica a pedidos de delivery con `cod_enabled`. */
    val paymentCod: Boolean = false,
    /** D2b: "El cliente paga con (S/)" tal como se escribe; vacío = paga justo. */
    val cashTendered: String = "",
)

sealed class PosVoidTarget {
    data class PendingOrder(val order: OpenOrderSummary) : PosVoidTarget()
    data class Comanda(val comanda: SessionComandaSummary) : PosVoidTarget()
}

data class PosUiState(
    val loading: Boolean = false,
    val sending: Boolean = false,
    val savingDraft: Boolean = false,
    val products: List<PosProduct> = emptyList(),
    val productsTotal: Int = 0,
    val productsPage: Int = 1,
    val productsLoadingMore: Boolean = false,
    val categories: List<ProductCategory> = emptyList(),
    /** Alta rápida de producto abierta (null = cerrada). */
    val quickCreate: com.bendey.restaurant.core.ui.pos.ProductQuickCreateState? = null,
    /** Puede crear productos desde el catálogo (permiso de administración). */
    val canCreateProduct: Boolean = false,
    val selectedCategoryId: Int? = null,
    val searchQuery: String = "",
    val preparationAreaFilter: Int? = null,
    val preparationAreas: List<PreparationAreaItem> = emptyList(),
    val catalogTab: PosCatalogTab = PosCatalogTab.PRODUCTS,
    val combos: List<PosComboItem> = emptyList(),
    val productConfigure: ProductConfigureState? = null,
    val comboConfigure: ComboConfigureState? = null,
    val cart: List<PosCartLine> = emptyList(),
    val orderType: PosOrderType = PosOrderType.QUICK_SALE,
    val orderDetails: PosOrderDetails = PosOrderDetails(),
    val orderDetailsModal: PosOrderDetailsModal? = null,
    val activeSessionId: Int? = null,
    val orderCode: String? = null,
    val sessionTotal: Double = 0.0,
    val sessionOrders: List<SessionOrderSummary> = emptyList(),
    val pendingOrders: List<OpenOrderSummary> = emptyList(),
    val pendingOrdersOpen: Boolean = false,
    val deliveryDrivers: List<DeliveryDriverBrief> = emptyList(),
    /** Ajustes de delivery (D2.0), solo para la VISTA PREVIA de la tarifa: el servidor es quien la cobra. */
    val deliverySettings: DeliverySettings? = null,
    val deliveryDriversLoading: Boolean = false,
    /** D2b: pago que el servidor tiene registrado en la sesión activa (null = ninguno). */
    val sessionPayment: SessionPayment? = null,
    val reprintingOrderId: Int? = null,
    val reprintingAll: Boolean = false,
    val voidTarget: PosVoidTarget? = null,
    val voidReason: String = "",
    val voidPin: String = "",
    /** Unidades a anular cuando el objetivo es una línea con varias (1…N); 1 por defecto. */
    val voidUnits: Int = 1,
    val voidSubmitting: Boolean = false,
    /** Texto del servidor (cuántos platos) cuando anular exige confirmar «Anular igual». */
    val servedItemsPrompt: String? = null,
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
    val checkoutPrintNote: String? = null,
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
    val error: String? = null,
    val snackMessage: String? = null,
    /** Pedido enviado a cocina cuya comanda no salió en papel; el mozo debe enterarse y poder reimprimir. */
    val comandaPrintAlert: ComandaPrintAlert? = null,
    val reprintingFromAlert: Boolean = false,
    val printingPrecuenta: Boolean = false,
    val comandaNoteTarget: SessionComandaSummary? = null,
    val comandaNoteText: String = "",
    val comandaNoteSubmitting: Boolean = false,
    val canChargeOrders: Boolean = false,
    val canAnularComanda: Boolean = false,
    val canOperateCash: Boolean = false,
    val billingModuleEnabled: Boolean = false,
    /** Alta rápida de cliente sin salir del cobro — ver [ClientQuickAddDialog]. */
    val clientQuickAddOpen: Boolean = false,
    val clientQuickAddForm: ContactFormInput = ContactFormInput(),
    val clientQuickAddSaving: Boolean = false,
    val clientQuickAddConsulting: Boolean = false,
    val clientQuickAddError: String? = null,
    val tenantRuc: String = "",
) {
    val isDirectSale: Boolean get() = orderType == PosOrderType.QUICK_SALE
    val isRestaurantOrder: Boolean get() = !isDirectSale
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

    /**
     * Tarifa de delivery (D2.0) que YA está en la sesión: el backend la agrega como una línea más ("Servicio de
     * delivery", código DELIVERY) y `sessionTotal` ya la incluye. Solo cuenta la línea vigente (no anulada ni cobrada).
     */
    val deliveryFeeInSession: Double
        get() = roundMoney(
            sessionOrders.sumOf { order ->
                order.comandas
                    .filter { it.isDeliveryFee && it.cancelledAt == null && it.billedSaleId == null }
                    .sumOf { it.unitPrice * it.quantity }
            },
        )

    /**
     * Vista previa: pedido delivery todavía SIN sesión y con la tarifa encendida en Ajustes. Al crear la sesión el
     * servidor agrega la línea y su total manda al cobrar; esto solo evita mostrar un total corto antes.
     */
    val deliveryFeePreview: Double
        get() {
            val s = deliverySettings ?: return 0.0
            return if (orderType == PosOrderType.DELIVERY && activeSessionId == null && cart.isNotEmpty() && s.feeEnabled && s.deliveryFee > 0.0) {
                roundMoney(s.deliveryFee)
            } else {
                0.0
            }
        }

    /** D2b: el selector "Pago" solo existe en pedidos de delivery con `cod_enabled` (o con pago ya registrado). */
    val showPaymentForm: Boolean
        get() = showsPosPaymentForm(orderType == PosOrderType.DELIVERY, deliverySettings, sessionPayment)

    /** D2b: revisa "El cliente paga con (S/)" contra el total que se ve (sesión + carrito + tarifa). */
    val cashTenderedCheck: CashTenderedCheck
        get() = checkCashTenderedAgainstSaved(orderDetails.cashTendered, checkoutRawTotal, sessionPayment)

    /** D2b: aviso que bloquea guardar/enviar (monto ilegible o menor al total); null si todo está bien o no aplica. */
    val paymentBlockingMessage: String?
        get() = if (showPaymentForm && orderDetails.paymentCod && cashTenderedCheck.blocksSaving) {
            cashTenderedMessage(cashTenderedCheck)
        } else {
            null
        }

    /** Tarifa que se muestra como "Servicio de delivery S/ X": la de la sesión o, si aún no hay sesión, la vista previa. */
    val deliveryFeeShown: Double get() = if (deliveryFeeInSession > 0.0) deliveryFeeInSession else deliveryFeePreview

    /** "Ya en cocina": la línea de tarifa NO es un plato, no se manda ni se reimprime en cocina. */
    val kitchenOrders: List<SessionOrderSummary>
        get() = sessionOrders
            .map { o -> o.copy(comandas = o.comandas.filterNot { it.isDeliveryFee }) }
            .filter { it.comandas.isNotEmpty() }

    private val checkoutBase: CheckoutBase
        get() = checkoutBase(
            cart = cart,
            comandas = sessionOrders.flatMap { it.comandas }.filter { it.isComandaBillable() },
            sessionTotal = sessionTotal,
            taxConfig = taxConfig,
        )

    val checkoutRawTotal: Double get() = roundSunat(checkoutBase.total + deliveryFeePreview)
    val canClearCart: Boolean get() = cart.isNotEmpty() && kitchenOrders.isEmpty()
    val hasSentComandas: Boolean get() = kitchenOrders.isNotEmpty()
    val pendingOrdersCount: Int get() = pendingOrders.size

    private val discountNumeric: Double
        get() = checkoutDiscountValue.replace(',', '.').trim().toDoubleOrNull() ?: 0.0

    val checkoutDiscountAmount: Double
        get() = calcCheckoutDiscountAmount(checkoutRawTotal, checkoutDiscountMode, discountNumeric, deliveryFeeShown)

    /**
     * Única fuente de verdad del RC en el ViewModel — antes SOLO existía como un `remember` local
     * en PosScreen (para pintar la línea "RC 5%"), mientras este estado seguía sin saberlo. Con
     * eso, `checkoutPayableTotal` (usado para precargar el monto de pago y para validar antes de
     * cobrar) nunca incluía el RC: el cajero veía el total correcto en el hero del diálogo pero el
     * campo de pago se prellenaba corto, y tenía que sumar el RC a mano — el síntoma reportado.
     */
    val checkoutServiceChargeAmount: Double
        get() = calcServiceChargePreview(
            total = (checkoutRawTotal - deliveryFeeShown).coerceAtLeast(0.0),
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
            nonDiscountableAmount = deliveryFeeShown,
            subtotalRatio = checkoutBase.subtotalRatio,
        )

    val canCheckout: Boolean get() = canChargeOrders && checkoutRawTotal > 0 && !checkoutSubmitting && !sending
    val hasMoreProducts: Boolean get() = products.size < productsTotal
}

private fun roundMoney(value: Double): Double = round(value * 100.0) / 100.0

@HiltViewModel
class PosViewModel @Inject constructor(
    private val posRepository: PosRepository,
    private val mesasRepository: MesasRepository,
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
    private val modifiersRepository: ModifiersRepository,
    private val preparationAreasRepository: PreparationAreasRepository,
    private val combosRepository: CombosRepository,
    private val settingsRepository: SettingsRepository,
    private val restaurantHydrators: RestaurantHydrators,
    private val ordersStore: OrdersStore,
    private val contactsRepository: ContactsRepository,
    private val deliveryRepository: DeliveryRepository,
    private val opsRepository: com.bendey.restaurant.core.domain.ops.OpsRepository,
    productStockRepository: com.bendey.restaurant.core.domain.products.ProductStockRepository,
) : ViewModel() {

    val assetsBaseUrl: String?
        get() = productImageRepository.tenantAssetsBaseUrl()

    private val paymentSyncer = SessionPaymentSyncer(deliveryRepository)

    private val ecRucConfirm = EcRucConfirm()
    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    /** Carga del catálogo en curso (búsqueda/categoría/área): una nueva cancela la anterior. */
    private var productsJob: Job? = null

    init {
        UiPresence.posOrders = true
        refreshCatalog()
        warmCheckoutMeta()
        loadPendingOrders()
        viewModelScope.launch {
            ordersStore.state.collect { snapshot ->
                val orders = snapshot.ids.mapNotNull { snapshot.entities[it] }
                _uiState.update { it.copy(pendingOrders = orders) }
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
                        billingModuleEnabled = hasModule(session?.modules.orEmpty(), BILLING_MODULE_KEY),
                    )
                }
            }
        }
        viewModelScope.launch {
            sessionStore.tenantFlow.collect { tenant ->
                _uiState.update { it.copy(tenantRuc = tenant?.ruc.orEmpty()) }
            }
        }
        // Control de descuentos: se vuelve a consultar al iniciar sesión (cambia el usuario o el token).
        viewModelScope.launch {
            sessionStore.userSessionFlow.map { it?.token }.distinctUntilChanged().collect { token ->
                if (token != null) refreshOpsControls()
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

    override fun onCleared() {
        UiPresence.posOrders = false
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

    fun refreshCatalog() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            when (val areasResult = preparationAreasRepository.listPreparationAreas(activeOnly = true)) {
                is AppResult.Success -> _uiState.update { it.copy(preparationAreas = areasResult.data) }
                else -> Unit
            }
            when (val categoriesResult = posRepository.loadCategories()) {
                is AppResult.Error -> _uiState.update {
                    it.copy(loading = false, error = categoriesResult.message)
                }
                is AppResult.Success -> {
                    _uiState.update { it.copy(categories = categoriesResult.data) }
                    loadProducts(branchId = branchId)
                }
                AppResult.Loading -> Unit
            }
            // El catálogo incluye combos: sin esto, "actualizar" no traía combos nuevos.
            loadCombos()
        }
    }

    fun loadPendingOrders() {
        viewModelScope.launch { restaurantHydrators.hydrateOpenOrders() }
    }

    fun openPendingOrdersSheet() {
        loadPendingOrders()
        _uiState.update { it.copy(pendingOrdersOpen = true) }
    }

    fun dismissPendingOrdersSheet() {
        _uiState.update { it.copy(pendingOrdersOpen = false) }
    }

    fun resumePendingOrder(orderId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, pendingOrdersOpen = false) }
            loadSession(orderId)
            _uiState.update { it.copy(loading = false) }
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        reloadProducts(debounceMs = if (query.isBlank()) 0L else SEARCH_DEBOUNCE_MS)
    }

    fun selectCategory(categoryId: Int?) {
        _uiState.update { it.copy(selectedCategoryId = categoryId) }
        reloadProducts()
    }

    fun setPreparationAreaFilter(areaId: Int?) {
        _uiState.update { it.copy(preparationAreaFilter = areaId) }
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
            loadProducts(branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id)
        }
    }

    fun loadMoreProducts() {
        val state = _uiState.value
        if (state.productsLoadingMore || !state.hasMoreProducts) return
        viewModelScope.launch {
            loadProducts(branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id, reset = false)
        }
    }

    fun setOrderType(type: PosOrderType) {
        val state = _uiState.value
        if (state.activeSessionId != null && state.orderType != type) {
            resetSessionState(
                newType = type,
                snack = "Se inició un pedido nuevo",
            )
            return
        }
        _uiState.update {
            it.copy(
                orderType = type,
                orderDetailsModal = if (type == PosOrderType.QUICK_SALE) null else it.orderDetailsModal,
            )
        }
        if (type == PosOrderType.DELIVERY) {
            loadDeliveryDriversIfNeeded()
            loadDeliverySettings()
        }
    }

    fun openOrderDetailsModal() {
        val modal = when (_uiState.value.orderType) {
            PosOrderType.TAKEAWAY -> PosOrderDetailsModal.TAKEAWAY
            PosOrderType.DELIVERY -> PosOrderDetailsModal.DELIVERY
            PosOrderType.QUICK_SALE -> return
        }
        if (modal == PosOrderDetailsModal.DELIVERY) {
            loadDeliveryDriversIfNeeded()
            loadDeliverySettings()
        }
        _uiState.update { it.copy(orderDetailsModal = modal) }
    }

    fun dismissOrderDetailsModal() {
        _uiState.update { it.copy(orderDetailsModal = null) }
    }

    fun setOrderDetails(details: PosOrderDetails) {
        _uiState.update { it.copy(orderDetails = details) }
    }

    fun confirmOrderDetails() {
        val state = _uiState.value
        if (state.orderType == PosOrderType.DELIVERY && state.orderDetails.deliveryAddress.isBlank()) {
            _uiState.update { it.copy(error = "Ingresa la dirección de delivery") }
            return
        }
        // D2b: un monto que no cubre el total no se guarda; el aviso ya se ve bajo el campo.
        state.paymentBlockingMessage?.let { msg ->
            _uiState.update { it.copy(error = msg) }
            return
        }
        _uiState.update { it.copy(orderDetailsModal = null, error = null) }
        viewModelScope.launch {
            state.activeSessionId?.let { sessionId ->
                posRepository.updatePosSession(sessionId, buildSessionInput(state))
                syncSessionPayment(sessionId, state)
            }
        }
    }

    fun setCatalogTab(tab: PosCatalogTab) {
        if (_uiState.value.catalogTab == tab) return
        _uiState.update { it.copy(catalogTab = tab, searchQuery = "") }
        productsJob?.cancel()
        viewModelScope.launch {
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            if (tab == PosCatalogTab.PRODUCTS) {
                loadProducts(branchId = branchId)
            }
            // Recargar siempre al entrar a Combos: antes solo cargaba si la lista estaba vacía,
            // por lo que un combo nuevo (o reactivado) no aparecía hasta reiniciar la app.
            if (tab == PosCatalogTab.COMBOS) {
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

    // ── Alta rápida de producto desde el catálogo (permiso de administración, igual que en escritorio) ──

    fun openQuickCreateProduct(initialName: String = "") {
        if (!_uiState.value.canCreateProduct) return
        _uiState.update { it.copy(quickCreate = com.bendey.restaurant.core.ui.pos.ProductQuickCreateState(initialName = initialName)) }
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
        if (productNeedsConfiguration(product)) {
            openProductConfigure(product)
        } else {
            addSimpleProduct(product)
        }
    }

    fun onComboClick(combo: PosComboItem) {
        if (comboNeedsConfiguration(combo)) {
            openComboConfigure(combo)
        } else {
            viewModelScope.launch { resolveAndAddCombo(combo, ComboCartConfig()) }
        }
    }

    private fun openProductConfigure(product: PosProduct) {
        _uiState.update {
            it.copy(productConfigure = ProductConfigureState(product = product), error = null)
        }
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
                        ?.let { selectPresentation(emptyList(), it) }
                        ?: emptyList()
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

    fun dismissProductConfigure() {
        _uiState.update { it.copy(productConfigure = null) }
    }

    fun updateProductConfigureNote(note: String) {
        _uiState.update { state ->
            state.copy(productConfigure = state.productConfigure?.copy(kitchenNote = note, error = null))
        }
    }

    fun selectProductPresentation(presentation: ProductPresentation) {
        _uiState.update { state ->
            val cfg = state.productConfigure ?: return@update state
            state.copy(
                productConfigure = cfg.copy(
                    selected = selectPresentation(cfg.selected, presentation),
                    error = null,
                ),
            )
        }
    }

    fun toggleProductExtra(group: ModifierGroup, optionId: Int) {
        _uiState.update { state ->
            val cfg = state.productConfigure ?: return@update state
            state.copy(
                productConfigure = cfg.copy(
                    selected = toggleExtraSelection(cfg.selected, group, optionId),
                    error = null,
                ),
            )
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

    fun updateCartLineNotes(cartKey: String, notes: String) {
        _uiState.update { it.copy(cart = updateCartLineNotes(it.cart, cartKey, notes)) }
    }

    fun updateCartLineUnitPrice(cartKey: String, rawPrice: String) {
        _uiState.update { it.copy(cart = updateCartLineUnitPrice(it.cart, cartKey, rawPrice)) }
    }

    fun confirmProductConfigure() {
        val cfg = _uiState.value.productConfigure ?: return
        val product = cfg.product
        val validation = validateModifierSelection(cfg.presentations, cfg.extraGroups, cfg.selected, product)
        if (validation != null) {
            _uiState.update { it.copy(productConfigure = cfg.copy(error = validation)) }
            return
        }
        val unitPrice = calcUnitPriceWithModifiers(product.salePrice, cfg.selected)
        val modifiersJson = modifiersToJson(cfg.selected).takeIf { it.isNotBlank() }
        val cartKey = buildConfigureKey(cfg.selected, cfg.kitchenNote)
        val line = PosCartLine(
            cartKey = cartKey,
            product = product,
            quantity = 1,
            notes = cfg.kitchenNote,
            unitPrice = unitPrice,
            modifiersJson = modifiersJson,
            subtitle = modifierSummaryText(cfg.selected).takeIf { it.isNotBlank() },
        )
        cartFeedback.playAddToCart()
        _uiState.update {
            it.copy(
                cart = appendCartLine(it.cart, line),
                productConfigure = null,
            )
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

    fun dismissComboConfigure() {
        _uiState.update { it.copy(comboConfigure = null) }
    }

    fun updateComboConfigureNote(note: String) {
        _uiState.update { state ->
            state.copy(comboConfigure = state.comboConfigure?.copy(kitchenNote = note, error = null))
        }
    }

    fun toggleComboSlot(slot: com.bendey.restaurant.core.domain.catalog.ComboSlot, optionId: Int) {
        _uiState.update { state ->
            val cfg = state.comboConfigure ?: return@update state
            val selections = toggleSlotOption(cfg.selections, slot, optionId)
            state.copy(comboConfigure = cfg.copy(selections = selections, error = null))
        }
        previewComboPrice()
        loadComboComponentModifierGroups()
    }

    fun setComboSlotQuantity(slot: com.bendey.restaurant.core.domain.catalog.ComboSlot, optionId: Int, quantity: Int) {
        _uiState.update { state ->
            val cfg = state.comboConfigure ?: return@update state
            val selections = setSlotOptionQuantity(cfg.selections, slot, optionId, quantity)
            state.copy(comboConfigure = cfg.copy(selections = selections, error = null))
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
        val form = cfg.form ?: return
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
        val form = cfg.form
        val validation = form?.slots?.let { validateSlotSelections(it, cfg.selections) }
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
        val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
        if (branchId == null) {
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
        _uiState.update {
            it.copy(cart = appendCartLine(it.cart, line))
        }
    }

    private fun addSimpleProduct(product: PosProduct) {
        cartFeedback.playAddToCart()
        _uiState.update { state ->
            val line = PosCartLine(cartKey = "p-${product.id}", product = product, quantity = 1)
            state.copy(cart = appendCartLine(state.cart, line), error = null)
        }
    }

    fun addToCart(product: PosProduct) = onProductClick(product)

    fun incrementCartLine(line: PosCartLine) {
        cartFeedback.playAddToCart()
        _uiState.update { state ->
            state.copy(cart = appendCartLine(state.cart, line.copy(quantity = 1)))
        }
    }

    fun clearCart() {
        if (!_uiState.value.canClearCart) return
        cartFeedback.playAddToCart()
        _uiState.update { it.copy(cart = emptyList(), snackMessage = "Carrito vaciado") }
    }

    fun decrementLine(cartKey: String) {
        _uiState.update { state -> state.copy(cart = decrementCartLine(state.cart, cartKey)) }
    }

    fun removeLine(cartKey: String) {
        _uiState.update { it.copy(cart = it.cart.filter { line -> line.key != cartKey }) }
    }

    fun addProductByBarcode(code: String) {
        val normalized = code.trim()
        if (normalized.isEmpty()) return
        val local = _uiState.value.products.find { productMatchesBarcode(it.code, normalized) }
        if (local != null) {
            if (!local.availableForSale) {
                _uiState.update { it.copy(error = "${local.name} no está disponible") }
                return
            }
            onProductClick(local)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            when (val result = posRepository.loadProducts(
                query = normalized,
                categoryId = null,
                page = 1,
                branchId = branchId,
                catalogOnly = true,
                preparationAreaId = _uiState.value.preparationAreaFilter,
            )) {
                is AppResult.Success -> {
                    val products = result.data.first
                    val match = products.find { productMatchesBarcode(it.code, normalized) }
                        ?: products.firstOrNull()
                    if (match != null && match.availableForSale) {
                        onProductClick(match)
                        _uiState.update { it.copy(loading = false) }
                    } else {
                        _uiState.update {
                            it.copy(loading = false, error = "No se encontró producto con código $normalized")
                        }
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(loading = false, error = result.message)
                }
                AppResult.Loading -> Unit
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

    fun saveDraftOrder() {
        val state = _uiState.value
        if (!state.isRestaurantOrder) return
        viewModelScope.launch {
            _uiState.update { it.copy(savingDraft = true, error = null) }
            if (state.cart.isNotEmpty()) {
                val sessionId = ensureSession(state, saveAsDraft = true) ?: run {
                    _uiState.update { it.copy(savingDraft = false) }
                    return@launch
                }
                if (!sendCartItems(sessionId, state)) {
                    _uiState.update { it.copy(savingDraft = false) }
                    return@launch
                }
                refreshFullSession(sessionId)
                _uiState.update { it.copy(cart = emptyList(), savingDraft = false, snackMessage = "Borrador guardado") }
            } else {
                val sessionId = ensureSession(state, saveAsDraft = true) ?: run {
                    _uiState.update { it.copy(savingDraft = false) }
                    return@launch
                }
                _uiState.update { it.copy(savingDraft = false, snackMessage = "Pedido guardado") }
            }
            loadPendingOrders()
        }
    }

    fun sendComanda() {
        val state = _uiState.value
        if (!state.isRestaurantOrder) return
        if (state.cart.isEmpty()) {
            _uiState.update { it.copy(error = "Agrega productos al carrito") }
            return
        }
        if (state.orderType == PosOrderType.DELIVERY && state.orderDetails.deliveryAddress.isBlank()) {
            _uiState.update {
                it.copy(error = "Completa la dirección en Delivery", orderDetailsModal = PosOrderDetailsModal.DELIVERY)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(sending = true, error = null) }
            val sessionId = ensureSession(state) ?: run {
                _uiState.update { it.copy(sending = false) }
                return@launch
            }
            if (sendCartItems(sessionId, state)) {
                refreshFullSession(sessionId)
                _uiState.update {
                    it.copy(
                        sending = false,
                        cart = emptyList(),
                    )
                }
                loadPendingOrders()
            } else {
                _uiState.update { it.copy(sending = false) }
            }
        }
    }

    fun reprintComanda(order: SessionOrderSummary) {
        val state = _uiState.value
        // La línea de tarifa de delivery no es un plato: nunca sale en la comanda de cocina.
        val dishes = order.comandas.filterNot { it.isDeliveryFee }
        if (dishes.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(reprintingOrderId = order.id) }
            val userName = sessionStore.userSessionFlow.first()?.user?.name
            val tableLabel = state.orderType.label
            val result = kitchenPrintService.reprintComandaRound(
                tableName = tableLabel,
                orderNumber = order.orderNumber,
                waiterName = userName,
                comandas = dishes.map { it.toComandaLine() },
            )
            _uiState.update {
                it.copy(
                    reprintingOrderId = null,
                    snackMessage = result?.message,
                )
            }
        }
    }

    fun reprintAllComandas() {
        val state = _uiState.value
        val orders = state.kitchenOrders
        if (orders.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(reprintingAll = true) }
            val userName = sessionStore.userSessionFlow.first()?.user?.name
            val result = kitchenPrintService.reprintAllComandaRounds(
                tableName = state.orderType.label,
                orders = orders.map { order ->
                    order.orderNumber to order.comandas.map { it.toComandaLine() }
                },
                waiterName = userName,
            )
            _uiState.update {
                it.copy(
                    reprintingAll = false,
                    snackMessage = result?.message,
                )
            }
        }
    }

    fun openVoidPendingOrder(order: OpenOrderSummary) {
        viewModelScope.launch {
            when (val settings = settingsRepository.getRestaurantSettings()) {
                is AppResult.Success -> {
                    if (!settings.data.hasDeletionPin) {
                        _uiState.update {
                            it.copy(error = "Configura el PIN de autorización en Configuración")
                        }
                        return@launch
                    }
                    _uiState.update {
                        it.copy(voidTarget = PosVoidTarget.PendingOrder(order), voidReason = "", voidPin = "", error = null)
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(error = settings.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openVoidComanda(comanda: SessionComandaSummary) {
        if (!_uiState.value.canAnularComanda) return
        _uiState.update {
            it.copy(voidTarget = PosVoidTarget.Comanda(comanda), voidReason = "", voidPin = "", voidUnits = 1, error = null)
        }
    }

    fun dismissVoidDialog() {
        if (_uiState.value.voidSubmitting) return
        _uiState.update { it.copy(voidTarget = null, voidReason = "", voidPin = "", voidUnits = 1) }
    }

    /** Comanda de anulación en el área de la línea (si corresponde). No frena nada: solo avisa si falla. */
    private fun printVoidedComanda(voided: VoidedComanda?, reason: String) {
        if (voided == null) return
        viewModelScope.launch {
            val userName = sessionStore.userSessionFlow.first()?.user?.name
            val state = _uiState.value
            val outcome = kitchenPrintService.printVoidedComanda(
                voided = voided,
                reason = reason,
                cancelledBy = userName,
                tableName = state.orderType.label,
                orderNumber = state.sessionOrders.firstOrNull { it.id == voided.orderId }?.orderNumber ?: 0,
                waiterName = userName,
            )
            if (outcome != null && !outcome.isPrinted) _uiState.update { it.copy(snackMessage = "Se anuló, pero no se imprimió la comanda de anulación") }
        }
    }

    fun setVoidUnits(units: Int) {
        val comanda = (_uiState.value.voidTarget as? PosVoidTarget.Comanda)?.comanda ?: return
        _uiState.update { it.copy(voidUnits = units.coerceIn(1, VoidComandas.maxUnits(comanda.quantity))) }
    }

    fun setVoidReason(reason: String) {
        _uiState.update { it.copy(voidReason = reason) }
    }

    fun setVoidPin(pin: String) {
        _uiState.update { it.copy(voidPin = pin.filter { it.isDigit() }.take(6)) }
    }

    fun dismissServedItemsPrompt() {
        _uiState.update { it.copy(servedItemsPrompt = null) }
    }

    /** «Anular igual»: reenvía la anulación del pedido con `confirm_served: true`. */
    fun confirmVoidServed() {
        _uiState.update { it.copy(servedItemsPrompt = null) }
        submitVoid(confirmServed = true)
    }

    fun confirmVoid() = submitVoid(confirmServed = false)

    private fun submitVoid(confirmServed: Boolean) {
        val state = _uiState.value
        val reason = state.voidReason.trim()
        val pin = state.voidPin.trim()
        if (reason.isBlank() || pin.isBlank()) {
            _uiState.update { it.copy(error = "Indica el motivo y el PIN") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(voidSubmitting = true, error = null) }
            val result = when (val target = state.voidTarget) {
                is PosVoidTarget.PendingOrder -> posRepository.cancelSession(target.order.id, reason, pin, confirmServed)
                is PosVoidTarget.Comanda -> posRepository.cancelComanda(
                    target.comanda.id, reason, pin, VoidComandas.quantityParam(target.comanda.quantity, state.voidUnits),
                )
                null -> AppResult.Error("Sin objetivo")
            }
            when (result) {
                is AppResult.Success -> {
                    printVoidedComanda(result.data as? VoidedComanda, reason)
                    val wasActive = (state.voidTarget as? PosVoidTarget.PendingOrder)?.order?.id == state.activeSessionId
                    _uiState.update {
                        it.copy(
                            voidSubmitting = false,
                            voidTarget = null,
                            voidReason = "",
                            voidPin = "",
                            pendingOrdersOpen = false,
                            snackMessage = "Anulado correctamente",
                        )
                    }
                    if (wasActive) resetSessionState(newType = state.orderType)
                    else state.activeSessionId?.let { refreshFullSession(it) }
                    loadPendingOrders()
                }
                is AppResult.Error -> _uiState.update {
                    if (!confirmServed && com.bendey.restaurant.core.domain.ops.ServedItemsRules.needsConfirmation(result.code)) {
                        it.copy(voidSubmitting = false, error = null, servedItemsPrompt = result.message)
                    } else {
                        it.copy(voidSubmitting = false, error = result.message)
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    // --- Checkout (sin cambios sustanciales) ---

    fun openCheckout() {
        val state = _uiState.value
        if (state.checkoutRawTotal <= 0) {
            _uiState.update { it.copy(error = "No hay monto por cobrar") }
            return
        }
        viewModelScope.launch {
            val session = sessionStore.userSessionFlow.first()
            val meta = state.checkoutMeta
            if (meta != null) {
                val availableSeries = filterRestaurantCheckoutSeries(meta.series, meta.sunatEnabled)
                if (availableSeries.isEmpty()) {
                    _uiState.update { it.copy(error = "No hay series de venta configuradas para esta sucursal") }
                    return@launch
                }
            }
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
                    checkoutPayments = listOf(
                        CheckoutPaymentDraft(method = method, amount = formatAmount(it.checkoutPayableTotal)),
                    ),
                    error = null,
                )
            }
            if (state.checkoutMeta == null) loadCheckoutMeta() else applyCheckoutDefaults(state.checkoutMeta)
        }
    }

    fun dismissCheckout() {
        _uiState.update { it.copy(checkoutOpen = false, error = null) }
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

    fun setConsumptionMode(enabled: Boolean) {
        _uiState.update { it.copy(consumptionMode = enabled) }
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

    fun confirmCheckout() {
        val state = _uiState.value
        val meta = state.checkoutMeta
        val seriesId = state.checkoutSeriesId
        val contactId = state.checkoutContactId
        val payable = state.checkoutPayableTotal
        val paymentLines = parseCheckoutPayments(state.checkoutPayments)
        val selectedSeries = meta?.series?.find { it.id == seriesId }
        val selectedContact = meta?.contacts?.find { it.id == contactId }
        val sunatCode = selectedSeries?.sunatCode

        if (seriesId == null) {
            _uiState.update { it.copy(error = "Selecciona una serie") }
            return
        }
        if (meta != null && filterRestaurantCheckoutSeries(meta.series, meta.sunatEnabled).isEmpty()) {
            _uiState.update { it.copy(error = "No hay series de venta configuradas para esta sucursal") }
            return
        }
        if (meta != null && !meta.sunatEnabled && isElectronicBillingSunatCode(sunatCode)) {
            _uiState.update { it.copy(error = BILLING_NOT_ENABLED_MESSAGE) }
            return
        }
        if (contactId == null || !checkoutContactIsValid(selectedContact, state.checkoutDocType, sunatCode)) {
            _uiState.update {
                it.copy(
                    error = if (com.bendey.restaurant.core.domain.billing.invoiceRequiresTaxId(state.checkoutDocType, sunatCode)) {
                        "La ${LabelKey.DOC_INVOICE.text.lowercase()} requiere un cliente con ${LabelKey.TAX_ID.text}"
                    } else {
                        "Selecciona un cliente"
                    },
                )
            }
            return
        }
        // Ecuador: factura a consumidor final solo hasta el tope del país (50 USD). Perú: siempre null.
        com.bendey.restaurant.core.domain.billing.countryBuyerError(selectedContact, payable)?.let { msg ->
            _uiState.update { it.copy(error = msg) }
            return
        }
        if (paymentLines == null) {
            _uiState.update { it.copy(error = "Revisa los montos de pago") }
            return
        }
        if (!paidCoversTotal(paymentLines.sumOf { it.amount }, payable)) {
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
        val methods = meta?.paymentMethods.orEmpty()

        viewModelScope.launch {
            _uiState.update { it.copy(checkoutSubmitting = true, error = null) }
            // Validar método, permiso de efectivo y caja abierta ANTES de crear la sesión o enviar la
            // comanda; si falla, el diálogo de cobro sigue abierto con lo tecleado.
            val openCashSessionId = sessionStore.cashSessionFlow.first()?.sessionId
            val precheckError = checkoutPaymentPrecheckError(
                canOperateCash = state.canOperateCash,
                methods = methods,
                bankAccounts = meta?.bankAccounts.orEmpty(),
                payments = paymentLines,
                hasOpenCashSession = openCashSessionId != null,
            )
            if (precheckError != null) {
                _uiState.update { it.copy(checkoutSubmitting = false, error = precheckError) }
                return@launch
            }
            val requiresCash = requiresOpenCashSessionForCheckout(
                methods = methods,
                payments = paymentLines,
            )
            val cashSessionId = cashSessionIdForCheckout(state.canOperateCash, requiresCash, openCashSessionId)
            val discountAmount = if (state.allowCheckoutDiscount && state.checkoutDiscountAmount > 0) {
                roundSunat(state.checkoutDiscountAmount)
            } else {
                null
            }
            val detailMode = if (state.saleDetailEnabled && state.consumptionMode) "consumption" else "detailed"

            val result = if (state.isDirectSale) {
                if (state.cart.isEmpty()) {
                    _uiState.update { it.copy(checkoutSubmitting = false, error = "Agrega productos al carrito") }
                    return@launch
                }
                billingRepository.billQuickSale(
                    input = BillQuickSaleInput(
                        seriesId = seriesId,
                        docType = state.checkoutDocType,
                        contactId = contactId,
                        cashSessionId = cashSessionId,
                        discountAmount = discountAmount,
                        notes = "Venta directa",
                        items = state.cart.map { it.toOrderItemInput() },
                        payments = paymentLines,
                        detailMode = detailMode,
                        tip = tipInput,
                    ),
                )
            } else {
                val sessionId = state.activeSessionId ?: ensureSession(state) ?: run {
                    _uiState.update { it.copy(checkoutSubmitting = false) }
                    return@launch
                }
                if (state.cart.isNotEmpty() && !sendCartItems(sessionId, state, printKitchen = false)) {
                    _uiState.update { it.copy(checkoutSubmitting = false) }
                    return@launch
                }
                val sessionSnapshot = when (val sessionResult = mesasRepository.getSession(sessionId)) {
                    is AppResult.Success -> sessionResult.data
                    else -> {
                        _uiState.update { it.copy(checkoutSubmitting = false, error = "No se pudo cargar la sesión") }
                        return@launch
                    }
                }
                val comandaIds = partitionComandasFromSession(sessionSnapshot).pending.map { it.comanda.id }
                if (comandaIds.isEmpty()) {
                    _uiState.update { it.copy(checkoutSubmitting = false, error = "No hay comandas para cobrar") }
                    return@launch
                }
                billingRepository.billSession(
                    sessionId = sessionId,
                    input = BillSessionInput(
                        seriesId = seriesId,
                        docType = state.checkoutDocType,
                        contactId = contactId,
                        cashSessionId = cashSessionId,
                        closeSession = true,
                        comandaIds = comandaIds,
                        discountAmount = discountAmount,
                        payments = paymentLines,
                        detailMode = detailMode,
                        tip = tipInput,
                    ),
                )
            }

            when (result) {
                is AppResult.Success -> {
                    val printNote = documentPrintNote(documentPrintService.printSaleDocument(result.data.printData))
                    val hasPrinter = documentPrintService.hasConfiguredPrinter()
                    resetSessionState(
                        newType = PosOrderType.QUICK_SALE,
                        snack = result.data.tipWarning,
                        checkoutSuccess = result.data,
                        checkoutPrintNote = printNote,
                        receiptHasPrinter = hasPrinter,
                    )
                    loadPendingOrders()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(checkoutSubmitting = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun dismissCheckoutSuccess() {
        _uiState.update { it.copy(checkoutSuccess = null, checkoutPrintNote = null, receiptBusy = null) }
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

    fun openReceiptPdf(context: android.content.Context, format: ReceiptPdfFormat) {
        val data = _uiState.value.checkoutSuccess?.printData ?: return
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

    // --- Internos ---

    private fun resetSessionState(
        newType: PosOrderType = PosOrderType.QUICK_SALE,
        snack: String? = null,
        checkoutSuccess: BillSessionResult? = null,
        checkoutPrintNote: String? = null,
        receiptHasPrinter: Boolean? = null,
    ) {
        _uiState.update {
            PosUiState(
                loading = it.loading,
                products = it.products,
                productsTotal = it.productsTotal,
                productsPage = it.productsPage,
                categories = it.categories,
                selectedCategoryId = it.selectedCategoryId,
                searchQuery = it.searchQuery,
                preparationAreaFilter = it.preparationAreaFilter,
                preparationAreas = it.preparationAreas,
                catalogTab = it.catalogTab,
                combos = it.combos,
                orderType = newType,
                checkoutMeta = it.checkoutMeta,
                checkoutMetaLoading = it.checkoutMetaLoading,
                pendingOrders = it.pendingOrders,
                deliveryDrivers = it.deliveryDrivers,
                deliverySettings = it.deliverySettings,
                snackMessage = snack,
                tipStaff = it.tipStaff,
                checkoutSuccess = checkoutSuccess ?: it.checkoutSuccess,
                checkoutPrintNote = checkoutPrintNote ?: it.checkoutPrintNote,
                receiptHasPrinter = receiptHasPrinter ?: it.receiptHasPrinter,
                canChargeOrders = it.canChargeOrders,
                canAnularComanda = it.canAnularComanda,
                canOperateCash = it.canOperateCash,
                allowCheckoutDiscount = it.allowCheckoutDiscount,
                // Config de sucursal/tenant cargada UNA sola vez al entrar a Pos (warmCheckoutMeta /
                // loadBranchCheckoutConfigs / el collector de sessionStore en init{}) — nada la vuelve
                // a pedir después. Al reconstruir `PosUiState` desde cero para la siguiente venta, si
                // no se preservan acá explícitamente, se pierden en silencio y quedan en su default:
                // RC y "por consumo" dejan de calcularse/mostrarse desde la SEGUNDA venta en adelante
                // (exactamente lo reportado), factura deja de ofrecerse si el plan la habilita, y la
                // consulta de RUC/DNI del alta rápida de cliente se rompe al perder tenantRuc.
                saleDetailEnabled = it.saleDetailEnabled,
                serviceChargeEnabled = it.serviceChargeEnabled,
                serviceChargeRate = it.serviceChargeRate,
                billingModuleEnabled = it.billingModuleEnabled,
                tenantRuc = it.tenantRuc,
            )
        }
    }

    private suspend fun loadSession(sessionId: Int) {
        when (val result = mesasRepository.getSession(sessionId)) {
            is AppResult.Success -> applySessionDetail(result.data)
            is AppResult.Error -> _uiState.update { it.copy(error = result.message) }
            AppResult.Loading -> Unit
        }
    }

    private fun applySessionDetail(detail: com.bendey.restaurant.core.domain.restaurant.TableSessionDetail) {
        val orderType = when (detail.orderType?.trim()?.lowercase()) {
            "takeaway" -> PosOrderType.TAKEAWAY
            "delivery" -> PosOrderType.DELIVERY
            else -> PosOrderType.QUICK_SALE
        }
        _uiState.update {
            it.copy(
                activeSessionId = detail.id,
                orderCode = detail.orderCode,
                sessionTotal = detail.totalAmount,
                sessionOrders = detail.orders,
                cart = emptyList(),
                orderType = orderType,
                orderDetails = PosOrderDetails(
                    customerName = detail.customerName.orEmpty(),
                    customerPhone = detail.customerPhone.orEmpty(),
                    orderNotes = detail.notes.orEmpty(),
                    deliveryAddress = detail.deliveryAddress.orEmpty(),
                    deliveryReference = detail.deliveryReference.orEmpty(),
                    deliveryDriverId = detail.deliveryDriverId,
                    estimatedMinutes = (detail.estimatedMinutes ?: 30).toString(),
                    paymentCod = detail.payment?.isCashOnDelivery == true,
                    cashTendered = deliveryFeeFieldText(detail.payment?.tenderedAmount),
                ),
                sessionPayment = detail.payment,
                checkoutContactId = detail.contactId ?: it.checkoutContactId,
            )
        }
    }

    private suspend fun refreshFullSession(sessionId: Int) {
        when (val result = mesasRepository.getSession(sessionId)) {
            is AppResult.Success -> applySessionDetail(result.data)
            else -> Unit
        }
    }

    private fun buildSessionInput(state: PosUiState, saveAsDraft: Boolean = false): PosSessionInput {
        val minutes = state.orderDetails.estimatedMinutes.toIntOrNull()?.coerceAtLeast(5)
        val notes = state.orderDetails.orderNotes.trim().ifBlank {
            when (state.orderType) {
                PosOrderType.QUICK_SALE -> "Venta directa"
                else -> "POS"
            }
        }
        return PosSessionInput(
            orderType = state.orderType.apiValue,
            customerName = state.orderDetails.customerName,
            customerPhone = state.orderDetails.customerPhone,
            contactId = state.checkoutContactId,
            deliveryDriverId = state.orderDetails.deliveryDriverId,
            deliveryAddress = state.orderDetails.deliveryAddress,
            deliveryReference = state.orderDetails.deliveryReference,
            estimatedMinutes = minutes,
            notes = notes,
            saveAsDraft = saveAsDraft,
        )
    }

    private suspend fun ensureSession(state: PosUiState, saveAsDraft: Boolean = false): Int? {
        // D2b: no se crea ni se actualiza el pedido con un "paga con" que no cubre el total.
        state.paymentBlockingMessage?.let { msg ->
            _uiState.update { it.copy(error = msg) }
            return null
        }
        val input = buildSessionInput(state, saveAsDraft)
        state.activeSessionId?.let { id ->
            when (val update = posRepository.updatePosSession(id, input)) {
                is AppResult.Success -> {
                    assignDeliveryDriverIfNeeded(id, state)
                    syncSessionPayment(id, state)
                    return id
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(error = update.message) }
                    return null
                }
                AppResult.Loading -> return null
            }
        }
        return when (val open = posRepository.openPosSession(input)) {
            is AppResult.Success -> {
                _uiState.update {
                    it.copy(activeSessionId = open.data.sessionId, orderCode = open.data.orderCode)
                }
                assignDeliveryDriverIfNeeded(open.data.sessionId, state)
                syncSessionPayment(open.data.sessionId, state)
                open.data.sessionId
            }
            is AppResult.Error -> {
                _uiState.update { it.copy(error = open.message) }
                null
            }
            AppResult.Loading -> null
        }
    }

    /**
     * Crea/reasigna la asignación real de delivery -- antes elegir un repartidor en el diálogo
     * solo guardaba `delivery_driver_id` como referencia en la sesión (ver buildSessionInput):
     * el pedido nunca aparecía en "Entregas activas" ni en Bendey Delivery, aunque la app
     * mostrara un repartidor elegido. El endpoint es idempotente para el mismo repartidor activo
     * (ver internal/delivery/service/assignment_service.go), así que llamarlo en cada
     * creación/actualización de la sesión, sin trackear si "ya se llamó antes", es seguro.
     *
     * Un fallo acá NO debe bloquear el flujo -- la sesión ya se creó/actualizó con éxito; el
     * repartidor puede reasignarse manualmente después si esto falla (ej. sin conexión).
     */
    private suspend fun assignDeliveryDriverIfNeeded(sessionId: Int, state: PosUiState) {
        if (state.orderType != PosOrderType.DELIVERY) return
        val driverId = state.orderDetails.deliveryDriverId ?: return
        when (val result = posRepository.assignDeliveryDriver(sessionId, driverId)) {
            is AppResult.Error -> _uiState.update { it.copy(error = "Repartidor no asignado: ${result.message}") }
            else -> Unit
        }
    }

    /**
     * D2b: guarda el pago contra entrega en la sesión YA creada (`PUT /sessions/:id/payment`) y lo vuelve a mandar
     * si el cajero lo cambió. Solo se llama si hace falta (nada que mandar = el servidor ya tiene lo mismo, o el
     * formulario no aplica / `cod_enabled` apagado). Un fallo NO bloquea el pedido (ya existe): se avisa y se puede
     * reintentar al guardar de nuevo.
     */
    private suspend fun syncSessionPayment(sessionId: Int, state: PosUiState) {
        val result = paymentSyncer.sync(
            sessionId = sessionId,
            isDelivery = state.orderType == PosOrderType.DELIVERY,
            settings = state.deliverySettings,
            current = _uiState.value.sessionPayment,
            codSelected = state.orderDetails.paymentCod,
            tenderedCheck = state.cashTenderedCheck,
        ) ?: return
        when (result) {
            is AppResult.Success -> _uiState.update { it.copy(sessionPayment = result.data) }
            is AppResult.Error -> _uiState.update { it.copy(error = "Pago no registrado: ${result.message}") }
            AppResult.Loading -> Unit
        }
    }

    private suspend fun sendCartItems(sessionId: Int, state: PosUiState, printKitchen: Boolean = true): Boolean {
        val items = state.cart.map { it.toOrderItemInput() }
        return when (val result = posRepository.addOrder(sessionId, items)) {
            is AppResult.Success -> {
                val order = result.data
                if (printKitchen && !state.isDirectSale) {
                    val userName = sessionStore.userSessionFlow.first()?.user?.name
                    val outcome = kitchenPrintService.printComandaRoundOutcome(
                        tableName = state.orderType.label,
                        orderNumber = order.orderNumber,
                        waiterName = userName,
                        comandas = order.comandas,
                    )
                    val feedback = comandaPrintFeedback(outcome, order.orderNumber)
                    // Solo se confirma como impresa una ronda que de verdad salió en papel.
                    if (feedback.markPrinted) posRepository.markTableOrderPrinted(order.orderId)
                    _uiState.update {
                        it.copy(
                            snackMessage = feedback.snack ?: it.snackMessage,
                            comandaPrintAlert = feedback.alert?.let { message ->
                                ComandaPrintAlert(
                                    message = message,
                                    canReprint = feedback.canReprint,
                                    tableName = state.orderType.label,
                                    orderNumber = order.orderNumber,
                                    waiterName = userName,
                                    comandas = order.comandas,
                                    orderId = order.orderId,
                                )
                            },
                        )
                    }
                }
                true
            }
            is AppResult.Error -> {
                _uiState.update { it.copy(error = result.message) }
                false
            }
            AppResult.Loading -> false
        }
    }

    fun printPrecuenta() {
        val state = _uiState.value
        if (!state.isRestaurantOrder) return
        viewModelScope.launch {
            _uiState.update { it.copy(printingPrecuenta = true, error = null) }
            var current = _uiState.value
            if (current.cart.isEmpty() && current.activeSessionId == null && current.checkoutRawTotal <= 0) {
                _uiState.update { it.copy(printingPrecuenta = false, error = "Agrega productos al carrito") }
                return@launch
            }
            val sessionId = current.activeSessionId ?: run {
                if (current.cart.isEmpty()) {
                    _uiState.update { it.copy(printingPrecuenta = false, error = "No hay pedido activo") }
                    return@launch
                }
                ensureSession(current) ?: run {
                    _uiState.update { it.copy(printingPrecuenta = false) }
                    return@launch
                }
            }
            current = _uiState.value
            if (current.cart.isNotEmpty()) {
                if (!sendCartItems(sessionId, current)) {
                    _uiState.update { it.copy(printingPrecuenta = false) }
                    return@launch
                }
                refreshFullSession(sessionId)
                _uiState.update { it.copy(cart = emptyList()) }
            }
            when (val result = posRepository.getPrecuenta(sessionId)) {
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
                    _uiState.update {
                        it.copy(comandaNoteSubmitting = false, comandaNoteTarget = null, comandaNoteText = "")
                    }
                    _uiState.value.activeSessionId?.let { refreshFullSession(it) }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(comandaNoteSubmitting = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    /**
     * Lee los ajustes de delivery (caché compartida) para la vista previa de la tarifa. Un fallo no molesta: sin
     * ajustes no hay vista previa y el total sale del servidor al crear el pedido.
     */
    private fun loadDeliverySettings() {
        deliveryRepository.peekDeliverySettings()?.let { cached ->
            _uiState.update { it.copy(deliverySettings = cached) }
        }
        viewModelScope.launch {
            when (val r = deliveryRepository.getDeliverySettings()) {
                is AppResult.Success -> _uiState.update { it.copy(deliverySettings = r.data) }
                else -> Unit
            }
        }
    }

    private fun loadDeliveryDriversIfNeeded() {
        if (_uiState.value.deliveryDrivers.isNotEmpty() || _uiState.value.deliveryDriversLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(deliveryDriversLoading = true) }
            when (val result = posRepository.listDeliveryDrivers()) {
                is AppResult.Success -> _uiState.update {
                    it.copy(deliveryDriversLoading = false, deliveryDrivers = result.data)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(deliveryDriversLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun loadCheckoutMeta() {
        viewModelScope.launch {
            _uiState.update { it.copy(checkoutMetaLoading = true) }
            val branchId = sessionStore.userSessionFlow.first()?.activeBranch?.id
            if (branchId == null) {
                _uiState.update { it.copy(checkoutMetaLoading = false, error = "Selecciona una sucursal") }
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
                    listOf(CheckoutPaymentDraft(method = defaultMethod, amount = formatAmount(state.checkoutPayableTotal)))
                } else {
                    state.checkoutPayments
                },
            )
        }
    }

    private fun syncSinglePaymentAmount(state: PosUiState): PosUiState {
        if (state.checkoutPayments.size != 1) return state
        return state.copy(
            checkoutPayments = listOf(
                state.checkoutPayments.first().copy(amount = formatAmount(state.checkoutPayableTotal)),
            ),
        )
    }

    private suspend fun loadProducts(branchId: Int?, reset: Boolean = true) {
        val snapshot = _uiState.value
        val query = snapshot.searchQuery.trim()
        val categoryId = snapshot.selectedCategoryId
        val preparationAreaId = snapshot.preparationAreaFilter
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
            preparationAreaId = preparationAreaId,
        )) {
            is AppResult.Success -> {
                val (newProducts, total) = result.data
                _uiState.update { current ->
                    if (
                        current.searchQuery.trim() != query ||
                        current.selectedCategoryId != categoryId ||
                        current.preparationAreaFilter != preparationAreaId
                    ) {
                        current.copy(loading = false, productsLoadingMore = false)
                    } else {
                        current.copy(
                            loading = false,
                            productsLoadingMore = false,
                            products = if (reset) newProducts else current.products + newProducts,
                            productsTotal = total,
                            productsPage = page,
                            error = null,
                        )
                    }
                }
            }
            is AppResult.Error -> _uiState.update {
                it.copy(loading = false, productsLoadingMore = false, error = result.message)
            }
            AppResult.Loading -> Unit
        }
    }
}

private fun formatAmount(value: Double): String {
    val rounded = roundMoney(value)
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}

private fun productMatchesBarcode(productCode: String, scanned: String): Boolean {
    val product = productCode.trim()
    val code = scanned.trim()
    if (product.equals(code, ignoreCase = true)) return true
    val stripProduct = product.trimStart('0')
    val stripCode = code.trimStart('0')
    return stripProduct.isNotEmpty() && stripProduct == stripCode
}

/** Pausa tras la última letra del buscador antes de consultar. */
private const val SEARCH_DEBOUNCE_MS = 300L

/** Nota del comprobante tras el cobro: null = no se intentó imprimir (impresión automática apagada). */
private fun documentPrintNote(result: PrintOutcome?): String? = result?.message
