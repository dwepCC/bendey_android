package com.bendey.restaurant.feature.combos

import com.bendey.restaurant.core.domain.catalog.withSelectionMode
import androidx.compose.runtime.remember
import com.bendey.restaurant.core.ui.components.BendeySettingsOptionRow
import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.rememberDiscardGuard
import com.bendey.restaurant.core.ui.components.BendeyDateField
import com.bendey.restaurant.core.ui.components.BendeyDecimalTextField
import com.bendey.restaurant.core.domain.locale.Money

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import com.bendey.restaurant.core.ui.components.BendeyVerticalScrollColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.designsystem.components.BendeySectionTitle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bendey.restaurant.core.ui.components.BendeyHorizontalScrollRow
import com.bendey.restaurant.core.designsystem.components.BendeyManagementCard
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.BranchItem
import com.bendey.restaurant.core.domain.catalog.ComboBranchSetting
import com.bendey.restaurant.core.domain.catalog.ComboEditorTab
import com.bendey.restaurant.core.domain.catalog.ComboFixedItem
import com.bendey.restaurant.core.domain.catalog.ComboFormInput
import com.bendey.restaurant.core.domain.catalog.ComboSlot
import com.bendey.restaurant.core.domain.catalog.ComboSlotOption
import com.bendey.restaurant.core.domain.catalog.ComboType
import com.bendey.restaurant.core.domain.catalog.ModifierSelectionMode
import com.bendey.restaurant.core.domain.pos.COMBO_QUANTITY_MODE_HELP
import com.bendey.restaurant.core.domain.catalog.usesFixed
import com.bendey.restaurant.core.domain.catalog.usesSlots
import com.bendey.restaurant.core.domain.products.ProductItem
import com.bendey.restaurant.core.domain.catalog.resolvePublicAssetUrl
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeyCompactIconButton
import com.bendey.restaurant.core.ui.components.BendeyIconButton
import com.bendey.restaurant.core.ui.components.BendeyNumberField
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyTextField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import java.io.ByteArrayOutputStream

/**
 * Editor de combo — pantalla casi completa (0.96×0.92), con pestañas (ComboEditorTab) y un
 * botón "Guardar" compacto integrado en el propio encabezado en vez de un pie fijo Cancelar/
 * Guardar. [BendeyConfigureFullscreenDialog] no encaja aquí sin forzarlo: su encabezado es solo
 * título+subtítulo y su pie es siempre un Row Cancelar/Confirmar — no tiene lugar para una fila
 * de pestañas fija entre encabezado y contenido. Por eso este editor mantiene su propio
 * Dialog+Surface (mismo tamaño/forma que ya usa BendeyFormDialog en tablet), en vez de forzar un
 * fullscreen genérico que no sabe dónde poner las pestañas. Pendiente, no bloqueante: varios
 * TextButton/IconButton internos de este archivo (selección de producto por slot, filas de
 * sucursal) siguen usando Material3 crudo en vez de BendeyTextButton/BendeyIconButton — se deja
 * documentado para una pasada posterior, no se tocó todo el archivo para minimizar riesgo.
 */
@Composable
fun ComboEditorSheet(
    open: Boolean,
    form: ComboFormInput,
    editorTab: ComboEditorTab,
    branches: List<BranchItem>,
    productSearchQuery: String,
    productSearchResults: List<ProductItem>,
    productSearchLoading: Boolean,
    loading: Boolean,
    error: String?,
    isEditing: Boolean,
    activePicker: ComboProductPickerTarget?,
    tenantBaseUrl: String?,
    onDismiss: () -> Unit,
    onTabChange: (ComboEditorTab) -> Unit,
    onFormChange: ((ComboFormInput) -> ComboFormInput) -> Unit,
    onImagePicked: (ByteArray, String) -> Unit,
    onProductSearchChange: (String) -> Unit,
    onOpenPicker: (ComboProductPickerTarget) -> Unit,
    onClosePicker: () -> Unit,
    onSelectProduct: (ComboProductPickerTarget, ProductItem) -> Unit,
    onAddBranchRow: () -> Unit,
    onSave: () -> Unit,
) {
    if (!open) return

    val initial = remember { form }
    val close = rememberDiscardGuard(hasChanges = form != initial, onDiscard = onDismiss)
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f),
            shape = BendeyShapeTokens.xl,
            color = BendeyColors.Surface,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BendeySpacing.xs, vertical = BendeySpacing.xxs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BendeyIconButton(onClick = close, icon = Icons.Default.Close, contentDescription = "Cerrar")
                    Column(Modifier.weight(1f).padding(end = BendeySpacing.xs)) {
                        Text(
                            if (isEditing) "Editar combo" else "Nuevo combo",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            form.comboType.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = BendeyColors.OnSurfaceVariant,
                        )
                    }
                }

                BendeyHorizontalScrollRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(
                        horizontal = BendeySpacing.md,
                        vertical = BendeySpacing.xxs,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                ) {
                    ComboEditorTab.entries.filter { it != ComboEditorTab.SLOTS || form.comboType.usesSlots() || form.slots.isNotEmpty() }.forEach { tab ->
                        BendeyFilterChip(
                            selected = editorTab == tab,
                            onClick = { onTabChange(tab) },
                            text = tab.label,
                        )
                    }
                }

                BendeyVerticalScrollColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(BendeySpacing.md),
                    verticalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
                ) {
                    when (editorTab) {
                        ComboEditorTab.GENERAL -> GeneralTab(form, tenantBaseUrl, onFormChange, onImagePicked)
                        ComboEditorTab.FIXED -> FixedTab(
                            form = form,
                            activePicker = activePicker,
                            productSearchQuery = productSearchQuery,
                            productSearchResults = productSearchResults,
                            productSearchLoading = productSearchLoading,
                            onFormChange = onFormChange,
                            onProductSearchChange = onProductSearchChange,
                            onOpenPicker = onOpenPicker,
                            onClosePicker = onClosePicker,
                            onSelectProduct = onSelectProduct,
                        )
                        ComboEditorTab.SLOTS -> SlotsTab(
                            form = form,
                            activePicker = activePicker,
                            productSearchQuery = productSearchQuery,
                            productSearchResults = productSearchResults,
                            productSearchLoading = productSearchLoading,
                            onFormChange = onFormChange,
                            onProductSearchChange = onProductSearchChange,
                            onOpenPicker = onOpenPicker,
                            onClosePicker = onClosePicker,
                            onSelectProduct = onSelectProduct,
                        )
                        ComboEditorTab.BRANCHES -> BranchesTab(
                            form = form,
                            branches = branches,
                            onFormChange = onFormChange,
                            onAddBranchRow = onAddBranchRow,
                        )
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(BendeySpacing.md),
                    verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                ) {
                    error?.let {
                        Text(it, color = BendeyColors.Error, style = MaterialTheme.typography.bodySmall)
                    }
                    BendeyPrimaryButton(
                        text = if (loading) "Guardando…" else "Guardar",
                        onClick = onSave,
                        enabled = !loading,
                        modifier = Modifier.heightIn(min = BendeySpacing.touchPrimary),
                    )
                }
            }
        }
    }
}

data class ComboProductPickerTarget(
    val kind: Kind,
    val fixedIndex: Int = -1,
    val slotIndex: Int = -1,
    val optionIndex: Int = -1,
) {
    enum class Kind { FIXED, SLOT_OPTION }
}

@Composable
private fun GeneralTab(
    form: ComboFormInput,
    tenantBaseUrl: String?,
    onFormChange: ((ComboFormInput) -> ComboFormInput) -> Unit,
    onImagePicked: (ByteArray, String) -> Unit,
) {
    ComboImageSection(form, tenantBaseUrl, onImagePicked)
    BendeyTextField(form.name, { v -> onFormChange { it.copy(name = v) } }, "Nombre *")
    BendeyDecimalTextField(form.basePrice, { v -> onFormChange { it.copy(basePrice = v) } }, "Precio *", placeholder = "0.00")
    BendeyTextField(
        form.description,
        { v -> onFormChange { it.copy(description = v) } },
        "Descripción",
        singleLine = false,
    )
    BendeySettingsGroup(title = "¿Cómo es el combo?") {
        ComboType.entries.forEachIndexed { index, type ->
            if (index > 0) BendeySettingsDivider()
            BendeySettingsOptionRow(
                title = type.label,
                subtitle = type.hint,
                selected = form.comboType == type,
                onSelect = { onFormChange { it.copy(comboType = type) } },
            )
        }
    }
    BendeySwitchRow(
        label = "A la venta",
        checked = form.active,
        onCheckedChange = { checked -> onFormChange { it.copy(active = checked) } },
    )
    if (form.comboType.showPromoDates()) {
        BendeyDateField(form.validFrom, { v -> onFormChange { it.copy(validFrom = v) } }, "Vale desde")
        BendeyDateField(form.validTo, { v -> onFormChange { it.copy(validTo = v) } }, "Vale hasta")
        if (form.validFrom.isNotBlank() || form.validTo.isNotBlank()) {
            BendeyTextButton(
                text = "Quitar las fechas",
                onClick = { onFormChange { it.copy(validFrom = "", validTo = "") } },
            )
        }
    }
}

@Composable
private fun ComboImageSection(
    form: ComboFormInput,
    tenantBaseUrl: String?,
    onImagePicked: (ByteArray, String) -> Unit,
) {
    val context = LocalContext.current
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val bytes = readComboImageBytes(context, it) ?: return@let
            val mime = context.contentResolver.getType(it) ?: "image/jpeg"
            onImagePicked(bytes, mime)
        }
    }
    val displayUrl = when {
        form.pendingImageBytes != null -> null
        !form.imageUrl.isNullOrBlank() -> resolvePublicAssetUrl(tenantBaseUrl, form.imageUrl)
        else -> null
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
    ) {
        if (form.pendingImageBytes != null) {
            Text("Imagen lista para subir", style = MaterialTheme.typography.bodySmall, color = BendeyColors.Primary)
        } else if (displayUrl != null) {
            AsyncImage(
                model = displayUrl,
                contentDescription = null,
                modifier = Modifier.size(72.dp).clip(BendeyShapeTokens.xs),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(Icons.Default.Image, contentDescription = null, tint = BendeyColors.OnSurfaceVariant, modifier = Modifier.size(48.dp))
        }
        BendeyTextButton(
            text = if (displayUrl.isNullOrBlank()) "Agregar foto" else "Cambiar foto",
            onClick = { imageLauncher.launch("image/*") },
        )
    }
}

private fun readComboImageBytes(context: Context, uri: Uri): ByteArray? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
        ByteArrayOutputStream().apply { input.copyTo(this) }.toByteArray()
    }
}.getOrNull()

@Composable
private fun FixedTab(
    form: ComboFormInput,
    activePicker: ComboProductPickerTarget?,
    productSearchQuery: String,
    productSearchResults: List<ProductItem>,
    productSearchLoading: Boolean,
    onFormChange: ((ComboFormInput) -> ComboFormInput) -> Unit,
    onProductSearchChange: (String) -> Unit,
    onOpenPicker: (ComboProductPickerTarget) -> Unit,
    onClosePicker: () -> Unit,
    onSelectProduct: (ComboProductPickerTarget, ProductItem) -> Unit,
) {
    Text(
        if (form.comboType.usesSlots()) {
            "Lo que el combo siempre trae, sin elegir. Si el cliente elige todo, déjalo vacío."
        } else {
            "Lo que trae el combo."
        },
        style = MaterialTheme.typography.bodySmall,
        color = BendeyColors.OnSurfaceVariant,
    )
    form.fixedItems.forEachIndexed { index, item ->
        FixedItemCard(
            item = item,
            pickerOpen = activePicker?.kind == ComboProductPickerTarget.Kind.FIXED && activePicker.fixedIndex == index,
            productSearchQuery = productSearchQuery,
            productSearchResults = productSearchResults,
            productSearchLoading = productSearchLoading,
            onProductSearchChange = onProductSearchChange,
            onOpenPicker = { onOpenPicker(ComboProductPickerTarget(ComboProductPickerTarget.Kind.FIXED, fixedIndex = index)) },
            onClosePicker = onClosePicker,
            onSelectProduct = { product ->
                onSelectProduct(ComboProductPickerTarget(ComboProductPickerTarget.Kind.FIXED, fixedIndex = index), product)
            },
            onQuantityChange = { quantity ->
                onFormChange { state ->
                    state.copy(
                        fixedItems = state.fixedItems.mapIndexed { i, fixed ->
                            if (i == index) fixed.copy(quantity = quantity) else fixed
                        },
                    )
                }
            },
            onRemove = {
                onFormChange { state ->
                    val next = state.fixedItems.filterIndexed { i, _ -> i != index }
                    state.copy(
                        fixedItems = if (state.comboType.usesSlots()) next else next.ifEmpty { listOf(ComboFixedItem(productId = 0)) },
                    )
                }
            },
        )
    }
    BendeyTextButton(
        text = "Agregar producto",
        icon = Icons.Default.Add,
        onClick = {
            onFormChange { it.copy(fixedItems = it.fixedItems + ComboFixedItem(productId = 0)) }
        },
    )
}

@Composable
private fun FixedItemCard(
    item: ComboFixedItem,
    pickerOpen: Boolean,
    productSearchQuery: String,
    productSearchResults: List<ProductItem>,
    productSearchLoading: Boolean,
    onProductSearchChange: (String) -> Unit,
    onOpenPicker: () -> Unit,
    onClosePicker: () -> Unit,
    onSelectProduct: (ProductItem) -> Unit,
    onQuantityChange: (Double) -> Unit,
    onRemove: () -> Unit,
) {
    BendeyManagementCard {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.productName?.takeIf { it.isNotBlank() } ?: if (item.productId > 0) "Producto #${item.productId}" else "Elige un producto",
                    fontWeight = FontWeight.SemiBold,
                )
                BendeyCompactIconButton(
                    onClick = onRemove,
                    icon = Icons.Default.Delete,
                    contentDescription = "Quitar producto",
                    tint = BendeyColors.Error,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BendeyNumberField(
                    item.quantity,
                    onQuantityChange,
                    "Cantidad",
                    emptyValue = 1.0,
                    fillWidth = false,
                    modifier = Modifier.widthIn(min = 96.dp, max = 120.dp),
                )
                BendeyTextButton(
                    text = if (item.productId > 0) "Cambiar producto" else "Elegir producto",
                    onClick = onOpenPicker,
                    modifier = Modifier.weight(1f),
                )
            }
            if (pickerOpen) {
                ProductPickerSection(
                    open = true,
                    query = productSearchQuery,
                    results = productSearchResults,
                    loading = productSearchLoading,
                    onOpen = onOpenPicker,
                    onClose = onClosePicker,
                    onQueryChange = onProductSearchChange,
                    onSelect = onSelectProduct,
                )
            }
        }
    }
}

@Composable
private fun SlotsTab(
    form: ComboFormInput,
    activePicker: ComboProductPickerTarget?,
    productSearchQuery: String,
    productSearchResults: List<ProductItem>,
    productSearchLoading: Boolean,
    onFormChange: ((ComboFormInput) -> ComboFormInput) -> Unit,
    onProductSearchChange: (String) -> Unit,
    onOpenPicker: (ComboProductPickerTarget) -> Unit,
    onClosePicker: () -> Unit,
    onSelectProduct: (ComboProductPickerTarget, ProductItem) -> Unit,
) {
    if (form.comboType.usesSlots()) {
        Text(
            "Un grupo por cada cosa que elige el cliente: entrada, segundo, bebida…",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
    form.slots.forEachIndexed { slotIndex, slot ->
        SlotCard(
            slot = slot,
            slotIndex = slotIndex,
            activePicker = activePicker,
            productSearchQuery = productSearchQuery,
            productSearchResults = productSearchResults,
            productSearchLoading = productSearchLoading,
            onFormChange = onFormChange,
            onProductSearchChange = onProductSearchChange,
            onOpenPicker = onOpenPicker,
            onClosePicker = onClosePicker,
            onSelectProduct = onSelectProduct,
            onRemoveSlot = {
                onFormChange { state ->
                    state.copy(slots = state.slots.filterIndexed { i, _ -> i != slotIndex })
                }
            },
        )
    }
    BendeyTextButton(
        text = "Agregar grupo",
        icon = Icons.Default.Add,
        onClick = {
            onFormChange {
                it.copy(
                    slots = it.slots + ComboSlot(
                        name = "",
                        options = listOf(ComboSlotOption(productId = 0)),
                    ),
                )
            }
        },
    )
}

@Composable
private fun SlotCard(
    slot: ComboSlot,
    slotIndex: Int,
    activePicker: ComboProductPickerTarget?,
    productSearchQuery: String,
    productSearchResults: List<ProductItem>,
    productSearchLoading: Boolean,
    onFormChange: ((ComboFormInput) -> ComboFormInput) -> Unit,
    onProductSearchChange: (String) -> Unit,
    onOpenPicker: (ComboProductPickerTarget) -> Unit,
    onClosePicker: () -> Unit,
    onSelectProduct: (ComboProductPickerTarget, ProductItem) -> Unit,
    onRemoveSlot: () -> Unit,
) {
    BendeyManagementCard {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(slot.name.ifBlank { "Grupo ${slotIndex + 1}" }, fontWeight = FontWeight.SemiBold)
                BendeyCompactIconButton(
                    onClick = onRemoveSlot,
                    icon = Icons.Default.Delete,
                    contentDescription = "Quitar grupo",
                    tint = BendeyColors.Error,
                )
            }
            BendeyTextField(
                slot.name,
                { name ->
                    onFormChange { state ->
                        state.copy(
                            slots = state.slots.mapIndexed { i, current ->
                                if (i == slotIndex) current.copy(name = name) else current
                            },
                        )
                    }
                },
                "¿Qué elige? *",
                placeholder = "Entrada",
            )
            BendeySimpleSelect(
                options = ModifierSelectionMode.entries.map { BendeyOption(it.apiValue, it.label) },
                selectedValue = slot.selectionMode.apiValue,
                onSelect = { value ->
                    val mode = ModifierSelectionMode.entries.firstOrNull { it.apiValue == value } ?: return@BendeySimpleSelect
                    onFormChange { state ->
                        state.copy(
                            slots = state.slots.mapIndexed { i, current ->
                                if (i == slotIndex) current.withSelectionMode(mode) else current
                            },
                        )
                    }
                },
                label = "¿Cuántas puede elegir?",
            )
            if (slot.selectionMode == ModifierSelectionMode.QUANTITY) {
                Text(
                    COMBO_QUANTITY_MODE_HELP,
                    style = MaterialTheme.typography.labelSmall,
                    color = BendeyColors.WarningText,
                )
            }
            // Con «Solo una» los límites ya están dichos; solo se muestran si venían distintos.
            if (slot.selectionMode != ModifierSelectionMode.SINGLE || slot.minPick > 1 || slot.maxPick > 1) Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
            ) {
                BendeyNumberField(
                    slot.minPick.toDouble(),
                    { value ->
                        onFormChange { state ->
                            state.copy(
                                slots = state.slots.mapIndexed { i, current ->
                                    if (i == slotIndex) current.copy(minPick = value.toInt()) else current
                                },
                            )
                        }
                    },
                    "Mínimo",
                    allowDecimals = false,
                    emptyValue = 1.0,
                    minValue = 1.0,
                    modifier = Modifier.weight(1f),
                )
                BendeyNumberField(
                    slot.maxPick.toDouble(),
                    { value ->
                        onFormChange { state ->
                            state.copy(
                                slots = state.slots.mapIndexed { i, current ->
                                    if (i == slotIndex) current.copy(maxPick = value.toInt()) else current
                                },
                            )
                        }
                    },
                    "Máximo",
                    allowDecimals = false,
                    emptyValue = 1.0,
                    minValue = 1.0,
                    modifier = Modifier.weight(1f),
                )
            }
            slot.options.forEachIndexed { optionIndex, option ->
                SlotOptionRow(
                    option = option,
                    pickerOpen = activePicker?.kind == ComboProductPickerTarget.Kind.SLOT_OPTION &&
                        activePicker.slotIndex == slotIndex &&
                        activePicker.optionIndex == optionIndex,
                    productSearchQuery = productSearchQuery,
                    productSearchResults = productSearchResults,
                    productSearchLoading = productSearchLoading,
                    onProductSearchChange = onProductSearchChange,
                    onOpenPicker = {
                        onOpenPicker(
                            ComboProductPickerTarget(
                                ComboProductPickerTarget.Kind.SLOT_OPTION,
                                slotIndex = slotIndex,
                                optionIndex = optionIndex,
                            ),
                        )
                    },
                    onClosePicker = onClosePicker,
                    onSelectProduct = { product ->
                        onSelectProduct(
                            ComboProductPickerTarget(
                                ComboProductPickerTarget.Kind.SLOT_OPTION,
                                slotIndex = slotIndex,
                                optionIndex = optionIndex,
                            ),
                            product,
                        )
                    },
                    onUpgradeChange = { upgrade ->
                        onFormChange { state ->
                            state.copy(
                                slots = state.slots.mapIndexed { sIdx, currentSlot ->
                                    if (sIdx != slotIndex) currentSlot
                                    else currentSlot.copy(
                                        options = currentSlot.options.mapIndexed { oIdx, currentOption ->
                                            if (oIdx != optionIndex) currentOption
                                            else currentOption.copy(upgradePrice = upgrade)
                                        },
                                    )
                                },
                            )
                        }
                    },
                    onRemove = {
                        onFormChange { state ->
                            state.copy(
                                slots = state.slots.mapIndexed { sIdx, currentSlot ->
                                    if (sIdx != slotIndex) currentSlot
                                    else {
                                        val next = currentSlot.options.filterIndexed { oIdx, _ -> oIdx != optionIndex }
                                        currentSlot.copy(
                                            options = next.ifEmpty { listOf(ComboSlotOption(productId = 0)) },
                                        )
                                    }
                                },
                            )
                        }
                    },
                )
            }
            BendeyTextButton(
                text = "Agregar opción",
                onClick = {
                    onFormChange { state ->
                        state.copy(
                            slots = state.slots.mapIndexed { i, current ->
                                if (i != slotIndex) current
                                else current.copy(options = current.options + ComboSlotOption(productId = 0))
                            },
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun SlotOptionRow(
    option: ComboSlotOption,
    pickerOpen: Boolean,
    productSearchQuery: String,
    productSearchResults: List<ProductItem>,
    productSearchLoading: Boolean,
    onProductSearchChange: (String) -> Unit,
    onOpenPicker: () -> Unit,
    onClosePicker: () -> Unit,
    onSelectProduct: (ProductItem) -> Unit,
    onUpgradeChange: (Double) -> Unit,
    onRemove: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                option.productName?.takeIf { it.isNotBlank() }
                    ?: if (option.productId > 0) "Producto #${option.productId}" else "Elige un producto",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            BendeyCompactIconButton(
                onClick = onRemove,
                icon = Icons.Default.Delete,
                contentDescription = "Quitar opción",
                tint = BendeyColors.Error,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BendeyNumberField(
                option.upgradePrice,
                onUpgradeChange,
                "Extra (se suma al precio)",
                minDecimals = 2,
                blankWhenZero = true,
                placeholder = "0.00",
                modifier = Modifier.weight(1f),
            )
            BendeyTextButton(text = if (option.productId > 0) "Cambiar" else "Elegir", onClick = onOpenPicker)
        }
        if (pickerOpen) {
            ProductPickerSection(
                open = true,
                query = productSearchQuery,
                results = productSearchResults,
                loading = productSearchLoading,
                onOpen = onOpenPicker,
                onClose = onClosePicker,
                onQueryChange = onProductSearchChange,
                onSelect = onSelectProduct,
            )
        }
    }
}

@Composable
private fun BranchesTab(
    form: ComboFormInput,
    branches: List<BranchItem>,
    onFormChange: ((ComboFormInput) -> ComboFormInput) -> Unit,
    onAddBranchRow: () -> Unit,
) {
    if (form.branchSettings.isEmpty()) {
        Text(
            "Sin configuración, se vende al precio base donde haya al menos uno de sus productos. Agrega sucursales para cambiarlo.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
    form.branchSettings.forEachIndexed { index, setting ->
        BranchSettingCard(
            setting = setting,
            branches = branches,
            onChange = { updated ->
                onFormChange { state ->
                    state.copy(
                        branchSettings = state.branchSettings.mapIndexed { i, current ->
                            if (i == index) updated else current
                        },
                    )
                }
            },
            onRemove = {
                onFormChange { state ->
                    state.copy(branchSettings = state.branchSettings.filterIndexed { i, _ -> i != index })
                }
            },
        )
    }
    BendeyTextButton(text = "Agregar sucursal", icon = Icons.Default.Add, onClick = onAddBranchRow)
}

@Composable
private fun BranchSettingCard(
    setting: ComboBranchSetting,
    branches: List<BranchItem>,
    onChange: (ComboBranchSetting) -> Unit,
    onRemove: () -> Unit,
) {
    BendeyManagementCard {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(setting.branchName ?: branches.firstOrNull { it.id == setting.branchId }?.name ?: "Sucursal #${setting.branchId}", fontWeight = FontWeight.SemiBold)
                BendeyCompactIconButton(
                    onClick = onRemove,
                    icon = Icons.Default.Delete,
                    contentDescription = "Quitar configuración de sucursal",
                    tint = BendeyColors.Error,
                )
            }
            BendeySwitchRow(
                label = "Se vende en esta sucursal",
                checked = setting.active,
                onCheckedChange = { active -> onChange(setting.copy(active = active)) },
            )
            BendeyDecimalTextField(
                setting.priceOverride,
                { value -> onChange(setting.copy(priceOverride = value)) },
                "Otro precio en esta sucursal",
                placeholder = "El precio normal",
            )
        }
    }
}

@Composable
private fun ProductPickerSection(
    open: Boolean,
    query: String,
    results: List<ProductItem>,
    loading: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelect: (ProductItem) -> Unit,
) {
    if (!open) {
        BendeyTextButton(text = "Buscar producto", onClick = onOpen)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BendeySectionTitle(text = "Buscar producto")
            BendeyTextButton(text = "Cerrar", onClick = onClose)
        }
        BendeyTextField(query, onQueryChange, "Nombre o código")
        when {
            loading -> {
                CircularProgressIndicator(modifier = Modifier.padding(BendeySpacing.xs))
            }
            results.isEmpty() && query.isNotBlank() -> {
                Text(
                    "Sin resultados",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            results.isEmpty() -> {
                Text(
                    "Escribe el nombre para buscar",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            else -> {
                BendeyVerticalScrollColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs),
                ) {
                    results.forEach { product ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(BendeyShapeTokens.md)
                                .clickable { onSelect(product) }
                                .padding(horizontal = BendeySpacing.sm, vertical = BendeySpacing.xs),
                        ) {
                            Text(product.name, fontWeight = FontWeight.Medium)
                            Text(
                                "${product.code} · ${Money.format(product.salePrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BendeyColors.OnSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ComboType.showPromoDates(): Boolean = this == ComboType.PROMO

private fun ComboFormInput.usesFixed(): Boolean =
    comboType.usesFixedByDefault() || fixedItems.any { it.productId > 0 }

private fun ComboType.usesFixedByDefault(): Boolean =
    this == ComboType.FIXED || this == ComboType.FAMILY || this == ComboType.PROMO

private fun ComboType.usesSlots(): Boolean =
    this == ComboType.CONFIGURABLE || this == ComboType.BUILD_YOUR_OWN
