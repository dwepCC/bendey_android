package com.bendey.restaurant.feature.pos

import com.bendey.restaurant.core.domain.locale.Money

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Surface
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import com.bendey.restaurant.core.ui.layout.adaptive.rememberBendeyAdaptiveProfile
import com.bendey.restaurant.core.ui.layout.BendeyCatalogOverlayLayout
import com.bendey.restaurant.core.ui.layout.BendeyCompactCartBarHeight
import com.bendey.restaurant.core.ui.layout.BendeyFlexibleContentSlot
import com.bendey.restaurant.core.ui.layout.BendeyTabletTokens
import com.bendey.restaurant.core.ui.layout.adaptive.BendeyAdaptiveProfile
import com.bendey.restaurant.core.ui.layout.adaptive.BendeyPosWorkspaceMode
import com.bendey.restaurant.core.ui.layout.adaptive.AdaptivePos
import com.bendey.restaurant.core.ui.layout.adaptive.rememberPosWorkspaceMode
import com.bendey.restaurant.core.ui.layout.adaptive.toPosWorkspaceMode
import com.bendey.restaurant.core.ui.pos.workspace.BendeyPosCartHeaderActions
import com.bendey.restaurant.core.ui.pos.workspace.BendeyPosOrderTypeOption
import com.bendey.restaurant.core.ui.pos.workspace.BendeyPosOrderTypeStrip
import com.bendey.restaurant.core.ui.pos.PosPolishTokens
import com.bendey.restaurant.core.ui.pos.workspace.BendeyPosCartPanel
import com.bendey.restaurant.core.ui.pos.workspace.BendeyPosCatalogWorkspace
import com.bendey.restaurant.core.ui.pos.workspace.BendeyPosPortraitMobileLayout
import com.bendey.restaurant.core.ui.pos.workspace.BendeyPosWorkspace
import com.bendey.restaurant.core.ui.components.BendeyPosProductCardVariant
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChipVariant
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.restaurant.PosCartLine
import com.bendey.restaurant.core.domain.restaurant.PosProduct
import com.bendey.restaurant.core.domain.restaurant.SessionComandaSummary
import com.bendey.restaurant.core.domain.restaurant.SessionOrderSummary
import com.bendey.restaurant.core.domain.billing.lockedCheckoutSeries
import com.bendey.restaurant.core.ui.checkout.CheckoutDetailModeControl
import com.bendey.restaurant.core.ui.checkout.CheckoutDialog
import com.bendey.restaurant.core.ui.checkout.ClientQuickAddDialog
import com.bendey.restaurant.core.ui.checkout.ReceiptPdfFormatUi
import com.bendey.restaurant.core.ui.checkout.ReceiptPrintModal
import com.bendey.restaurant.core.data.receipt.ReceiptPdfFormat
import com.bendey.restaurant.core.ui.components.BendeyLazyVerticalGrid
import com.bendey.restaurant.core.ui.components.BendeyPosCatalogPane
import com.bendey.restaurant.core.domain.pos.PosCatalogTab
import com.bendey.restaurant.core.domain.pos.PosComboItem
import com.bendey.restaurant.core.ui.components.BendeyPosProductCard
import com.bendey.restaurant.core.ui.pos.ComboConfigureDialog
import com.bendey.restaurant.core.ui.pos.PosCatalogTabRow
import com.bendey.restaurant.core.ui.pos.ProductConfigureDialog
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyComandaPrintAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyProductStockDialog
import com.bendey.restaurant.core.ui.components.BendeySnackMessage
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyHorizontalScrollRow
import com.bendey.restaurant.core.ui.components.BendeyBottomSheet
import com.bendey.restaurant.core.ui.components.BendeyCartAction
import com.bendey.restaurant.core.ui.components.BendeyCartActionGrid
import com.bendey.restaurant.core.ui.components.BendeyCartActionStyle
import com.bendey.restaurant.core.ui.components.BendeyPosCartPane
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.pos.ManualProductDialog
import com.bendey.restaurant.core.navigation.CashCheckoutGate
import com.bendey.restaurant.core.navigation.CashCheckoutGateNoOp
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.components.BendeyOverlayBanner
import com.bendey.restaurant.core.ui.layout.rememberBendeyBottomBarScrollPadding
import com.bendey.restaurant.core.ui.components.VoidPinDialog
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    modifier: Modifier = Modifier,
    viewModel: PosViewModel = hiltViewModel(),
    cashCheckoutGate: CashCheckoutGate = CashCheckoutGateNoOp,
    onShowMessage: (String) -> Unit = {},
    onNavigateToSubscription: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currency = remember { Money.currencyFormat() }
    val profile = rememberBendeyAdaptiveProfile()
    val workspaceMode = rememberPosWorkspaceMode()
    val isLandscapeWorkspace = workspaceMode == BendeyPosWorkspaceMode.MediumLandscape ||
        workspaceMode == BendeyPosWorkspaceMode.Expanded
    val usesMobileCartSheet = workspaceMode == BendeyPosWorkspaceMode.Compact ||
        workspaceMode == BendeyPosWorkspaceMode.MediumPortrait
    var showCartSheet by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var barcodeScanOn by remember { mutableStateOf(false) }
    var showManualProduct by remember { mutableStateOf(false) }

    LaunchedEffect(showScanner) {
        if (!showScanner) barcodeScanOn = false
    }

    val onCheckout: () -> Unit = {
        if (cashCheckoutGate.ensureForCheckout()) {
            viewModel.openCheckout()
        }
    }
    val overlayError = state.error?.takeIf { !state.checkoutOpen && state.voidTarget == null }

    // Antes este LaunchedEffect solo hacía consumeSnackMessage() — nunca llamaba a onShowMessage.
    // El mensaje se BORRABA sin mostrarse jamás: "Precuenta enviada", "Comanda reimpresa", errores
    // de SUNAT o de impresión, todo desaparecía en silencio. Mismo patrón roto en MesaScreen.kt.
    val productStock by viewModel.productStock.collectAsStateWithLifecycle()
    productStock?.let { BendeyProductStockDialog(state = it, onDismiss = viewModel::dismissProductStock) }

    BendeySnackMessage(
        message = state.snackMessage,
        onShow = onShowMessage,
        onConsume = viewModel::consumeSnackMessage,
    )

    state.comandaPrintAlert?.let { alert ->
        BendeyComandaPrintAlertDialog(
            message = alert.message,
            canReprint = alert.canReprint,
            reprinting = state.reprintingFromAlert,
            onReprint = viewModel::reprintFromComandaPrintAlert,
            onDismiss = viewModel::dismissComandaPrintAlert,
        )
    }

    val tabletBannerBottomPadding = rememberBendeyBottomBarScrollPadding(includeBottomBar = false)

    // Pull-to-refresh: recarga catálogo (categorías, productos y combos). Antes el gesto no existía,
    // por lo que un combo nuevo no aparecía hasta reiniciar la app.
    PullToRefreshBox(
        isRefreshing = state.loading,
        onRefresh = viewModel::refreshCatalog,
        modifier = modifier
            .fillMaxSize()
            .background(BendeyColors.Background),
    ) {
        BendeyPosWorkspace(
            profile = profile,
            workspaceMode = workspaceMode,
            compactContent = {
                Column(modifier = Modifier.fillMaxSize()) {
                    OrderTypeRow(
                        selected = state.orderType,
                        onSelect = { type ->
                            viewModel.setOrderType(type)
                            if (type != PosOrderType.QUICK_SALE) viewModel.openOrderDetailsModal()
                        },
                        compact = false,
                    )
                    BendeyFlexibleContentSlot { inner ->
                        BendeyCatalogOverlayLayout(
                            modifier = inner,
                            includeBottomBar = true,
                            compactBarHeight = BendeyCompactCartBarHeight,
                            bannerMessage = overlayError,
                            onBannerDismiss = viewModel::dismissError,
                            catalog = { catalogModifier, gridBottomPadding ->
                                CatalogPane(
                                    state = state,
                                    currency = currency,
                                    assetsBaseUrl = viewModel.assetsBaseUrl,
                                    onSearch = viewModel::setSearchQuery,
                                    onNewProduct = if (state.canCreateProduct) ({ viewModel.openQuickCreateProduct() }) else null,
                                    onCreateFromSearch = if (state.canCreateProduct) viewModel::openQuickCreateProduct else null,
                                    onCategory = viewModel::selectCategory,
                                    onPreparationArea = viewModel::setPreparationAreaFilter,
                                    onAdd = viewModel::onProductClick,
                                    onProductStock = if (state.showPosStock) viewModel::openProductStock else null,
                                    onComboClick = viewModel::onComboClick,
                                    onCatalogTab = viewModel::setCatalogTab,
                                    onLoadMoreProducts = viewModel::loadMoreProducts,
                                    barcodeScanEnabled = barcodeScanOn,
                                    onBarcodeScanChange = { active ->
                                        barcodeScanOn = active
                                        showScanner = active
                                    },
                                    posStyle = true,
                                    catalogBottomPadding = gridBottomPadding,
                                    modifier = catalogModifier,
                                )
                            },
                            compactBar = { barModifier ->
                                PosFloatingActionsBar(
                                    pendingCount = state.pendingOrdersCount,
                                    cartCount = state.cartCount,
                                    payableTotal = state.checkoutRawTotal,
                                    cartTotal = state.cartTotal,
                                    currency = currency,
                                    onOpenPending = viewModel::openPendingOrdersSheet,
                                    onOpenCart = { showCartSheet = true },
                                    modifier = barModifier,
                                )
                            },
                        )
                    }
                }
            },
            portraitMobileContent = {
                BendeyPosPortraitMobileLayout(
                    orderTypeContent = {
                        OrderTypeRow(
                            selected = state.orderType,
                            onSelect = { type ->
                                viewModel.setOrderType(type)
                                if (type != PosOrderType.QUICK_SALE) viewModel.openOrderDetailsModal()
                            },
                            compact = false,
                        )
                    },
                    bannerMessage = overlayError,
                    onBannerDismiss = viewModel::dismissError,
                    catalog = { catalogModifier, gridBottomPadding ->
                        CatalogPane(
                            state = state,
                            currency = currency,
                            assetsBaseUrl = viewModel.assetsBaseUrl,
                            onSearch = viewModel::setSearchQuery,
                            onNewProduct = if (state.canCreateProduct) ({ viewModel.openQuickCreateProduct() }) else null,
                            onCreateFromSearch = if (state.canCreateProduct) viewModel::openQuickCreateProduct else null,
                            onCategory = viewModel::selectCategory,
                            onPreparationArea = viewModel::setPreparationAreaFilter,
                            onAdd = viewModel::onProductClick,
                            onProductStock = if (state.showPosStock) viewModel::openProductStock else null,
                            onComboClick = viewModel::onComboClick,
                            onCatalogTab = viewModel::setCatalogTab,
                            onLoadMoreProducts = viewModel::loadMoreProducts,
                            barcodeScanEnabled = barcodeScanOn,
                            onBarcodeScanChange = { active ->
                                barcodeScanOn = active
                                showScanner = active
                            },
                            posStyle = true,
                            profile = profile,
                            catalogBottomPadding = gridBottomPadding,
                            modifier = catalogModifier,
                        )
                    },
                    floatingBar = { barModifier ->
                        PosFloatingActionsBar(
                            pendingCount = state.pendingOrdersCount,
                            cartCount = state.cartCount,
                            payableTotal = state.checkoutRawTotal,
                            cartTotal = state.cartTotal,
                            currency = currency,
                            onOpenPending = viewModel::openPendingOrdersSheet,
                            onOpenCart = { showCartSheet = true },
                            chipSize = AdaptivePos.portraitFloatingActionChipSize(),
                            modifier = barModifier,
                        )
                    },
                )
            },
            catalog = { catalogModifier, gridBottomPadding ->
                CatalogPane(
                    state = state,
                    currency = currency,
                    assetsBaseUrl = viewModel.assetsBaseUrl,
                    onSearch = viewModel::setSearchQuery,
                    onNewProduct = if (state.canCreateProduct) ({ viewModel.openQuickCreateProduct() }) else null,
                    onCreateFromSearch = if (state.canCreateProduct) viewModel::openQuickCreateProduct else null,
                    onCategory = viewModel::selectCategory,
                    onPreparationArea = viewModel::setPreparationAreaFilter,
                    onAdd = viewModel::onProductClick,
                    onProductStock = if (state.showPosStock) viewModel::openProductStock else null,
                    onComboClick = viewModel::onComboClick,
                    onCatalogTab = viewModel::setCatalogTab,
                    onLoadMoreProducts = viewModel::loadMoreProducts,
                    onOrderType = { type ->
                        viewModel.setOrderType(type)
                        if (type != PosOrderType.QUICK_SALE) viewModel.openOrderDetailsModal()
                    },
                    barcodeScanEnabled = barcodeScanOn,
                    onBarcodeScanChange = { active ->
                        barcodeScanOn = active
                        showScanner = active
                    },
                    posStyle = true,
                    workspaceMode = workspaceMode,
                    profile = profile,
                    catalogBottomPadding = gridBottomPadding,
                    modifier = catalogModifier.fillMaxSize(),
                )
            },
            cartPanel = { cartModifier ->
                CartPane(
                    state = state,
                    currency = currency,
                    onIncrement = viewModel::incrementCartLine,
                    onDecrement = viewModel::decrementLine,
                    onRemove = viewModel::removeLine,
                    onClearCart = viewModel::clearCart,
                    onSend = viewModel::sendComanda,
                    onCheckout = onCheckout,
                    onManualProduct = { showManualProduct = true },
                    onSaveDraft = viewModel::saveDraftOrder,
                    onReprint = viewModel::reprintComanda,
                    onReprintAll = viewModel::reprintAllComandas,
                    onVoidComanda = viewModel::openVoidComanda,
                    onEditComandaNotes = viewModel::openComandaNoteEditor,
                    onPrintPrecuenta = viewModel::printPrecuenta,
                    onCartLineNotesChange = { line, notes -> viewModel.updateCartLineNotes(line.key, notes) },
                    onCartLineUnitPriceChange = { line, price -> viewModel.updateCartLineUnitPrice(line.key, price) },
                    canCheckout = state.canCheckout,
                    canAnularComanda = state.canAnularComanda,
                    useWorkspacePanel = true,
                    profile = profile,
                    onOpenPending = viewModel::openPendingOrdersSheet,
                    onEditDetails = viewModel::openOrderDetailsModal,
                    modifier = cartModifier,
                )
            },
        )
        if (isLandscapeWorkspace) {
            BendeyOverlayBanner(
                message = overlayError,
                onDismiss = viewModel::dismissError,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = BendeySpacing.md,
                        end = BendeySpacing.md,
                        bottom = tabletBannerBottomPadding,
                    ),
            )
        }
    }

    if (usesMobileCartSheet && showCartSheet) {
        val sheetHeightFraction = when (workspaceMode) {
            BendeyPosWorkspaceMode.MediumPortrait -> AdaptivePos.portraitCartSheetHeightFraction()
            else -> 0.92f
        }
        BendeyBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            CartPane(
                state = state,
                currency = currency,
                onIncrement = viewModel::incrementCartLine,
                onDecrement = viewModel::decrementLine,
                onRemove = viewModel::removeLine,
                onClearCart = viewModel::clearCart,
                onSend = {
                    viewModel.sendComanda()
                    showCartSheet = false
                },
                onCheckout = {
                    onCheckout()
                    showCartSheet = false
                },
                onManualProduct = { showManualProduct = true },
                onSaveDraft = viewModel::saveDraftOrder,
                // Sin cerrar la hoja, el snackbar del resultado (éxito, error, o el mensaje real
                // del servidor de impresión) se dibuja DETRÁS del ModalBottomSheet — que abre su
                // propia ventana por encima de todo — y el mozo nunca lo ve. Reimprimir comanda y
                // precuenta terminan igual (un snackMessage async), así que ambos necesitan cerrar
                // la hoja al disparar, igual que onSend/onCheckout acá arriba.
                onReprint = {
                    viewModel.reprintComanda(it)
                    showCartSheet = false
                },
                onReprintAll = {
                    viewModel.reprintAllComandas()
                    showCartSheet = false
                },
                onVoidComanda = viewModel::openVoidComanda,
                onEditComandaNotes = viewModel::openComandaNoteEditor,
                onPrintPrecuenta = {
                    viewModel.printPrecuenta()
                    showCartSheet = false
                },
                onCartLineNotesChange = { line, notes -> viewModel.updateCartLineNotes(line.key, notes) },
                onCartLineUnitPriceChange = { line, price -> viewModel.updateCartLineUnitPrice(line.key, price) },
                canCheckout = state.canCheckout,
                canAnularComanda = state.canAnularComanda,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(sheetHeightFraction),
            )
        }
    }

    state.productConfigure?.let { cfg ->
        ProductConfigureDialog(
            product = cfg.product,
            loading = cfg.loading,
            presentations = cfg.presentations,
            extraGroups = cfg.extraGroups,
            selected = cfg.selected,
            kitchenNote = cfg.kitchenNote,
            validationError = cfg.error,
            currency = currency,
            onSelectPresentation = viewModel::selectProductPresentation,
            onToggleExtra = viewModel::toggleProductExtra,
            onSetExtraQuantity = viewModel::setProductExtraQuantity,
            onKitchenNoteChange = viewModel::updateProductConfigureNote,
            onConfirm = viewModel::confirmProductConfigure,
            onDismiss = viewModel::dismissProductConfigure,
        )
    }
    state.comboConfigure?.let { cfg ->
        ComboConfigureDialog(
            combo = cfg.combo,
            loading = cfg.loading,
            form = cfg.form,
            selections = cfg.selections,
            kitchenNote = cfg.kitchenNote,
            validationError = cfg.error,
            resolvedPrice = cfg.resolvedPrice,
            currency = currency,
            componentModifierGroups = cfg.componentModifierGroups,
            componentModifiers = cfg.componentModifiers,
            componentProductNames = cfg.componentProductNames,
            componentPresentations = cfg.componentPresentations,
            onToggleComponentModifier = viewModel::toggleComboComponentModifier,
            onSetComponentModifierQuantity = viewModel::setComboComponentModifierQuantity,
            onSelectComponentPresentation = viewModel::selectComboComponentPresentation,
            onToggleSlot = viewModel::toggleComboSlot,
            onSetSlotQuantity = viewModel::setComboSlotQuantity,
            onKitchenNoteChange = viewModel::updateComboConfigureNote,
            onConfirm = viewModel::confirmComboConfigure,
            onDismiss = viewModel::dismissComboConfigure,
        )
    }

    PosBarcodeScannerSheet(
        open = showScanner,
        onDismiss = {
            showScanner = false
            barcodeScanOn = false
        },
        onBarcodeDetected = viewModel::addProductByBarcode,
    )

    // Única fuente de verdad: `PosUiState.checkoutServiceChargeAmount` (mismo cálculo que ya usa
    // `checkoutPayableTotal` para prellenar el pago y validar el cobro). Antes este `remember` vivía
    // SOLO acá, así que la línea "RC 5%" del diálogo mostraba el monto correcto pero el campo de
    // pago (que lee `checkoutPayableTotal` desde el ViewModel) se prellenaba sin el RC.
    val checkoutServiceChargeAmount = state.checkoutServiceChargeAmount

    CheckoutDialog(
        open = state.checkoutOpen,
        title = "Cobrar venta",
        loading = state.checkoutSubmitting,
        metaLoading = state.checkoutMetaLoading,
        meta = state.checkoutMeta,
        rawTotal = state.checkoutRawTotal,
        discountMode = state.checkoutDiscountMode,
        discountValue = state.checkoutDiscountValue,
        allowDiscount = state.allowCheckoutDiscount,
        discountLockedHint = if (state.discountsLocked) com.bendey.restaurant.core.domain.ops.OpsControlsCopy.LOCKED_HINT else null,
        serviceChargeAmount = checkoutServiceChargeAmount,
        serviceChargeRate = state.serviceChargeRate,
        nonDiscountableAmount = state.deliveryFeeShown,
        payments = state.checkoutPayments,
        seriesId = state.checkoutSeriesId,
        docType = state.checkoutDocType,
        contactId = state.checkoutContactId,
        error = if (state.checkoutOpen) state.error else null,
        lockedSeries = remember(state.checkoutMeta, state.billingModuleEnabled) {
            lockedCheckoutSeries(state.checkoutMeta?.series.orEmpty(), state.billingModuleEnabled)
        },
        onLockedDocTypeSelect = onNavigateToSubscription,
        tip = com.bendey.restaurant.core.ui.checkout.CheckoutTipState(
            draft = state.checkoutTip,
            staff = state.tipStaff,
            isTableSession = false,
            onChange = viewModel::setCheckoutTip,
        ),
        onDismiss = viewModel::dismissCheckout,
        onSeriesChange = viewModel::setCheckoutSeries,
        onContactChange = viewModel::setCheckoutContact,
        onAddContact = viewModel::openClientQuickAdd,
        onDiscountModeChange = viewModel::setCheckoutDiscountMode,
        onDiscountValueChange = viewModel::setCheckoutDiscountValue,
        onPaymentsChange = viewModel::setCheckoutPayments,
        extraBeforePayments = {
            CheckoutDetailModeControl(
                enabled = state.consumptionMode,
                onEnabledChange = viewModel::setConsumptionMode,
                showOption = state.saleDetailEnabled,
            )
        },
        onConfirm = viewModel::confirmCheckout,
    )

    ClientQuickAddDialog(
        open = state.clientQuickAddOpen,
        form = state.clientQuickAddForm,
        saving = state.clientQuickAddSaving,
        consulting = state.clientQuickAddConsulting,
        error = state.clientQuickAddError,
        onDismiss = viewModel::dismissClientQuickAdd,
        onFormChange = viewModel::updateClientQuickAddForm,
        onConsult = viewModel::consultClientQuickAdd,
        onSave = viewModel::saveClientQuickAdd,
    )

    val context = LocalContext.current
    state.checkoutSuccess?.let { sale ->
        ReceiptPrintModal(
            open = true,
            printData = sale.printData,
            saleNumber = sale.number,
            total = sale.total,
            firstSale = sale.firstSale,
            hasPrinter = state.receiptHasPrinter,
            busyAction = state.receiptBusy,
            onPrint = viewModel::reprintReceipt,
            onShareWhatsApp = { viewModel.shareReceiptViaWhatsApp(context) },
            onOpenPdf = { formatUi ->
                viewModel.openReceiptPdf(
                    context,
                    when (formatUi) {
                        ReceiptPdfFormatUi.TICKET -> ReceiptPdfFormat.TICKET
                        ReceiptPdfFormatUi.A4 -> ReceiptPdfFormat.A4
                    },
                )
            },
            onDismiss = viewModel::dismissCheckoutSuccess,
        )
    }

    OrderDetailsDialog(
        modal = state.orderDetailsModal,
        details = state.orderDetails,
        drivers = state.deliveryDrivers,
        driversLoading = state.deliveryDriversLoading,
        showPayment = state.showPaymentForm,
        payTotal = state.checkoutRawTotal,
        payment = state.sessionPayment,
        onDetailsChange = viewModel::setOrderDetails,
        onDismiss = viewModel::dismissOrderDetailsModal,
        onConfirm = viewModel::confirmOrderDetails,
    )

    if (state.pendingOrdersOpen) {
        PendingOrdersSheet(
            orders = state.pendingOrders,
            currency = currency,
            onDismiss = viewModel::dismissPendingOrdersSheet,
            onOpen = viewModel::resumePendingOrder,
            onVoid = viewModel::openVoidPendingOrder,
        )
    }

    val voidTarget = state.voidTarget
    VoidPinDialog(
        open = voidTarget != null,
        title = when (voidTarget) {
            is PosVoidTarget.PendingOrder -> "Anular pedido"
            is PosVoidTarget.Comanda -> "Anular comanda"
            null -> "Anular"
        },
        itemLabel = when (voidTarget) {
            is PosVoidTarget.PendingOrder -> voidTarget.order.orderCode ?: "#${voidTarget.order.id}"
            is PosVoidTarget.Comanda -> "${voidTarget.comanda.productName} ×${voidTarget.comanda.quantity.toInt()}"
            null -> null
        },
        reason = state.voidReason,
        pin = state.voidPin,
        loading = state.voidSubmitting,
        error = if (voidTarget != null) state.error else null,
        onReasonChange = viewModel::setVoidReason,
        onPinChange = viewModel::setVoidPin,
        onDismiss = viewModel::dismissVoidDialog,
        onConfirm = viewModel::confirmVoid,
        units = state.voidUnits,
        unitsMax = (voidTarget as? PosVoidTarget.Comanda)?.comanda
            ?.takeIf { com.bendey.restaurant.core.domain.billing.VoidComandas.canVoidUnits(it) }
            ?.let { com.bendey.restaurant.core.domain.billing.VoidComandas.maxUnits(it.quantity) } ?: 0,
        unitsName = (voidTarget as? PosVoidTarget.Comanda)?.comanda?.productName.orEmpty(),
        onUnitsChange = viewModel::setVoidUnits,
    )

    state.servedItemsPrompt?.let { message ->
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissServedItemsPrompt,
            title = com.bendey.restaurant.core.domain.ops.ServedItemsRules.TITLE,
            message = message,
            confirmText = com.bendey.restaurant.core.domain.ops.ServedItemsRules.CONFIRM_LABEL,
            dismissText = com.bendey.restaurant.core.domain.ops.ServedItemsRules.CANCEL_LABEL,
            onConfirm = viewModel::confirmVoidServed,
            destructive = true,
        )
    }

    com.bendey.restaurant.core.ui.pos.ProductQuickCreateDialog(
        state = state.quickCreate,
        categories = state.categories,
        preparationAreas = state.preparationAreas,
        onDismiss = viewModel::dismissQuickCreateProduct,
        onSubmit = viewModel::submitQuickCreateProduct,
    )
    ManualProductDialog(
        open = showManualProduct,
        onDismiss = { showManualProduct = false },
        onAdd = viewModel::addManualProduct,
    )

    state.comandaNoteTarget?.let {
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissComandaNoteEditor,
            title = { Text("Notas de comanda") },
            text = {
                BendeyTextField(
                    value = state.comandaNoteText,
                    onValueChange = viewModel::setComandaNoteText,
                    label = "Notas para cocina",
                    singleLine = false,
                )
            },
            confirmButton = {
                BendeyPrimaryButton(
                    text = if (state.comandaNoteSubmitting) "Guardando…" else "Guardar",
                    onClick = viewModel::confirmComandaNote,
                    enabled = !state.comandaNoteSubmitting,
                    fillWidth = false,
                )
            },
            dismissButton = {
                BendeyTextButton(text = "Cancelar", onClick = viewModel::dismissComandaNoteEditor)
            },
        )
    }
}

@Composable
private fun PosWorkspaceOrderTypeStrip(
    selected: PosOrderType,
    onSelect: (PosOrderType) -> Unit,
    profile: BendeyAdaptiveProfile,
) {
    BendeyPosOrderTypeStrip(
        selectedLabel = selected.label,
        options = PosOrderType.entries.map { BendeyPosOrderTypeOption(it.label) },
        onSelect = { label ->
            PosOrderType.entries.find { it.label == label }?.let(onSelect)
        },
        profile = profile,
    )
}

@Composable
private fun OrderTypeRow(
    selected: PosOrderType,
    onSelect: (PosOrderType) -> Unit,
    compact: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BendeySpacing.sm, vertical = BendeySpacing.xxs)
            .clip(BendeyShapeTokens.lg)
            .background(BendeyColors.SurfaceVariant.copy(alpha = 0.65f))
            .padding(BendeySpacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xxs),
    ) {
        PosOrderType.entries.forEach { type ->
            val isSelected = selected == type
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(BendeyShapeTokens.sm)
                    .background(if (isSelected) BendeyColors.Primary else Color.Transparent)
                    .clickable { onSelect(type) }
                    .padding(vertical = if (compact) BendeySpacing.xs else 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = type.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) BendeyColors.OnPrimary else BendeyColors.OnSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CatalogPane(
    state: PosUiState,
    currency: NumberFormat,
    assetsBaseUrl: String?,
    onSearch: (String) -> Unit,
    onCategory: (Int?) -> Unit,
    onPreparationArea: (Int?) -> Unit,
    onAdd: (PosProduct) -> Unit,
    /** Ajustes → «Mostrar stock en el POS»; null = sin ícono de stock. */
    onProductStock: ((PosProduct) -> Unit)? = null,
    onComboClick: (PosComboItem) -> Unit,
    onCatalogTab: (PosCatalogTab) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMoreProducts: () -> Unit = {},
    sidebarCategories: Boolean = false,
    posStyle: Boolean = false,
    workspaceMode: BendeyPosWorkspaceMode? = null,
    profile: BendeyAdaptiveProfile = rememberBendeyAdaptiveProfile(),
    onOrderType: ((PosOrderType) -> Unit)? = null,
    barcodeScanEnabled: Boolean = false,
    onBarcodeScanChange: ((Boolean) -> Unit)? = null,
    catalogBottomPadding: Dp = 12.dp,
    onNewProduct: (() -> Unit)? = null,
    onCreateFromSearch: ((String) -> Unit)? = null,
) {
    val isLandscapeWorkspace = workspaceMode == BendeyPosWorkspaceMode.MediumLandscape ||
        workspaceMode == BendeyPosWorkspaceMode.Expanded
    val gap = AdaptivePos.catalogGridGap(profile)

    Column(modifier = modifier.fillMaxSize()) {
        if (!isLandscapeWorkspace) {
            PosCatalogTabRow(selected = state.catalogTab, onSelect = onCatalogTab)
        }
        // Filtro por área en las dos orientaciones: antes solo salía en vertical y en horizontal no
        // había forma de filtrar por Cocina/Bar (tablet, 4-dic).
        if (state.catalogTab == PosCatalogTab.PRODUCTS && state.preparationAreas.isNotEmpty()) {
            BendeyHorizontalScrollRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                showEdgeFade = true,
            ) {
                BendeyFilterChip(
                    selected = state.preparationAreaFilter == null,
                    onClick = { onPreparationArea(null) },
                    text = "Todas",
                    variant = BendeyFilterChipVariant.Pos,
                )
                state.preparationAreas.forEach { area ->
                    BendeyFilterChip(
                        selected = state.preparationAreaFilter == area.id,
                        onClick = { onPreparationArea(area.id) },
                        text = area.name,
                        variant = BendeyFilterChipVariant.Pos,
                    )
                }
            }
        }
        BendeyFlexibleContentSlot { slotModifier ->
            when (state.catalogTab) {
                PosCatalogTab.PRODUCTS -> {
                    if (isLandscapeWorkspace) {
                        BendeyPosCatalogWorkspace(
                            searchQuery = state.searchQuery,
                            onSearchChange = onSearch,
                            onNewProduct = onNewProduct,
                            onCreateFromSearch = onCreateFromSearch,
                            categories = state.categories,
                            selectedCategoryId = state.selectedCategoryId,
                            onCategorySelect = onCategory,
                            products = state.products,
                            currency = currency,
                            assetsBaseUrl = assetsBaseUrl,
                            onProductClick = onAdd,
                            onProductStockClick = onProductStock,
                            profile = profile,
                            workspaceMode = workspaceMode!!,
                            modifier = slotModifier,
                            catalogTab = state.catalogTab,
                            onCatalogTab = onCatalogTab,
                            orderTypeStrip = if (onOrderType != null) {
                                {
                                    PosWorkspaceOrderTypeStrip(
                                        selected = state.orderType,
                                        onSelect = onOrderType,
                                        profile = profile,
                                    )
                                }
                            } else {
                                null
                            },
                            onBarcodeScan = if (onBarcodeScanChange != null) {
                                { onBarcodeScanChange(true) }
                            } else {
                                null
                            },
                            hasMoreProducts = state.hasMoreProducts,
                            productsLoadingMore = state.productsLoadingMore,
                            onLoadMoreProducts = onLoadMoreProducts,
                            gridBottomPadding = catalogBottomPadding,
                        )
                    } else {
                        BendeyPosCatalogPane(
                            searchQuery = state.searchQuery,
                            onSearchChange = onSearch,
                            onNewProduct = onNewProduct,
                            onCreateFromSearch = onCreateFromSearch,
                            categories = state.categories,
                            selectedCategoryId = state.selectedCategoryId,
                            onCategorySelect = onCategory,
                            products = state.products,
                            currency = currency,
                            assetsBaseUrl = assetsBaseUrl,
                            onProductClick = onAdd,
                            onProductStockClick = onProductStock,
                            modifier = slotModifier,
                            hasMoreProducts = state.hasMoreProducts,
                            productsLoadingMore = state.productsLoadingMore,
                            onLoadMoreProducts = onLoadMoreProducts,
                            sidebarCategories = sidebarCategories,
                            compactCards = !posStyle,
                            posCatalogStyle = posStyle,
                            barcodeScanEnabled = barcodeScanEnabled,
                            onBarcodeScanChange = onBarcodeScanChange,
                            gridBottomPadding = catalogBottomPadding,
                        )
                    }
                }
                PosCatalogTab.COMBOS -> {
                    val term = state.searchQuery.trim().lowercase()
                    val filtered = if (term.isBlank()) {
                        state.combos
                    } else {
                        state.combos.filter {
                            it.name.lowercase().contains(term) ||
                                it.description.orEmpty().lowercase().contains(term)
                        }
                    }
                    if (isLandscapeWorkspace) {
                        BendeyPosCatalogWorkspace(
                            searchQuery = state.searchQuery,
                            onSearchChange = onSearch,
                            onNewProduct = onNewProduct,
                            onCreateFromSearch = onCreateFromSearch,
                            categories = emptyList(),
                            selectedCategoryId = null,
                            onCategorySelect = {},
                            products = emptyList(),
                            currency = currency,
                            assetsBaseUrl = assetsBaseUrl,
                            onProductClick = {},
                            profile = profile,
                            workspaceMode = workspaceMode!!,
                            modifier = slotModifier,
                            catalogTab = state.catalogTab,
                            onCatalogTab = onCatalogTab,
                            orderTypeStrip = if (onOrderType != null) {
                                {
                                    PosWorkspaceOrderTypeStrip(
                                        selected = state.orderType,
                                        onSelect = onOrderType,
                                        profile = profile,
                                    )
                                }
                            } else {
                                null
                            },
                            onBarcodeScan = if (onBarcodeScanChange != null) {
                                { onBarcodeScanChange(true) }
                            } else {
                                null
                            },
                            gridBottomPadding = catalogBottomPadding,
                            catalogBody = { bodyModifier ->
                                BoxWithConstraints(modifier = bodyModifier.fillMaxSize()) {
                                    val columns = AdaptivePos.productGridColumns(profile, maxWidth.value.toInt())
                                    BendeyLazyVerticalGrid(
                                        columns = GridCells.Fixed(columns),
                                        modifier = Modifier.fillMaxSize(),
                                        state = rememberLazyGridState(),
                                        showScrollHints = false,
                                        contentPadding = PaddingValues(
                                            top = BendeySpacing.xxs,
                                            bottom = catalogBottomPadding,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(gap),
                                        verticalArrangement = Arrangement.spacedBy(gap),
                                    ) {
                                        items(filtered, key = { it.id }) { combo ->
                                            BendeyPosProductCard(
                                                name = combo.name,
                                                price = combo.basePrice,
                                                currency = currency,
                                                imageUrl = combo.imageUrl,
                                                assetsBaseUrl = assetsBaseUrl,
                                                onClick = { onComboClick(combo) },
                                                variant = BendeyPosProductCardVariant.Workspace,
                                                profile = profile,
                                            )
                                        }
                                    }
                                }
                            },
                        )
                    } else {
                        BoxWithConstraints(modifier = slotModifier) {
                            val isTabletMobileCatalog = workspaceMode == BendeyPosWorkspaceMode.MediumPortrait ||
                                (workspaceMode == null && PosPolishTokens.isTabletProfile(profile))
                            val horizontalPad = if (isTabletMobileCatalog) {
                                AdaptivePos.portraitMobileCatalogHorizontalPadding()
                            } else {
                                12.dp
                            }
                            val gridGap = if (isTabletMobileCatalog) AdaptivePos.portraitMobileGridGap() else 6.dp
                            val columns = when {
                                isTabletMobileCatalog ->
                                    AdaptivePos.portraitMobileProductGridColumns(maxWidth.value.toInt())
                                profile.isCompact ->
                                    AdaptivePos.compactPosProductGridColumns(profile)
                                else ->
                                    BendeyTabletTokens.posProductGridColumns(profile, maxWidth)
                            }
                            BendeyLazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxSize(),
                                state = rememberLazyGridState(),
                                showScrollHints = false,
                                contentPadding = PaddingValues(
                                    start = horizontalPad,
                                    end = horizontalPad,
                                    top = 2.dp,
                                    bottom = catalogBottomPadding,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(gridGap),
                                verticalArrangement = Arrangement.spacedBy(gridGap),
                            ) {
                                items(filtered, key = { it.id }) { combo ->
                                    BendeyPosProductCard(
                                        name = combo.name,
                                        price = combo.basePrice,
                                        currency = currency,
                                        imageUrl = combo.imageUrl,
                                        assetsBaseUrl = assetsBaseUrl,
                                        onClick = { onComboClick(combo) },
                                        variant = BendeyPosProductCardVariant.Standard,
                                        profile = profile,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartPane(
    state: PosUiState,
    currency: NumberFormat,
    onIncrement: (PosCartLine) -> Unit,
    onDecrement: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearCart: () -> Unit,
    onSend: () -> Unit,
    onCheckout: () -> Unit,
    onManualProduct: () -> Unit,
    onSaveDraft: () -> Unit,
    onReprint: (SessionOrderSummary) -> Unit,
    onReprintAll: () -> Unit,
    onVoidComanda: (SessionComandaSummary) -> Unit,
    onEditComandaNotes: (SessionComandaSummary) -> Unit = {},
    onPrintPrecuenta: () -> Unit = {},
    onCartLineNotesChange: (PosCartLine, String) -> Unit = { _, _ -> },
    onCartLineUnitPriceChange: (PosCartLine, String) -> Unit = { _, _ -> },
    canCheckout: Boolean,
    canAnularComanda: Boolean,
    modifier: Modifier = Modifier,
    useWorkspacePanel: Boolean = false,
    profile: BendeyAdaptiveProfile = BendeyAdaptiveProfile.CompactPortrait,
    onOpenPending: () -> Unit = {},
    onEditDetails: () -> Unit = {},
) {
    var notesLine by remember { mutableStateOf<PosCartLine?>(null) }
    var notesDraft by remember { mutableStateOf("") }

    notesLine?.let { line ->
        BendeyFormDialog(
            onDismissRequest = { notesLine = null },
            title = "Notas para comanda",
            confirmText = "Guardar",
            onConfirm = {
                onCartLineNotesChange(line, notesDraft.trim())
                notesLine = null
            },
            onDismiss = { notesLine = null },
        ) {
            Text(
                text = line.product.name,
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
            )
            BendeyTextField(
                value = notesDraft,
                onValueChange = { notesDraft = it },
                label = "Notas de cocina",
                singleLine = false,
            )
        }
    }

    val cartTitle = buildString {
        append("Carrito (${state.cartCount})")
        state.orderCode?.let { append(" · $it") }
    }
    // `deliveryFeePreview` es 0 salvo en un pedido delivery nuevo (sin sesión) con la tarifa encendida: el total del
    // servidor manda al cobrar. Con sesión, `sessionTotal` ya trae la línea "Servicio de delivery".
    val cartTotal = (if (state.sessionTotal > 0) state.sessionTotal + state.cartTotal else state.cartTotal) + state.deliveryFeePreview
    val cartSubtitle = buildString {
        if (state.pendingOrdersCount > 0) {
            append("${state.pendingOrdersCount} pedidos pendientes")
        }
    }.ifBlank { null }

    val cartBody: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxSize()) {
            if (state.hasSentComandas) {
                PosSentOrdersSection(
                    orders = state.kitchenOrders,
                    reprintingOrderId = state.reprintingOrderId,
                    reprintingAll = state.reprintingAll,
                    onReprint = onReprint,
                    onReprintAll = onReprintAll,
                    onVoidComanda = onVoidComanda,
                    onEditComandaNotes = onEditComandaNotes,
                    canAnularComanda = canAnularComanda,
                )
            }
            BendeyPosCartPane(
                title = cartTitle,
                lines = state.cart,
                lineTotal = state::cartLineTotal,
                total = cartTotal,
                deliveryFee = state.deliveryFeeShown,
                currency = currency,
                sending = state.sending,
                onIncrement = onIncrement,
                onDecrement = onDecrement,
                onClearCart = onClearCart,
                canClearCart = state.canClearCart,
                editablePrice = state.cart.isNotEmpty(),
                showLineNotes = state.isRestaurantOrder && state.cart.isNotEmpty(),
                onLineNotesClick = { line ->
                    notesLine = line
                    notesDraft = line.notes
                },
                onLineUnitPriceChange = onCartLineUnitPriceChange,
                modifier = Modifier.weight(1f),
                showHeader = !useWorkspacePanel,
                showTotal = !useWorkspacePanel,
                lineSpacing = if (useWorkspacePanel) AdaptivePos.cartLineGap(profile) else BendeySpacing.xxs,
                workspaceLines = useWorkspacePanel,
                lineStepperSize = if (useWorkspacePanel) AdaptivePos.cartLineStepperSize(profile) else BendeySpacing.touchMin,
                lineInnerPadding = if (useWorkspacePanel) AdaptivePos.cartLinePadding(profile) else BendeySpacing.sm,
                primaryAction = if (!useWorkspacePanel) {
                    {
                        BendeyCartActionGrid(
                            actions = buildCartActions(
                                state = state,
                                onManualProduct = onManualProduct,
                                onSend = onSend,
                                onSaveDraft = onSaveDraft,
                                onPrintPrecuenta = onPrintPrecuenta,
                            ),
                        )
                    }
                } else {
                    null
                },
                secondaryAction = if (!useWorkspacePanel && canCheckout) {
                    {
                        BendeyPrimaryButton(
                            text = checkoutLabel(state),
                            onClick = onCheckout,
                            enabled = !state.sending && !state.checkoutSubmitting && !state.savingDraft,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }

    if (useWorkspacePanel) {
        BendeyPosCartPanel(
            title = cartTitle,
            subtitle = cartSubtitle,
            total = cartTotal,
            deliveryFee = state.deliveryFeeShown,
            currency = currency,
            profile = profile,
            modifier = modifier,
            headerActions = {
                BendeyPosCartHeaderActions(
                    pendingCount = state.pendingOrdersCount,
                    showEditDetails = state.isRestaurantOrder,
                    onOpenPending = onOpenPending,
                    onEditDetails = onEditDetails,
                    canClearCart = state.canClearCart,
                    onClearCart = onClearCart,
                )
            },
            content = cartBody,
            footerActions = {
                BendeyCartActionGrid(
                    actions = buildCartActions(
                        state = state,
                        onManualProduct = onManualProduct,
                        onSend = onSend,
                        onSaveDraft = onSaveDraft,
                        onPrintPrecuenta = onPrintPrecuenta,
                    ),
                    horizontalSpacing = AdaptivePos.cartActionGridSpacing(profile),
                    verticalSpacing = AdaptivePos.cartActionGridSpacing(profile),
                )
            },
            checkoutAction = if (canCheckout) {
                {
                    BendeyPrimaryButton(
                        text = checkoutLabel(state),
                        onClick = onCheckout,
                        enabled = !state.sending && !state.checkoutSubmitting && !state.savingDraft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = BendeySpacing.touchTarget),
                    )
                }
            } else {
                null
            },
        )
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            cartBody()
        }
    }
}

private fun checkoutLabel(state: PosUiState): String = when {
    state.checkoutSubmitting -> "Cobrando…"
    state.isDirectSale -> "Cobrar venta"
    else -> "Cobrar"
}

private fun buildCartActions(
    state: PosUiState,
    onManualProduct: () -> Unit,
    onSend: () -> Unit,
    onSaveDraft: () -> Unit,
    onPrintPrecuenta: () -> Unit,
): List<BendeyCartAction> = buildList {
    add(
        BendeyCartAction(
            text = if (state.discountsLocked) "Producto manual · ${com.bendey.restaurant.core.domain.ops.OpsControlsCopy.LOCKED_HINT}" else "Producto manual",
            onClick = onManualProduct,
            enabled = !state.discountsLocked,
            style = BendeyCartActionStyle.NeutralFilled,
        ),
    )
    if (state.isRestaurantOrder) {
        add(
            BendeyCartAction(
                text = if (state.sending) "Enviando…" else "Enviar a cocina",
                onClick = onSend,
                enabled = state.cart.isNotEmpty() && !state.sending && !state.savingDraft,
                style = BendeyCartActionStyle.FilledTonal,
            ),
        )
        add(
            BendeyCartAction(
                text = if (state.savingDraft) "Guardando…" else "Guardar borrador",
                onClick = onSaveDraft,
                enabled = !state.sending && !state.savingDraft,
                style = BendeyCartActionStyle.NeutralFilled,
            ),
        )
        add(
            BendeyCartAction(
                text = if (state.printingPrecuenta) "Precuenta…" else "Precuenta",
                onClick = onPrintPrecuenta,
                enabled = !state.sending && !state.savingDraft && !state.printingPrecuenta,
                style = BendeyCartActionStyle.LowEmphasisFilled,
            ),
        )
    }
}
