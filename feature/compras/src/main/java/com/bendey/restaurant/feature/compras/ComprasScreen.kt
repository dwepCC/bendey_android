package com.bendey.restaurant.feature.compras

import com.bendey.restaurant.core.domain.products.UnitOfMeasure
import com.bendey.restaurant.core.ui.components.rememberDiscardGuard
import com.bendey.restaurant.core.ui.components.BendeySelectOption
import com.bendey.restaurant.core.ui.components.BendeySearchableSelect
import com.bendey.restaurant.core.ui.layout.BendeyContentWidth
import com.bendey.restaurant.core.ui.layout.bendeyCenteredMaxWidth
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.Money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bendey.restaurant.core.designsystem.components.BendeyCard
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.billing.TaxConfig
import com.bendey.restaurant.core.domain.billing.calcItem
import com.bendey.restaurant.core.domain.products.ProductItem
import com.bendey.restaurant.core.domain.purchases.Purchase
import com.bendey.restaurant.core.domain.purchases.PurchaseItem
import com.bendey.restaurant.core.ui.components.BendeyActiveFilter
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyNumberField
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyDateField
import com.bendey.restaurant.core.ui.components.BendeyListPlaceholder
import com.bendey.restaurant.core.domain.copy.EmptyStatesCopy
import com.bendey.restaurant.core.domain.copy.ListStateDecider
import com.bendey.restaurant.core.domain.copy.showsPlaceholder
import com.bendey.restaurant.core.ui.components.BendeyEmptyState
import com.bendey.restaurant.core.ui.components.BendeyFilterBar
import com.bendey.restaurant.core.ui.components.BendeyFilterSheet
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyIconButton
import com.bendey.restaurant.core.ui.components.BendeyListRow
import com.bendey.restaurant.core.ui.components.BendeyListRowSubtitle
import com.bendey.restaurant.core.ui.components.BendeyListRowTitle
import com.bendey.restaurant.core.ui.components.BendeyLazyColumn
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeySnackMessage
import com.bendey.restaurant.core.designsystem.components.BendeyStatusChip
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.layout.BendeyFlexibleContentSlot
import com.bendey.restaurant.core.ui.layout.BendeyListScreenLayout
import com.bendey.restaurant.core.ui.layout.rememberBendeyBottomBarScrollPadding
import java.text.NumberFormat
import java.util.Locale

// Getter (no val): el país del tenant puede llegar después de cargar la clase.
private val currency: NumberFormat get() = Money.currencyFormat()

/**
 * Compras a proveedores: registra el comprobante recibido, suma stock (comercial/insumo) y
 * actualiza el costo promedio. Solo funciona con sesión de login completo (no PIN) — el backend
 * exige permisos por rol que un token de PIN nunca recibe (ver ComprasViewModel).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComprasScreen(
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onShowMessage: (String) -> Unit = {},
    viewModel: ComprasViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BendeySnackMessage(
        message = state.snackMessage,
        onShow = onShowMessage,
        onConsume = viewModel::consumeSnackMessage,
    )

    BendeyListScreenLayout(
        modifier = modifier.fillMaxSize().bendeyCenteredMaxWidth(BendeyContentWidth.List),
        isRefreshing = state.loading && state.purchases.isEmpty(),
        onRefresh = viewModel::refresh,
        header = {
            BendeyScreenToolbar(
                title = "Compras",
                onBack = onBack,
                subtitle = "Registro de compras a proveedores",
                actions = {
                    if (!state.accessDenied) {
                        BendeyIconButton(onClick = viewModel::refresh, icon = Icons.Default.Refresh, contentDescription = "Actualizar")
                        BendeyIconButton(onClick = viewModel::openForm, icon = Icons.Default.Add, contentDescription = "Nueva compra")
                    }
                },
            )
        },
    ) { contentModifier ->
        if (state.accessDenied) {
            BendeyEmptyState(
                title = "No disponible en esta sesión",
                description = "Compras requiere iniciar sesión con usuario y contraseña (no con el PIN del turno).",
                modifier = contentModifier.padding(BendeySpacing.md),
            )
        } else {
            ComprasListPane(
                state = state,
                onSearchChange = viewModel::setSearchQuery,
                onOpenDetail = viewModel::openDetail,
                onSetDateRange = viewModel::setDateRange,
                onSetStatusFilter = viewModel::setStatusFilter,
                onRetry = viewModel::refresh,
                onCreate = viewModel::openForm,
                modifier = contentModifier,
            )
        }
    }

    if (state.formOpen) {
        ComprasFormDialog(state = state, viewModel = viewModel)
    }

    if (state.productPickerOpen) {
        ProductPickerDialog(state = state, viewModel = viewModel)
    }

    if (state.detail != null || state.detailLoading) {
        PurchaseDetailDialog(state = state, viewModel = viewModel)
    }

    state.voidTargetId?.let {
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissVoidConfirm,
            title = "Anular compra",
            message = "Se revertirá el stock y el costo promedio del producto. ¿Continuar?",
            onConfirm = viewModel::confirmVoid,
            confirmText = if (state.voiding) "Anulando…" else "Anular",
            destructive = true,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComprasListPane(
    state: ComprasUiState,
    onSearchChange: (String) -> Unit,
    onOpenDetail: (Int) -> Unit,
    onSetDateRange: (String, String) -> Unit,
    onSetStatusFilter: (String) -> Unit,
    onRetry: () -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val bottomScrollPadding = rememberBendeyBottomBarScrollPadding()
    var filterSheetOpen by remember { mutableStateOf(false) }
    val hasDateRange = state.dateFrom.isNotBlank() || state.dateTo.isNotBlank()
    val hasFilters = hasDateRange || state.searchQuery.isNotBlank() || state.statusFilter.isNotBlank()
    val viewState = ListStateDecider.decide(state.loading, state.error?.takeIf { !state.formOpen }, state.purchases.size, hasFilters)
    Column(modifier = modifier.fillMaxSize()) {
        // Antes: buscador + botón de fecha + BendeySimpleSelect "Estado" fijos, cada uno con su
        // propia fila — la auditoría de 2026 midió esto consumiendo ~23% de la pantalla. Estado
        // solo tiene 2 valores reales (Recibidas/Anuladas) — caben como chips primarios; el rango
        // de fechas (la única elección que de verdad necesita más espacio) se movió a "Más
        // filtros". El filtro activo de fecha queda visible como chip removible.
        BendeyFilterBar(
            modifier = Modifier.padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xs),
            searchQuery = state.searchQuery,
            onSearchQueryChange = onSearchChange,
            searchPlaceholder = "Buscar por comprobante o proveedor",
            primaryFilters = {
                state.statusFilterOptions.filter { (value, _) -> value.isNotEmpty() }.forEach { (value, label) ->
                    BendeyFilterChip(
                        selected = state.statusFilter == value,
                        onClick = { onSetStatusFilter(if (state.statusFilter == value) "" else value) },
                        text = label,
                    )
                }
            },
            onMoreFiltersClick = { filterSheetOpen = true },
            moreFiltersActiveCount = if (hasDateRange) 1 else 0,
            activeFilters = if (hasDateRange) {
                listOf(
                    BendeyActiveFilter(
                        key = "dateRange",
                        label = "Fecha: ${state.dateFrom.ifBlank { "…" }} → ${state.dateTo.ifBlank { "…" }}",
                        onRemove = { onSetDateRange("", "") },
                    ),
                )
            } else {
                emptyList()
            },
        )
        state.error?.takeIf { !state.formOpen && !viewState.showsPlaceholder }?.let { error ->
            Text(error, color = BendeyColors.Error, modifier = Modifier.padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs))
        }
        BendeyFlexibleContentSlot {
            if (viewState.showsPlaceholder) {
                BendeyListPlaceholder(
                    viewState = viewState,
                    emptyCopy = EmptyStatesCopy.compras,
                    onRetry = onRetry,
                    onCreate = onCreate,
                    onClearFilters = {
                        onSearchChange("")
                        onSetDateRange("", "")
                        onSetStatusFilter("")
                    },
                    modifier = Modifier.align(Alignment.TopStart),
                )
            } else {
                BendeyLazyColumn(
                    modifier = it,
                    state = listState,
                    contentPadding = PaddingValues(
                        start = BendeySpacing.md, end = BendeySpacing.md,
                        top = BendeySpacing.md, bottom = BendeySpacing.md + bottomScrollPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                ) {
                    items(state.purchases, key = { it.id }) { purchase ->
                        PurchaseRow(
                            purchase = purchase,
                            // La etiqueta se resuelve acá y no adentro: la fila no necesita el
                            // estado entero para pintar un texto, y así sigue dependiendo solo de
                            // lo que muestra.
                            paymentLabel = state.paymentMethodLabel(purchase.paymentMethod),
                            onOpenDetail = { onOpenDetail(purchase.id) },
                        )
                    }
                }
            }
        }
    }
    if (filterSheetOpen) {
        var fromDraft by remember(state.dateFrom) { mutableStateOf(state.dateFrom) }
        var toDraft by remember(state.dateTo) { mutableStateOf(state.dateTo) }
        BendeyFilterSheet(
            onDismissRequest = { filterSheetOpen = false },
            onApply = { onSetDateRange(fromDraft.trim(), toDraft.trim()) },
            title = "Más filtros",
            onClear = if (hasDateRange) {
                {
                    onSetDateRange("", "")
                    filterSheetOpen = false
                }
            } else {
                null
            },
        ) {
            BendeyDateField(value = fromDraft, onValueChange = { fromDraft = it }, label = "Desde")
            BendeyDateField(value = toDraft, onValueChange = { toDraft = it }, label = "Hasta")
        }
    }
}

// Antes tenía un BendeyIconButton "Ver detalle" al final de la fila; ahora toda la fila es
// clickeable (patrón de lista estándar, hit target más grande) y el monto queda junto al nombre
// del proveedor — misma información, un toque menos.
@Composable
private fun PurchaseRow(purchase: Purchase, paymentLabel: String, onOpenDetail: () -> Unit) {
    BendeyListRow(onClick = onOpenDetail) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BendeyListRowTitle(purchase.supplierName?.takeIf { it.isNotBlank() } ?: "Sin proveedor", modifier = Modifier.weight(1f))
            Text(currency.format(purchase.total), fontWeight = FontWeight.Bold)
        }
        BendeyListRowSubtitle("${purchase.docType} · ${purchase.documentLabel}")
        Text(purchase.issueDate, style = MaterialTheme.typography.labelSmall, color = BendeyColors.OnSurfaceVariant)
        Text(paymentLabel, style = MaterialTheme.typography.labelSmall, color = BendeyColors.OnSurfaceVariant)
        if (purchase.isCancelled) {
            BendeyStatusChip(label = "Anulada", accentColor = BendeyColors.Error)
        }
    }
}

@Composable
private fun ComprasFormDialog(state: ComprasUiState, viewModel: ComprasViewModel) {
    val form = state.form
    val initial = remember { form }
    val close = rememberDiscardGuard(hasChanges = form != initial, onDiscard = viewModel::dismissForm)
    val total = form.total(state.taxRate, state.taxConfig)
    BendeyFormDialog(
        onDismissRequest = close,
        title = "Nueva compra",
        confirmText = if (state.saving) "Guardando…" else "Guardar",
        onConfirm = viewModel::save,
        onDismiss = close,
        footerSummary = "Total: ${currency.format(total)}",
        confirmEnabled = !state.saving,
        loading = state.saving,
        enableContentScroll = true,
        validationError = state.error,
    ) {
        val supplierOptions = remember(state.suppliers) {
            state.suppliers.map { BendeySelectOption(it.id, it.displayName) }
        }
        BendeySearchableSelect(
            options = supplierOptions,
            selectedId = form.contactId,
            onSelect = { id -> viewModel.updateForm { f -> f.copy(contactId = id) } },
            label = "Proveedor *",
            placeholder = "Buscar proveedor…",
        )
        BendeySimpleSelect(
            options = state.docTypeOptions.map { BendeyOption(it, it) },
            selectedValue = form.docType,
            onSelect = { value -> viewModel.updateForm { f -> f.copy(docType = value) } },
            label = "Tipo de documento",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {
            BendeyTextField(
                value = form.series,
                onValueChange = { value -> viewModel.updateForm { f -> f.copy(series = value.trim()) } },
                label = "Serie *",
                modifier = Modifier.width(120.dp),
            )
            BendeyTextField(
                value = form.number,
                onValueChange = { value -> viewModel.updateForm { f -> f.copy(number = value) } },
                label = "Número *",
                modifier = Modifier.weight(1f),
            )
        }
        BendeyDateField(
            value = form.issueDate,
            onValueChange = { value -> viewModel.updateForm { f -> f.copy(issueDate = value) } },
            label = "Fecha del comprobante",
        )
        BendeySimpleSelect(
            options = state.paymentMethodOptions.map { (code, label) -> BendeyOption(code, label) },
            selectedValue = form.paymentMethod,
            onSelect = { value -> viewModel.updateForm { f -> f.copy(paymentMethod = value) } },
            label = "¿Con qué pagaste? *",
        )
        Text(
            "El dinero sale de ahí. En efectivo, de la caja abierta.",
            style = MaterialTheme.typography.labelSmall,
            color = BendeyColors.OnSurfaceVariant,
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = BendeySpacing.xs))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("¿Qué compraste?", fontWeight = FontWeight.SemiBold)
            BendeyTextButton(text = "Agregar producto", onClick = viewModel::openProductPicker)
        }
        BendeySwitchRow(
            label = "Los costos ya incluyen ${LabelKey.TAX_NAME.text}",
            checked = form.defaultPriceIncludesIgv,
            onCheckedChange = viewModel::setDefaultPriceIncludesIgv,
        )
        if (form.items.isEmpty()) {
            Text("Agrega los productos o ingredientes del comprobante.", style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
        } else {
            form.items.forEachIndexed { index, item ->
                key(item.productId) {
                    PurchaseItemRow(
                        item = item,
                        taxRate = state.taxRate,
                        taxConfig = state.taxConfig,
                        onQuantityChange = { qty -> viewModel.updateItem(index) { it.copy(quantity = qty) } },
                        onUnitCostChange = { cost -> viewModel.updateItem(index) { it.copy(unitCost = cost) } },
                        onPriceIncludesIgvChange = { value -> viewModel.updateItem(index) { it.copy(priceIncludesIgv = value) } },
                        onRemove = { viewModel.removeItem(index) },
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = BendeySpacing.xs))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Column(horizontalAlignment = Alignment.End) {
                Text("Subtotal: ${currency.format(form.subtotal(state.taxRate, state.taxConfig))}", style = MaterialTheme.typography.bodySmall)
                Text("${LabelKey.TAX_NAME.text}: ${currency.format(form.igv(state.taxRate, state.taxConfig))}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PurchaseItemRow(
    item: PurchaseItem,
    taxRate: Double,
    taxConfig: TaxConfig,
    onQuantityChange: (Double) -> Unit,
    onUnitCostChange: (Double) -> Unit,
    onPriceIncludesIgvChange: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    BendeyCard(contentPadding = PaddingValues(BendeySpacing.sm)) {
        Column {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(item.description, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                BendeyIconButton(onClick = onRemove, icon = Icons.Default.Delete, contentDescription = "Quitar", tint = BendeyColors.Error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {
                BendeyNumberField(
                    value = item.quantity,
                    onValueChange = onQuantityChange,
                    label = "Cantidad",
                    blankWhenZero = true,
                    modifier = Modifier.weight(1f),
                )
                BendeyNumberField(
                    value = item.unitCost,
                    onValueChange = onUnitCostChange,
                    label = "Costo por unidad",
                    minDecimals = 2,
                    blankWhenZero = true,
                    placeholder = "0.00",
                    modifier = Modifier.weight(1f),
                )
            }
            BendeySwitchRow(
                label = "Incluye ${LabelKey.TAX_NAME.text}",
                checked = item.priceIncludesIgv,
                onCheckedChange = onPriceIncludesIgvChange,
            )
            Text(
                currency.format(calcItem(item.unitCost, item.quantity, 0.0, item.igvAffectationType, item.priceIncludesIgv, taxRate, taxConfig).total),
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProductPickerDialog(state: ComprasUiState, viewModel: ComprasViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissProductPicker,
        title = "Agregar producto",
        confirmText = "Listo",
        showDismissButton = false,
        footerSummary = state.form.items.size.takeIf { it > 0 }?.let { "En la compra: $it" },
        onConfirm = viewModel::dismissProductPicker,
        onDismiss = viewModel::dismissProductPicker,
        enableContentScroll = true,
    ) {
        BendeyTextField(
            value = state.productSearchQuery,
            onValueChange = viewModel::setProductSearchQuery,
            label = "Nombre o código",
        )
        if (state.productResults.isEmpty() && !state.productSearching) {
            Text(
                if (state.productSearchQuery.isBlank()) "Escribe para buscar un producto o ingrediente." else "Sin resultados.",
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
            )
        }
        state.productResults.forEach { product ->
            ProductPickerRow(product = product, onAdd = { viewModel.addProductToItems(product) })
        }
    }
}

@Composable
private fun ProductPickerRow(product: ProductItem, onAdd: () -> Unit) {
    BendeyCard(contentPadding = PaddingValues(BendeySpacing.sm), onClick = onAdd) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(product.name, fontWeight = FontWeight.Medium)
                Text(
                    "${product.code.ifBlank { "Sin código" }} · ${UnitOfMeasure.fromCode(product.unit).label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            BendeyIconButton(onClick = onAdd, icon = Icons.Default.Add, contentDescription = "Agregar")
        }
    }
}

@Composable
private fun PurchaseDetailDialog(state: ComprasUiState, viewModel: ComprasViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissDetail,
        title = "Detalle de compra",
        confirmText = "Cerrar",
        showDismissButton = false,
        onConfirm = viewModel::dismissDetail,
        onDismiss = viewModel::dismissDetail,
        enableContentScroll = true,
    ) {
        val detail = state.detail
        if (state.detailLoading || detail == null) {
            Text("Cargando…", color = BendeyColors.OnSurfaceVariant)
        } else {
            Text(detail.purchase.supplierName?.takeIf { it.isNotBlank() } ?: "Sin proveedor", fontWeight = FontWeight.SemiBold)
            Text("${detail.purchase.docType} ${detail.purchase.documentLabel}", style = MaterialTheme.typography.bodySmall)
            Text(detail.purchase.issueDate, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
            HorizontalDivider(modifier = Modifier.padding(vertical = BendeySpacing.xs))
            detail.items.forEach { item ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${item.quantity} × ${item.description}", modifier = Modifier.weight(1f))
                    Text(currency.format(item.lineTotal))
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = BendeySpacing.xs))
            Text("Total: ${currency.format(detail.purchase.total)}", fontWeight = FontWeight.Bold)
            if (!detail.purchase.isCancelled) {
                BendeyPrimaryButton(
                    text = "Anular compra",
                    onClick = { viewModel.requestVoid(detail.purchase.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
