package com.bendey.restaurant.feature.productos

import com.bendey.restaurant.core.domain.products.CatalogSection
import com.bendey.restaurant.core.ui.components.rememberDiscardGuard
import com.bendey.restaurant.core.ui.components.CatalogSectionNav
import com.bendey.restaurant.core.ui.layout.BendeyContentWidth
import com.bendey.restaurant.core.ui.layout.bendeyCenteredMaxWidth
import com.bendey.restaurant.core.domain.locale.Money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ToggleOff
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.UploadFile
import com.bendey.restaurant.core.ui.components.ProductImportDialog
import com.bendey.restaurant.core.ui.components.BendeyActiveFilter
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyFilterBar
import com.bendey.restaurant.core.ui.components.BendeyFilterSheet
import com.bendey.restaurant.core.ui.components.BendeyIconButton
import com.bendey.restaurant.core.ui.components.BendeyListRow
import com.bendey.restaurant.core.ui.components.BendeyListRowAction
import com.bendey.restaurant.core.ui.components.BendeyListRowSubtitle
import com.bendey.restaurant.core.ui.components.BendeyListRowTitle
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyListPlaceholder
import com.bendey.restaurant.core.domain.copy.EmptyStatesCopy
import com.bendey.restaurant.core.domain.copy.ListStateDecider
import com.bendey.restaurant.core.domain.copy.showsPlaceholder
import com.bendey.restaurant.core.ui.components.BendeyHorizontalScrollRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.bendey.restaurant.core.domain.catalog.resolvePublicAssetUrl
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.components.BendeyManagementCard
import com.bendey.restaurant.core.designsystem.components.BendeyStatusChip
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.ui.components.BendeyQuickImageThumb
import com.bendey.restaurant.core.domain.model.BranchBrief
import com.bendey.restaurant.core.domain.products.CategoryItem
import com.bendey.restaurant.core.domain.catalog.PreparationAreaItem
import com.bendey.restaurant.core.domain.products.ProductFormInput
import com.bendey.restaurant.core.domain.products.ProductItem
import com.bendey.restaurant.core.domain.products.ProductType
import com.bendey.restaurant.core.domain.products.ProductosTab
import com.bendey.restaurant.core.ui.components.BendeySnackMessage
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeySearchableSelect
import com.bendey.restaurant.core.ui.components.BendeySelectOption
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.components.BendeyLazyColumn
import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar
import com.bendey.restaurant.core.ui.layout.BendeyFlexibleContentSlot
import com.bendey.restaurant.core.ui.layout.BendeyListScreenLayout
import com.bendey.restaurant.core.ui.layout.rememberBendeyBottomBarScrollPadding
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductosScreen(
    onBack: (() -> Unit)? = null,
    onOpenModificadores: () -> Unit = {},
    onOpenAreasPreparacion: () -> Unit = {},
    onOpenCombos: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    openCategorias: Boolean = false,
    onCategoriasOpened: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ProductosViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currency = Money.currencyFormat()

    LaunchedEffect(openCategorias) {
        if (openCategorias) {
            viewModel.selectTab(ProductosTab.CATEGORIAS)
            onCategoriasOpened()
        }
    }

    BendeySnackMessage(
        message = state.snackMessage,
        onShow = onShowMessage,
        onConsume = viewModel::consumeSnackMessage,
    )

    BendeyListScreenLayout(
            modifier = modifier.fillMaxSize().bendeyCenteredMaxWidth(BendeyContentWidth.List),
            isRefreshing = state.loading && state.products.isEmpty() && state.tab == ProductosTab.PRODUCTOS,
            onRefresh = {
                if (state.tab == ProductosTab.PRODUCTOS) viewModel.refreshProducts() else viewModel.loadCategories()
            },
            header = {
                BendeyScreenToolbar(
                    title = "Catálogo",
                    onBack = onBack,
                    subtitle = when (state.tab) {
                        ProductosTab.PRODUCTOS -> if (state.total == 1) "1 producto" else "${state.total} productos"
                        ProductosTab.CATEGORIAS -> if (state.categories.size == 1) "1 categoría" else "${state.categories.size} categorías"
                    },
                    actions = {
                        if (state.tab == ProductosTab.PRODUCTOS) {
                            BendeyIconButton(
                                onClick = viewModel::openImportDialog,
                                icon = Icons.Default.UploadFile,
                                contentDescription = "Importar Excel",
                            )
                        }
                        BendeyIconButton(
                            onClick = {
                                if (state.tab == ProductosTab.PRODUCTOS) viewModel.refreshProducts()
                                else viewModel.loadCategories()
                            },
                            icon = Icons.Default.Refresh,
                            contentDescription = "Actualizar",
                        )
                        if (state.tab == ProductosTab.PRODUCTOS) {
                            BendeyIconButton(
                                onClick = viewModel::openCreateProduct,
                                icon = Icons.Default.Add,
                                contentDescription = "Nuevo producto",
                            )
                        } else {
                            BendeyIconButton(
                                onClick = viewModel::openCreateCategory,
                                icon = Icons.Default.Add,
                                contentDescription = "Nueva categoría",
                            )
                        }
                    },
                )
                CatalogSectionNav(
                    current = when (state.tab) {
                        ProductosTab.PRODUCTOS -> CatalogSection.PRODUCTOS
                        ProductosTab.CATEGORIAS -> CatalogSection.CATEGORIAS
                    },
                    onOpenProductos = { viewModel.selectTab(ProductosTab.PRODUCTOS) },
                    onOpenCategorias = { viewModel.selectTab(ProductosTab.CATEGORIAS) },
                    onOpenModificadores = onOpenModificadores,
                    onOpenAreasPreparacion = onOpenAreasPreparacion,
                    onOpenCombos = onOpenCombos,
                )
            },
        ) { contentModifier ->
            when (state.tab) {
                ProductosTab.PRODUCTOS -> ProductsTabContent(
                    state = state,
                    currency = currency,
                    assetsBaseUrl = viewModel.tenantBaseUrl,
                    error = state.error?.takeIf { !state.productFormOpen },
                    banner = {
                        SampleMenuBanner(
                            hasProducts = state.products.isNotEmpty(),
                            onChanged = {
                                viewModel.refreshProducts()
                                viewModel.loadCategories()
                            },
                        )
                    },
                    onSearch = viewModel::setSearchQuery,
                    onCategoryFilter = viewModel::setCategoryFilter,
                    onBranchFilter = viewModel::setBranchFilter,
                    onProductTypeFilter = viewModel::setProductTypeFilter,
                    onShowInactiveChange = viewModel::setShowInactive,
                    onEdit = viewModel::openEditProduct,
                    onDelete = viewModel::requestDeleteProduct,
                    onToggleActive = viewModel::toggleProductActive,
                    onAdjustStock = viewModel::openStockAdjustment,
                    onMenuChannel = viewModel::openMenuChannel,
                    onLoadMore = viewModel::loadMoreProducts,
                    onQuickImagePicked = viewModel::uploadQuickProductImage,
                    onRetry = viewModel::refreshProducts,
                    onCreate = viewModel::openCreateProduct,
                    modifier = contentModifier,
                )
                ProductosTab.CATEGORIAS -> CategoriesTabContent(
                    categories = state.categories,
                    loading = state.loading,
                    error = state.error?.takeIf { !state.categoryFormOpen },
                    onEdit = viewModel::openEditCategory,
                    onDelete = viewModel::requestDeleteCategory,
                    onRetry = viewModel::loadCategories,
                    onCreate = viewModel::openCreateCategory,
                    modifier = contentModifier,
                )
            }
        }

    if (state.productFormOpen) {
        ProductFormDialog(
            form = state.productForm,
            categories = state.categories,
            preparationAreas = state.preparationAreas,
            modifierGroups = state.modifierGroups,
            tenantBaseUrl = viewModel.tenantBaseUrl,
            loading = state.actionLoading,
            error = state.error?.takeIf { !state.categoryFormOpen },
            isEditing = state.editingProductId != null,
            placeBranches = state.placeBranches,
            editingProductId = state.editingProductId,
            recipeDraft = state.recipeDraft,
            onDismiss = viewModel::dismissProductForm,
            onFormChange = viewModel::updateProductForm,
            onToggleModifierGroup = viewModel::toggleModifierGroup,
            onImagePicked = viewModel::setPendingImage,
            onSaveRecipeDraft = viewModel::setRecipeDraft,
            onCreateCategory = viewModel::openCreateCategory,
            onSave = viewModel::saveProduct,
        )
    }

    ProductImportDialog(
        open = state.importDialogOpen,
        validation = state.importValidation,
        progress = state.importProgress,
        loading = state.importLoading,
        error = state.error?.takeIf { state.importDialogOpen },
        onDismiss = viewModel::dismissImportDialog,
        onFilePicked = viewModel::validateImportFile,
        onImport = viewModel::runImport,
        onDownloadSimpleTemplate = viewModel::getSimpleImportTemplateBytes,
        onDownloadAdvancedTemplate = viewModel::getImportTemplateBytes,
        onDownloadError = { message -> viewModel.showSnackMessage(message) },
    )

    if (state.categoryFormOpen) {
        CategoryFormDialog(
            form = state.categoryForm,
            loading = state.actionLoading,
            error = state.error,
            isEditing = state.editingCategoryId != null,
            onDismiss = viewModel::dismissCategoryForm,
            onFormChange = viewModel::updateCategoryForm,
            onSave = viewModel::saveCategory,
        )
    }

    if (state.elsewhereProduct != null) {
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissElsewhereProduct,
            title = "Ese código ya existe",
            message = "${state.elsewhereMessage} Puedes mostrar ese producto aquí en vez de crear otro.",
            onConfirm = viewModel::showElsewhereProductHere,
            confirmText = "Mostrarlo aquí",
            dismissText = "Cambiar el código",
        )
    }

    state.categoryHideWarning?.let { message ->
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissCategoryHideWarning,
            title = "Tiene productos a la vista",
            message = "$message ¿Ocultarlos también en Bendey? Aquí seguirán igual.",
            onConfirm = viewModel::confirmCategoryHideWarning,
            confirmText = "Ocultar todo",
        )
    }

    state.comboWarning?.let { message ->
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissComboWarning,
            title = "Este producto va en combos",
            message = message,
            onConfirm = viewModel::confirmComboWarning,
            confirmText = "Guardar igual",
        )
    }

    state.deleteBlockedMessage?.let { message ->
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissDeleteBlocked,
            title = { Text("Este producto está en uso") },
            text = { Text(message) },
            confirmButton = {
                BendeyPrimaryButton(text = "Entendido", onClick = viewModel::dismissDeleteBlocked, fillWidth = false)
            },
        )
    }

    state.deleteProductId?.let {
        ConfirmDeleteDialog(
            title = "Eliminar producto",
            message = "¿Eliminar este producto del catálogo?",
            onDismiss = viewModel::dismissDeleteProduct,
            onConfirm = viewModel::confirmDeleteProduct,
        )
    }

    state.deleteCategoryId?.let {
        ConfirmDeleteDialog(
            title = "Eliminar categoría",
            message = "¿Eliminar esta categoría?",
            onDismiss = viewModel::dismissDeleteCategory,
            onConfirm = viewModel::confirmDeleteCategory,
        )
    }

    state.stockAdjustment?.let { adjustment ->
        StockAdjustmentDialog(
            form = adjustment,
            branches = state.branches,
            loading = state.adjustmentLoading,
            error = state.error?.takeIf { state.stockAdjustment != null },
            onDismiss = viewModel::dismissStockAdjustment,
            onFormChange = viewModel::updateStockAdjustment,
            onConfirm = viewModel::confirmStockAdjustment,
        )
    }

    state.menuChannelForm?.let { form ->
        MenuChannelDialog(
            form = form,
            loading = state.menuChannelLoading,
            error = state.error?.takeIf { state.menuChannelForm != null },
            onDismiss = viewModel::dismissMenuChannel,
            onFormChange = viewModel::updateMenuChannelForm,
            onConfirm = viewModel::confirmMenuChannel,
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ProductsTabContent(
    state: ProductosUiState,
    currency: NumberFormat,
    assetsBaseUrl: String?,
    error: String?,
    selectedProductId: Int? = null,
    banner: @Composable () -> Unit = {},
    onSearch: (String) -> Unit,
    onCategoryFilter: (Int?) -> Unit,
    onBranchFilter: (Int?) -> Unit,
    onProductTypeFilter: (String) -> Unit,
    onShowInactiveChange: (Boolean) -> Unit,
    onEdit: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onToggleActive: (Int) -> Unit,
    onAdjustStock: (ProductItem) -> Unit,
    onMenuChannel: (ProductItem) -> Unit,
    onLoadMore: () -> Unit,
    onQuickImagePicked: suspend (Int, ByteArray, String) -> Unit,
    onRetry: () -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomScrollPadding = rememberBendeyBottomBarScrollPadding()
    val listState = rememberLazyListState()
    var filterSheetOpen by remember { mutableStateOf(false) }
    val categoryOptions = remember(state.categories) {
        listOf(BendeySelectOption(-1, "Todas las categorías")) +
            state.categories.map { BendeySelectOption(it.id, it.name) }
    }
    val selectedCategoryName = state.categoryFilterId?.let { id -> state.categories.firstOrNull { it.id == id }?.name }
    val selectedBranchName = state.branchFilterId?.let { id -> state.branches.firstOrNull { it.id == id }?.name }
    val activeFilters = buildList {
        selectedCategoryName?.let {
            add(BendeyActiveFilter(key = "category", label = "Categoría: $it", onRemove = { onCategoryFilter(null) }))
        }
        selectedBranchName?.let {
            add(BendeyActiveFilter(key = "branch", label = "Sucursal: $it", onRemove = { onBranchFilter(null) }))
        }
    }
    val viewState = ListStateDecider.decide(
        state.loading, error, state.products.size,
        state.searchQuery.isNotBlank() || activeFilters.isNotEmpty() || state.showInactive,
    )
    Column(modifier = modifier.fillMaxSize()) {
        banner()
        error?.takeIf { !viewState.showsPlaceholder }?.let {
            Text(it, color = BendeyColors.Error, modifier = Modifier.padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs))
        }
        // Antes: buscador+categoría en una fila, tipo+inactivos en otra, y sucursales en una
        // tercera — hasta ~34% de la pantalla (auditoría 2026). "Productos"/"Insumos"/"Solo
        // inactivos" ya eran exactamente 3 chips (el límite recomendado) así que se quedan como
        // filtros primarios; Categoría y Sucursal — que pueden crecer sin límite — se movieron a
        // "Más filtros", con su selección visible como chip removible.
        BendeyFilterBar(
            modifier = Modifier.padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
            searchQuery = state.searchQuery,
            onSearchQueryChange = onSearch,
            searchPlaceholder = "Buscar productos",
            primaryFilters = {
                BendeyFilterChip(
                    selected = state.productTypeFilter == "non_insumo",
                    onClick = { onProductTypeFilter("non_insumo") },
                    text = "De venta",
                )
                BendeyFilterChip(
                    selected = state.productTypeFilter == "insumo",
                    onClick = { onProductTypeFilter("insumo") },
                    text = "Insumos",
                )
                BendeyFilterChip(
                    selected = state.showInactive,
                    onClick = { onShowInactiveChange(!state.showInactive) },
                    text = "Solo inactivos",
                )
            },
            onMoreFiltersClick = { filterSheetOpen = true },
            moreFiltersActiveCount = activeFilters.size,
            activeFilters = activeFilters,
        )
        BendeyFlexibleContentSlot {
            if (viewState.showsPlaceholder) {
                BendeyListPlaceholder(
                    viewState = viewState,
                    emptyCopy = EmptyStatesCopy.productos,
                    onRetry = onRetry,
                    onCreate = onCreate,
                    onClearFilters = {
                        onSearch("")
                        onCategoryFilter(null)
                        onBranchFilter(null)
                        onShowInactiveChange(false)
                    },
                    modifier = Modifier.align(Alignment.TopStart),
                )
            } else {
                BendeyLazyColumn(
                    modifier = it,
                    state = listState,
                    contentPadding = PaddingValues(
                        start = BendeySpacing.md,
                        end = BendeySpacing.md,
                        top = BendeySpacing.md,
                        bottom = BendeySpacing.md + bottomScrollPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                ) {
                    items(state.products, key = { it.id }) { product ->
                        ProductRow(
                            product = product,
                            stockQty = state.stockByProductId[product.id],
                            currency = currency,
                            assetsBaseUrl = assetsBaseUrl,
                            selected = product.id == selectedProductId,
                            onEdit = { onEdit(product.id) },
                            onDelete = { onDelete(product.id) },
                            onToggleActive = { onToggleActive(product.id) },
                            onAdjustStock = { onAdjustStock(product) },
                            onMenuChannel = { onMenuChannel(product) },
                            onImagePicked = { bytes, mime -> onQuickImagePicked(product.id, bytes, mime) },
                        )
                    }
                    if (state.hasMore) {
                        item {
                            BendeyPrimaryButton(
                                text = if (state.loading) "Cargando…" else "Cargar más",
                                onClick = onLoadMore,
                                enabled = !state.loading,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
    if (filterSheetOpen) {
        BendeyFilterSheet(
            onDismissRequest = { filterSheetOpen = false },
            onApply = { filterSheetOpen = false },
            title = "Más filtros",
            onClear = if (state.categoryFilterId != null || state.branchFilterId != null) {
                {
                    onCategoryFilter(null)
                    onBranchFilter(null)
                }
            } else {
                null
            },
        ) {
            BendeySearchableSelect(
                options = categoryOptions,
                selectedId = state.categoryFilterId ?: -1,
                onSelect = { id -> onCategoryFilter(if (id == -1) null else id) },
                label = "Categoría",
                placeholder = "Categoría",
            )
            if (state.branches.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs)) {
                    Text(
                        text = "Sucursal",
                        style = MaterialTheme.typography.labelMedium,
                        color = BendeyColors.OnSurfaceVariant,
                    )
                    BendeyHorizontalScrollRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                    ) {
                        BendeyFilterChip(
                            selected = state.branchFilterId == null,
                            onClick = { onBranchFilter(null) },
                            text = "Todas sucursales",
                        )
                        state.branches.forEach { branch ->
                            BendeyFilterChip(
                                selected = state.branchFilterId == branch.id,
                                onClick = { onBranchFilter(branch.id) },
                                label = { Text(branch.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductRow(
    product: ProductItem,
    stockQty: Double?,
    currency: NumberFormat,
    assetsBaseUrl: String?,
    selected: Boolean = false,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleActive: () -> Unit,
    onAdjustStock: () -> Unit,
    onMenuChannel: () -> Unit,
    onImagePicked: suspend (ByteArray, String) -> Unit,
) {
    val imageUrl = resolvePublicAssetUrl(assetsBaseUrl, product.imageUrl).takeIf { it.isNotBlank() }
    BendeyListRow(
        selected = selected,
        contentPadding = PaddingValues(BendeySpacing.sm),
        leadingContent = {
            BendeyQuickImageThumb(
                imageUrl = imageUrl,
                contentDescription = product.name,
                onImagePicked = onImagePicked,
                size = 60.dp,
            )
        },
        overflowActions = buildList {
            add(BendeyListRowAction(Icons.Default.Edit, "Editar", onEdit))
            if (product.manageStock) {
                add(BendeyListRowAction(Icons.Default.Inventory, "Ajuste de stock", onAdjustStock))
            }
            add(BendeyListRowAction(Icons.Default.MenuBook, "Menú digital", onMenuChannel))
            add(
                BendeyListRowAction(
                    icon = if (product.active) Icons.Default.ToggleOff else Icons.Default.ToggleOn,
                    contentDescription = if (product.active) "Desactivar" else "Activar",
                    onClick = onToggleActive,
                ),
            )
            add(BendeyListRowAction(Icons.Default.Delete, "Eliminar", onDelete, destructive = true))
        },
    ) {
        BendeyListRowTitle(product.name, maxLines = 2)
        val place = listOfNotNull(product.categoryName, product.preparationArea?.name).joinToString(" · ")
        BendeyListRowSubtitle(place.ifEmpty { "Sin categoría" })
        val cost = product.purchasePrice ?: 0.0
        Text(
            // Un ingrediente no se vende: lo que importa es cuánto cuesta.
            when {
                product.productType != ProductType.INSUMO -> currency.format(product.salePrice)
                cost > 0 -> "Cuesta ${currency.format(cost)}"
                else -> "Sin costo"
            },
            fontWeight = FontWeight.Bold,
            color = BendeyColors.Primary,
            modifier = Modifier.padding(top = 2.dp),
        )
        val hasRecipe = product.productType == ProductType.ELABORADO
        if (!product.active || !product.availableForSale || product.manageStock || hasRecipe) {
            Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs), modifier = Modifier.padding(top = 2.dp)) {
                if (!product.active) {
                    BendeyStatusChip(label = "Inactivo", accentColor = BendeyColors.Error)
                }
                // Un ingrediente nunca sale a la venta: avisarlo en cada fila solo estorba.
                if (!product.availableForSale && product.productType != ProductType.INSUMO) {
                    BendeyStatusChip(label = "No está en la carta", accentColor = BendeyColors.Warning)
                }
                if (hasRecipe) {
                    BendeyStatusChip(label = "Con receta", accentColor = BendeyColors.OnSurfaceVariant)
                }
                if (product.manageStock) {
                    val stockLabel = stockQty?.let { qty ->
                        if (qty % 1.0 == 0.0) "Stock: ${qty.toInt()}" else "Stock: $qty"
                    } ?: "Stock"
                    val lowStock = stockQty != null && product.minStock > 0 && stockQty < product.minStock
                    BendeyStatusChip(
                        label = stockLabel,
                        accentColor = if (lowStock) BendeyColors.Warning else BendeyColors.Info,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoriesTabContent(
    categories: List<CategoryItem>,
    loading: Boolean,
    error: String?,
    onEdit: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onRetry: () -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomScrollPadding = rememberBendeyBottomBarScrollPadding()
    val listState = rememberLazyListState()
    val viewState = ListStateDecider.decide(loading, error, categories.size)
    Column(modifier = modifier) {
        error?.takeIf { !viewState.showsPlaceholder }?.let {
            Text(it, color = BendeyColors.Error, modifier = Modifier.padding(BendeySpacing.md))
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (viewState.showsPlaceholder) {
                BendeyListPlaceholder(
                    viewState = viewState,
                    emptyCopy = EmptyStatesCopy.categorias,
                    onRetry = onRetry,
                    onCreate = onCreate,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            } else {
                BendeyLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(
                        start = BendeySpacing.md,
                        end = BendeySpacing.md,
                        top = BendeySpacing.md,
                        bottom = BendeySpacing.md + bottomScrollPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                ) {
                    items(categories, key = { it.id }) { category ->
                        BendeyManagementCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(category.name, fontWeight = FontWeight.SemiBold)
                                    category.description?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
                                    }
                                    if (category.showInErp == true) {
                                        Text("También en Bendey", style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
                                    }
                                }
                                BendeyIconButton(
                                    onClick = { onEdit(category.id) },
                                    icon = Icons.Default.Edit,
                                    contentDescription = "Editar categoría",
                                )
                                BendeyIconButton(
                                    onClick = { onDelete(category.id) },
                                    icon = Icons.Default.Delete,
                                    contentDescription = "Eliminar categoría",
                                    tint = BendeyColors.Error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductFormDialog(
    form: ProductFormInput,
    categories: List<CategoryItem>,
    preparationAreas: List<PreparationAreaItem>,
    modifierGroups: List<com.bendey.restaurant.core.domain.catalog.ModifierGroup>,
    tenantBaseUrl: String?,
    loading: Boolean,
    error: String?,
    isEditing: Boolean,
    placeBranches: List<BranchBrief>,
    editingProductId: Int?,
    recipeDraft: RecipeDraft?,
    onDismiss: () -> Unit,
    onFormChange: ((ProductFormInput) -> ProductFormInput) -> Unit,
    onToggleModifierGroup: (Int) -> Unit,
    onImagePicked: (ByteArray, String) -> Unit,
    onSaveRecipeDraft: (RecipeDraft) -> Unit,
    onCreateCategory: () -> Unit,
    onSave: () -> Unit,
) {
    val initial = remember { form }
    val close = rememberDiscardGuard(hasChanges = form != initial || recipeDraft != null, onDiscard = onDismiss)
    BendeyFormDialog(
        onDismissRequest = close,
        title = if (isEditing) "Editar producto" else "Nuevo producto",
        confirmText = if (loading) "Guardando…" else "Guardar",
        onConfirm = onSave,
        onDismiss = close,
        confirmEnabled = !loading,
        loading = loading,
        enableContentScroll = true,
        validationError = error,
    ) {
        ProductFormFields(
            form = form,
            categories = categories,
            preparationAreas = preparationAreas,
            modifierGroups = modifierGroups,
            tenantBaseUrl = tenantBaseUrl,
            isEditing = isEditing,
            placeBranches = placeBranches,
            editingProductId = editingProductId,
            recipeDraft = recipeDraft,
            onFormChange = onFormChange,
            onToggleModifierGroup = onToggleModifierGroup,
            onImagePicked = onImagePicked,
            onSaveRecipeDraft = onSaveRecipeDraft,
            onCreateCategory = onCreateCategory,
        )
    }
}

@Composable
private fun CategoryFormDialog(
    form: CategoryForm,
    loading: Boolean,
    error: String?,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onFormChange: ((CategoryForm) -> CategoryForm) -> Unit,
    onSave: () -> Unit,
) {
    BendeyFormDialog(
        onDismissRequest = onDismiss,
        title = if (isEditing) "Editar categoría" else "Nueva categoría",
        confirmText = if (loading) "Guardando…" else "Guardar",
        onConfirm = onSave,
        onDismiss = onDismiss,
        confirmEnabled = !loading,
        loading = loading,
        validationError = error,
    ) {
        BendeyTextField(
            value = form.name,
            onValueChange = { value -> onFormChange { it.copy(name = value) } },
            label = "Nombre *",
        )
        BendeyTextField(
            value = form.description,
            onValueChange = { value -> onFormChange { it.copy(description = value) } },
            label = "Descripción",
            singleLine = false,
        )
        form.showInErp?.let { shown ->
            BendeySwitchRow(
                label = "Mostrar en Bendey",
                checked = shown,
                onCheckedChange = { checked -> onFormChange { it.copy(showInErp = checked) } },
            )
            if (shown && form.canShowProducts) {
                BendeySwitchRow(
                    label = "Mostrar también todos sus productos",
                    checked = form.showProducts,
                    onCheckedChange = { checked -> onFormChange { it.copy(showProducts = checked) } },
                )
            }
        }
    }
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    BendeyAlertDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        onConfirm = onConfirm,
        confirmText = "Eliminar",
        destructive = true,
    )
}
