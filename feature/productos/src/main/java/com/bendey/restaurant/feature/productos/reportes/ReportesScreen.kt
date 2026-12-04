package com.bendey.restaurant.feature.productos.reportes

import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar

import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.Money



import com.bendey.restaurant.core.domain.time.TenantDateTime
import androidx.compose.foundation.layout.Arrangement

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.PaddingValues

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.lazy.items

import androidx.compose.foundation.lazy.rememberLazyListState

import androidx.compose.material3.CircularProgressIndicator

import androidx.compose.material3.ExperimentalMaterial3Api

import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Text

import com.bendey.restaurant.core.ui.components.BendeyOption

import com.bendey.restaurant.core.ui.components.BendeySimpleSelect

import androidx.compose.runtime.Composable

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.remember

import androidx.compose.runtime.setValue

import androidx.compose.runtime.snapshotFlow

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.dp

import androidx.hilt.navigation.compose.hiltViewModel

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip

import com.bendey.restaurant.core.designsystem.components.BendeyStatusChip

import com.bendey.restaurant.core.designsystem.theme.BendeyColors

import com.bendey.restaurant.core.designsystem.theme.BendeySpacing

import com.bendey.restaurant.core.domain.sales.BILLING_FILTER_STATUSES

import com.bendey.restaurant.core.domain.sales.SaleSummary
import com.bendey.restaurant.core.domain.sales.SaleListSummary

import com.bendey.restaurant.core.domain.sales.billingStatusLabel

import com.bendey.restaurant.core.domain.sales.formatOtherPaymentMethods

import com.bendey.restaurant.core.domain.sales.formatPaymentsCompact

import com.bendey.restaurant.core.domain.sales.isSaleCancelled

import com.bendey.restaurant.core.domain.sales.salePaymentMethodLabel

import com.bendey.restaurant.core.domain.sales.saleStatusLabel

import com.bendey.restaurant.core.domain.sales.sumPaymentsForMethod

import com.bendey.restaurant.core.ui.components.BendeyHorizontalScrollRow

import com.bendey.restaurant.core.ui.components.BendeyLazyColumn

import com.bendey.restaurant.core.ui.subscription.BendeyExportActionsRow

import com.bendey.restaurant.core.ui.components.BendeySearchableSelect

import com.bendey.restaurant.core.ui.components.BendeySelectOption

import com.bendey.restaurant.core.ui.components.BendeySnackMessage

import com.bendey.restaurant.core.ui.components.BendeyTextField

import com.bendey.restaurant.core.ui.components.SalesPaymentSummaryRow

import com.bendey.restaurant.core.ui.layout.BendeyListScreenLayout

import com.bendey.restaurant.core.ui.layout.rememberBendeyBottomBarScrollPadding

import java.text.NumberFormat

import java.util.Locale

import kotlinx.coroutines.flow.distinctUntilChanged



@Composable

fun ReportesScreen(

    onBack: (() -> Unit)? = null,

    onShowMessage: (String) -> Unit = {},

    onNavigateToSubscription: () -> Unit = {},

    modifier: Modifier = Modifier,

    viewModel: ReportesViewModel = hiltViewModel(),

) {

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val context = LocalContext.current

    val currency = remember { Money.currencyFormat() }

    val bottomPadding = rememberBendeyBottomBarScrollPadding()



    BendeySnackMessage(

        message = state.snackMessage,

        onShow = onShowMessage,

        onConsume = viewModel::consumeSnackMessage,

    )



    BendeyListScreenLayout(

        modifier = modifier.fillMaxSize(),

        isRefreshing = state.loading,

        onRefresh = viewModel::refresh,

        header = {

            Column(modifier = Modifier.fillMaxWidth()) {

                // Mismo encabezado que el resto de pantallas de gestión, con flecha de volver (B1/B2).
                BendeyScreenToolbar(

                    title = "Reportes",

                    subtitle = state.tab.label,

                    onBack = onBack,

                )

                Row(

                    modifier = Modifier

                        .fillMaxWidth()

                        .padding(horizontal = BendeySpacing.md),

                    horizontalArrangement = Arrangement.SpaceBetween,

                    verticalAlignment = Alignment.CenterVertically,

                ) {

                    BendeyHorizontalScrollRow(

                        modifier = Modifier.weight(1f),

                        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),

                    ) {

                        ReportesTab.entries.forEach { tab ->

                            BendeyFilterChip(

                                selected = state.tab == tab,

                                onClick = { viewModel.selectTab(tab) },

                                text = tab.label,

                            )

                        }

                    }

                    if (state.tab == ReportesTab.VENTAS) {

                        BendeyHorizontalScrollRow(

                            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),

                        ) {

                            SalesReportSubTab.entries.forEach { subTab ->

                                BendeyFilterChip(

                                    selected = state.salesSubTab == subTab,

                                    onClick = { viewModel.selectSalesSubTab(subTab) },

                                    text = subTab.label,

                                )

                            }

                        }

                    }

                    if (state.tab == ReportesTab.RECETAS) {

                        BendeyHorizontalScrollRow(

                            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),

                        ) {

                            RecetasSubTab.entries.forEach { subTab ->

                                BendeyFilterChip(

                                    selected = state.recetasSubTab == subTab,

                                    onClick = { viewModel.selectRecetasSubTab(subTab) },

                                    text = subTab.label,

                                )

                            }

                        }

                    }

                }

                when (state.tab) {

                    ReportesTab.KARDEX, ReportesTab.PRODUCTOS -> ReportFilters(

                        state = state,

                        onFromDate = viewModel::setFromDate,

                        onToDate = viewModel::setToDate,

                        onBranch = viewModel::setBranchId,

                        onCategory = viewModel::setCategoryId,

                        onProductQ = viewModel::setProductQ,

                        onRefNotesQ = viewModel::setRefNotesQ,

                        onStockLessThan = viewModel::setStockLessThan,

                    )

                    ReportesTab.VENTAS -> SalesReportFilters(

                        state = state,

                        onFromDate = viewModel::setFromDate,

                        onToDate = viewModel::setToDate,

                        onSearchChange = viewModel::setSalesQuery,

                        onPaymentMethodChange = viewModel::setPaymentMethodFilter,

                        onBillingStatusChange = viewModel::setBillingStatusFilter,

                    )

                    ReportesTab.VALORIZACION, ReportesTab.CONTEO, ReportesTab.VENDIDOS -> Unit

                    ReportesTab.RECETAS -> RecetasReportFilters(
                        state = state,
                        onFromDate = viewModel::setFromDate,
                        onToDate = viewModel::setToDate,
                        onBranch = viewModel::setBranchId,
                    )

                }

                state.error?.let {
                    Text(
                        text = it,
                        color = BendeyColors.Error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
                    )
                }

            }

        },

    ) { contentModifier ->

        when (state.tab) {

            ReportesTab.KARDEX -> {

                if (state.loading && state.kardexRows.isEmpty()) {

                    Box(modifier = contentModifier.fillMaxSize(), contentAlignment = Alignment.Center) {

                        CircularProgressIndicator()

                    }

                } else {

                    KardexList(state.kardexRows, bottomPadding, contentModifier)

                }

            }

            ReportesTab.PRODUCTOS -> {

                if (state.loading && state.productRows.isEmpty()) {

                    Box(modifier = contentModifier.fillMaxSize(), contentAlignment = Alignment.Center) {

                        CircularProgressIndicator()

                    }

                } else {

                    ProductsList(state.productRows, currency, bottomPadding, contentModifier)

                }

            }

            ReportesTab.VENTAS -> {

                if (state.loading && state.salesList.isEmpty()) {

                    Box(modifier = contentModifier.fillMaxSize(), contentAlignment = Alignment.Center) {

                        CircularProgressIndicator()

                    }

                } else {

                    SalesDocumentsList(

                        sales = state.salesList,

                        subTab = state.salesSubTab,

                        summary = state.listSummary,

                        paymentMethodFilter = state.paymentMethodFilter,

                        paymentMethodNames = state.paymentMethodNames,

                        exportBusy = state.exportBusy,

                        allowsExport = state.allowsReportExport,

                        onExport = { format -> viewModel.export(context, format) },

                        onLockedExport = onNavigateToSubscription,

                        loadingMore = state.loading && state.salesList.isNotEmpty(),

                        currency = currency,

                        bottomPadding = bottomPadding,

                        onLoadMore = viewModel::loadMoreSales,

                        modifier = contentModifier,

                    )

                }

            }

            ReportesTab.VALORIZACION -> ValorizacionPanel(
                onNavigateToSubscription = onNavigateToSubscription,
                onShowMessage = onShowMessage,
                modifier = contentModifier,
            )

            ReportesTab.CONTEO -> ConteoPanel(onShowMessage = onShowMessage, modifier = contentModifier)

            ReportesTab.VENDIDOS -> VendidosPanel(
                onNavigateToSubscription = onNavigateToSubscription,
                onShowMessage = onShowMessage,
                modifier = contentModifier,
            )

            ReportesTab.RECETAS -> {

                when (state.recetasSubTab) {

                    RecetasSubTab.MARGEN -> {

                        if (state.loading && state.plateMarginRows.isEmpty()) {

                            Box(modifier = contentModifier.fillMaxSize(), contentAlignment = Alignment.Center) {

                                CircularProgressIndicator()

                            }

                        } else {

                            PlateMarginList(state.plateMarginRows, currency, bottomPadding, contentModifier)

                        }

                    }

                    RecetasSubTab.STOCK -> {

                        if (state.loading && state.lowStockInsumos.isEmpty()) {

                            Box(modifier = contentModifier.fillMaxSize(), contentAlignment = Alignment.Center) {

                                CircularProgressIndicator()

                            }

                        } else {

                            LowStockInsumosList(state.lowStockInsumos, bottomPadding, contentModifier)

                        }

                    }

                }

            }

        }

    }

}



@Composable

private fun RecetasReportFilters(
    state: ReportesUiState,
    onFromDate: (String) -> Unit,
    onToDate: (String) -> Unit,
    onBranch: (Int?) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
        verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs),
    ) {
        if (state.branches.size > 1) {
            val branchOptions = listOf(BendeySelectOption(-1, "Todas las sucursales")) +
                state.branches.map { BendeySelectOption(it.id, it.name) }
            BendeySearchableSelect(
                options = branchOptions,
                selectedId = state.branchId ?: -1,
                onSelect = { id -> onBranch(if (id == -1) null else id) },
                label = "Sucursal",
                placeholder = "Buscar sucursal…",
            )
        }
        if (state.recetasSubTab == RecetasSubTab.MARGEN) {
            Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {
                BendeyTextField(
                    value = state.fromDate,
                    onValueChange = onFromDate,
                    label = "Desde",
                    modifier = Modifier.weight(1f),
                )
                BendeyTextField(
                    value = state.toDate,
                    onValueChange = onToDate,
                    label = "Hasta",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}



@Composable
private fun PlateMarginList(
    rows: List<com.bendey.restaurant.core.domain.production.PlateMarginRow>,
    currency: NumberFormat,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    if (rows.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "Sin ventas de platos en este período.",
                color = BendeyColors.OnSurfaceVariant,
            )
        }
        return
    }
    BendeyLazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(
            start = BendeySpacing.md,
            end = BendeySpacing.md,
            top = BendeySpacing.sm,
            bottom = BendeySpacing.md + bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
    ) {
        items(rows, key = { it.productId }) { row ->
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(row.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(currency.format(row.margin), fontWeight = FontWeight.Bold, color = BendeyColors.Primary)
                }
                Text(
                    "${row.qtySold} vendidos · Ingreso ${currency.format(row.revenue)} · Costo ${currency.format(row.cost)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
        }
    }
}



@Composable
private fun LowStockInsumosList(
    rows: List<com.bendey.restaurant.core.domain.production.LowStockInsumo>,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    if (rows.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "Ningún producto está por debajo de su stock mínimo.",
                color = BendeyColors.OnSurfaceVariant,
            )
        }
        return
    }
    BendeyLazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(
            start = BendeySpacing.md,
            end = BendeySpacing.md,
            top = BendeySpacing.sm,
            bottom = BendeySpacing.md + bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
    ) {
        items(rows, key = { it.productId }) { row ->
            val tipo = if (row.productType == "comercial") "Comercial" else "Insumo"
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(row.name, fontWeight = FontWeight.SemiBold)
                Text(
                    "${row.code} · $tipo · Stock: ${row.quantity} ${row.unit} · Mín: ${row.minStock}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.Error,
                )
            }
        }
    }
}



@Composable

private fun ReportFilters(

    state: ReportesUiState,

    onFromDate: (String) -> Unit,

    onToDate: (String) -> Unit,

    onBranch: (Int?) -> Unit,

    onCategory: (Int?) -> Unit,

    onProductQ: (String) -> Unit,

    onRefNotesQ: (String) -> Unit,

    onStockLessThan: (String) -> Unit,

) {

    val wideFilters = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
    Column(

        modifier = Modifier

            .fillMaxWidth()

            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),

        verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs),

    ) {

        if (state.tab == ReportesTab.KARDEX) {

            Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {

                BendeyTextField(

                    value = state.fromDate,

                    onValueChange = onFromDate,

                    label = "Desde",

                    modifier = Modifier.weight(1f),

                )

                BendeyTextField(

                    value = state.toDate,

                    onValueChange = onToDate,

                    label = "Hasta",

                    modifier = Modifier.weight(1f),

                )
                // Tablet: los cuatro filtros del kardex en una fila; apilados la lista empezaba abajo (4-dic).
                if (wideFilters) {
                    BendeyTextField(value = state.productQ, onValueChange = onProductQ, label = "Buscar producto", modifier = Modifier.weight(1.4f))
                    BendeyTextField(value = state.refNotesQ, onValueChange = onRefNotesQ, label = "Referencia o notas", modifier = Modifier.weight(1.4f))
                }

            }

        }

        if (state.branches.size > 1) {

            val branchOptions = listOf(BendeySelectOption(-1, "Todas las sucursales")) +

                state.branches.map { BendeySelectOption(it.id, it.name) }

            BendeySearchableSelect(

                options = branchOptions,

                selectedId = state.branchId ?: -1,

                onSelect = { id -> onBranch(if (id == -1) null else id) },

                label = "Sucursal",

                placeholder = "Buscar sucursal…",

            )

        }

        when (state.tab) {

            ReportesTab.KARDEX -> {

                if (!wideFilters) BendeyTextField(value = state.productQ, onValueChange = onProductQ, label = "Buscar producto")

                if (!wideFilters) BendeyTextField(value = state.refNotesQ, onValueChange = onRefNotesQ, label = "Referencia o notas")

            }

            ReportesTab.PRODUCTOS -> {

                val categoryOptions = listOf(BendeySelectOption(-1, "Todas las categorías")) +

                    state.categories.map { BendeySelectOption(it.id, it.name) }

                BendeySearchableSelect(

                    options = categoryOptions,

                    selectedId = state.categoryId ?: -1,

                    onSelect = { id -> onCategory(if (id == -1) null else id) },

                    label = "Categoría",

                    placeholder = "Buscar categoría…",

                )

                BendeyTextField(value = state.productQ, onValueChange = onProductQ, label = "Buscar producto")

                BendeyTextField(value = state.stockLessThan, onValueChange = onStockLessThan, label = "Stock menor a")

            }

            ReportesTab.VENTAS -> Unit

            ReportesTab.RECETAS, ReportesTab.VALORIZACION, ReportesTab.CONTEO, ReportesTab.VENDIDOS -> Unit

        }

    }

}



@OptIn(ExperimentalMaterial3Api::class)

@Composable

private fun SalesReportFilters(

    state: ReportesUiState,

    onFromDate: (String) -> Unit,

    onToDate: (String) -> Unit,

    onSearchChange: (String) -> Unit,

    onPaymentMethodChange: (String) -> Unit,

    onBillingStatusChange: (String) -> Unit,

) {

    Column(

        modifier = Modifier

            .fillMaxWidth()

            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),

        verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs),

    ) {

        Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {

            BendeyTextField(

                value = state.salesQuery,

                onValueChange = onSearchChange,

                label = "Buscar nº…",

                modifier = Modifier.weight(1f),

            )

            if (state.salesSubTab == SalesReportSubTab.DOCUMENTOS) {

                ReportFilterDropdown(

                    label = "Estado ${LabelKey.TAX_AUTHORITY.text}",

                    value = state.billingStatusFilter,

                    options = listOf("" to "Todos") + BILLING_FILTER_STATUSES.map { it to billingStatusLabel(it) },

                    onSelect = onBillingStatusChange,

                    modifier = Modifier.weight(1f),

                )

            }

        }

        Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {

            ReportFilterDropdown(

                label = "Método",

                value = state.paymentMethodFilter,

                options = listOf("" to "Todos") +

                    state.paymentMethods.map { it.code to it.name },

                onSelect = onPaymentMethodChange,

                modifier = Modifier.weight(1.5f),

            )

            BendeyTextField(

                value = state.fromDate,

                onValueChange = onFromDate,

                label = "Desde",

                modifier = Modifier.weight(1f),

            )

            BendeyTextField(

                value = state.toDate,

                onValueChange = onToDate,

                label = "Hasta",

                modifier = Modifier.weight(1f),

            )

        }

    }

}



@OptIn(ExperimentalMaterial3Api::class)

@Composable

// Antes: ExposedDropdownMenuBox propio, mismo caso exacto que el FilterDropdown que ya se migró
// en Ventas — select fijo sin búsqueda, encaja directo en BendeySimpleSelect.
private fun ReportFilterDropdown(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BendeySimpleSelect(
        options = options.map { (code, text) -> BendeyOption(code, text) },
        selectedValue = value,
        onSelect = onSelect,
        label = label,
        placeholder = label,
        modifier = modifier,
    )
}



@Composable

private fun KardexList(

    rows: List<com.bendey.restaurant.core.domain.inventory.StockMovementItem>,

    bottomPadding: androidx.compose.ui.unit.Dp,

    modifier: Modifier = Modifier,

) {

    val listState = rememberLazyListState()

    BendeyLazyColumn(

        modifier = modifier.fillMaxSize(),

        state = listState,

        contentPadding = PaddingValues(

            start = BendeySpacing.md,

            end = BendeySpacing.md,

            top = BendeySpacing.sm,

            bottom = BendeySpacing.md + bottomPadding,

        ),

        verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),

    ) {

        items(rows, key = { it.id }) { row ->

            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {

                Text(row.productName.orEmpty(), fontWeight = FontWeight.SemiBold)

                Text("${TenantDateTime.formatDateTimeOrRaw(row.createdAt)} · ${movementTypeLabel(row.type)} · ${kardexQtyLabel(row.quantity)}", style = MaterialTheme.typography.bodySmall)

                Text(row.notes.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)

            }

        }

    }

}



@Composable

private fun ProductsList(

    rows: List<com.bendey.restaurant.core.domain.products.ProductReportItem>,

    currency: NumberFormat,

    bottomPadding: androidx.compose.ui.unit.Dp,

    modifier: Modifier = Modifier,

) {

    val listState = rememberLazyListState()

    BendeyLazyColumn(

        modifier = modifier.fillMaxSize(),

        state = listState,

        contentPadding = PaddingValues(

            start = BendeySpacing.md,

            end = BendeySpacing.md,

            top = BendeySpacing.sm,

            bottom = BendeySpacing.md + bottomPadding,

        ),

        verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),

    ) {

        items(rows, key = { it.id }) { row ->

            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {

                Text(row.name, fontWeight = FontWeight.SemiBold)

                Text("${row.code} · ${currency.format(row.salePrice)}", style = MaterialTheme.typography.bodySmall)

                if (row.manageStock) {

                    Text(

                        "Stock: ${row.stockTotal} · Mín: ${row.minStock}",

                        style = MaterialTheme.typography.bodySmall,

                        color = BendeyColors.OnSurfaceVariant,

                    )

                }

            }

        }

    }

}



@Composable

private fun SalesDocumentsList(

    sales: List<SaleSummary>,

    subTab: SalesReportSubTab,

    summary: SaleListSummary,

    paymentMethodFilter: String,

    paymentMethodNames: Map<String, String>,

    exportBusy: String?,

    onExport: (String) -> Unit,

    allowsExport: Boolean = true,

    onLockedExport: () -> Unit = {},

    loadingMore: Boolean,

    currency: NumberFormat,

    bottomPadding: androidx.compose.ui.unit.Dp,

    onLoadMore: () -> Unit,

    modifier: Modifier = Modifier,

) {

    val listState = rememberLazyListState()



    LaunchedEffect(listState, sales.size) {

        snapshotFlow {

            val layoutInfo = listState.layoutInfo

            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0

            lastVisible >= layoutInfo.totalItemsCount - 3

        }

            .distinctUntilChanged()

            .collect { nearEnd ->

                if (nearEnd) onLoadMore()

            }

    }



    BendeyLazyColumn(

        modifier = modifier.fillMaxSize(),

        state = listState,

        contentPadding = PaddingValues(

            start = BendeySpacing.md,

            end = BendeySpacing.md,

            top = BendeySpacing.xs,

            bottom = BendeySpacing.md + bottomPadding,

        ),

        verticalArrangement = Arrangement.spacedBy(BendeySpacing.sm),

    ) {

        if (summary.paymentTotals.isNotEmpty()) {

            item(key = "sales-summary") {

                SalesPaymentSummaryRow(

                    summary = summary,

                    paymentMethodNames = paymentMethodNames,

                    currency = currency,

                    modifier = Modifier.padding(bottom = BendeySpacing.xxs),

                )

            }

        }

        item(key = "sales-export") {

            BendeyExportActionsRow(

                allowsExport = allowsExport,

                exportBusy = exportBusy,

                onExportPdf = { onExport("pdf") },

                onExportExcel = { onExport("excel") },

                onLockedClick = onLockedExport,

                pdfLabel = "PDF",

                excelLabel = "Excel",

                pdfBusyLabel = "Exportando…",

                excelBusyLabel = "Exportando…",

            )

        }

        if (sales.isEmpty()) {

            item(key = "sales-empty") {

                Box(

                    modifier = Modifier

                        .fillMaxWidth()

                        .padding(vertical = BendeySpacing.xl),

                    contentAlignment = Alignment.Center,

                ) {

                    Text(

                        "No hay comprobantes para los filtros seleccionados.",

                        color = BendeyColors.OnSurfaceVariant,

                    )

                }

            }

        } else {

            items(sales, key = { it.id }) { sale ->

                SalesDocumentRow(

                    sale = sale,

                    showBillingStatus = subTab == SalesReportSubTab.DOCUMENTOS,

                    paymentMethodFilter = paymentMethodFilter,

                    paymentMethodNames = paymentMethodNames,

                    currency = currency,

                )

            }

        }

        if (loadingMore) {

            item(key = "sales-loading-more") {

                Box(

                    modifier = Modifier.fillMaxWidth().padding(BendeySpacing.md),

                    contentAlignment = Alignment.Center,

                ) {

                    CircularProgressIndicator()

                }

            }

        }

    }

}



@Composable

private fun SalesDocumentRow(

    sale: SaleSummary,

    showBillingStatus: Boolean,

    paymentMethodFilter: String,

    paymentMethodNames: Map<String, String>,

    currency: NumberFormat,

) {

    Column(

        modifier = Modifier

            .fillMaxWidth()

            .padding(vertical = 4.dp),

        verticalArrangement = Arrangement.spacedBy(2.dp),

    ) {

        Row(

            modifier = Modifier.fillMaxWidth(),

            horizontalArrangement = Arrangement.SpaceBetween,

            verticalAlignment = Alignment.Top,

        ) {

            Column(modifier = Modifier.weight(1f)) {

                Text(

                    "${sale.docType} ${sale.displayNumber}".trim(),

                    fontWeight = FontWeight.SemiBold,

                )

                Text(

                    sale.issueDate.take(10),

                    style = MaterialTheme.typography.bodySmall,

                    color = BendeyColors.OnSurfaceVariant,

                )

                sale.contactName?.let {

                    Text(it, style = MaterialTheme.typography.bodySmall)

                }

            }

            Column(horizontalAlignment = Alignment.End) {

                Text(currency.format(sale.total), fontWeight = FontWeight.Bold)

                val statusLabel = if (isSaleCancelled(sale.status)) "Anulada" else saleStatusLabel(sale.status)

                BendeyStatusChip(
                    label = statusLabel,
                    accentColor = if (isSaleCancelled(sale.status)) BendeyColors.Error else BendeyColors.Success,
                )

            }

        }

        Text(

            formatPaymentsCompact(sale, paymentMethodNames),

            style = MaterialTheme.typography.bodySmall,

            color = BendeyColors.OnSurfaceVariant,

        )

        if (paymentMethodFilter.isNotBlank()) {

            val filteredLabel = salePaymentMethodLabel(paymentMethodFilter, paymentMethodNames)

            Text(

                "$filteredLabel: ${currency.format(sumPaymentsForMethod(sale, paymentMethodFilter))} · " +

                    "Otros: ${formatOtherPaymentMethods(sale, paymentMethodFilter, paymentMethodNames)}",

                style = MaterialTheme.typography.labelSmall,

                color = BendeyColors.Primary,

            )

        }

        if (showBillingStatus) {

            BendeyStatusChip(
                label = billingStatusLabel(sale.billingStatus),
                accentColor = BendeyColors.OnSurfaceVariant,
            )

        }

    }

}


