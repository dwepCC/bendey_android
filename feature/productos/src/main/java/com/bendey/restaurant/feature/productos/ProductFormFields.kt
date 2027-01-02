package com.bendey.restaurant.feature.productos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.ModifierGroup
import com.bendey.restaurant.core.domain.catalog.PreparationAreaItem
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.model.BranchBrief
import com.bendey.restaurant.core.domain.products.CategoryItem
import com.bendey.restaurant.core.domain.products.IgvAffectation
import com.bendey.restaurant.core.domain.products.ProductFormInput
import com.bendey.restaurant.core.domain.products.ProductType
import com.bendey.restaurant.core.domain.products.UnitOfMeasure
import com.bendey.restaurant.core.domain.products.sizesSummary
import com.bendey.restaurant.core.domain.products.stockSummary
import com.bendey.restaurant.core.domain.products.visibilitySummary
import com.bendey.restaurant.core.domain.products.withPresentations
import com.bendey.restaurant.core.domain.products.withProductType
import com.bendey.restaurant.core.ui.components.BendeyDecimalTextField
import com.bendey.restaurant.core.ui.components.BendeyFormSection
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeySearchableSelect
import com.bendey.restaurant.core.ui.components.BendeySelectOption
import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsOptionRow
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyTextField

/**
 * Formulario de producto. Arriba lo que siempre se llena (nombre, precio, tipo, categoría y dónde se
 * prepara); lo opcional va plegado con su resumen.
 */
@Composable
internal fun ProductFormFields(
    form: ProductFormInput,
    categories: List<CategoryItem>,
    preparationAreas: List<PreparationAreaItem>,
    modifierGroups: List<ModifierGroup>,
    tenantBaseUrl: String?,
    isEditing: Boolean,
    placeBranches: List<BranchBrief>,
    editingProductId: Int?,
    recipeDraft: RecipeDraft?,
    onFormChange: ((ProductFormInput) -> ProductFormInput) -> Unit,
    onToggleModifierGroup: (Int) -> Unit,
    onImagePicked: (ByteArray, String) -> Unit,
    onSaveRecipeDraft: (RecipeDraft) -> Unit,
    onCreateCategory: () -> Unit,
) {
    val isIngredient = form.productType == ProductType.INSUMO

    ProductImageSection(form, tenantBaseUrl, onImagePicked)
    BendeyTextField(
        value = form.name,
        onValueChange = { value -> onFormChange { it.copy(name = value) } },
        label = "Nombre *",
    )
    if (!isIngredient) SalePriceField(form, onFormChange)
    ProductTypeChoice(form, onFormChange)
    if (form.productType == ProductType.ELABORADO) {
        RecipeRow(form.name, editingProductId, recipeDraft, onSaveRecipeDraft)
    }
    if (isIngredient) {
        UnitField(form, onFormChange)
        PurchasePriceField(form, onFormChange)
    }
    CategoryField(form, categories, onFormChange, onCreateCategory)
    if (!isIngredient) PreparationAreaField(form, preparationAreas, onFormChange)

    Text("Opcional", style = MaterialTheme.typography.labelLarge, color = BendeyColors.OnSurfaceVariant)
    // Un ingrediente no se vende, pero si ya traía tamaños o extras no se esconden.
    if (!isIngredient || form.presentations.isNotEmpty()) {
        BendeyFormSection("Tamaños", form.sizesSummary()) {
            ProductPresentationsSection(form.presentations) { list -> onFormChange { it.withPresentations(list) } }
        }
    }
    if (!isIngredient || form.modifierGroupIds.isNotEmpty()) {
        BendeyFormSection("Extras y modificadores", modifiersSummary(form, modifierGroups)) {
            ProductModifiersSection(modifierGroups, form.modifierGroupIds, onToggleModifierGroup)
        }
    }
    if (form.productType == ProductType.ELABORADO) {
        Text(
            "El stock de este plato se descuenta de los ingredientes de su receta.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    } else {
        BendeyFormSection("Stock", form.stockSummary()) { StockFields(form, isEditing, onFormChange) }
    }
    BendeyFormSection("Dónde se muestra", placeSummary(form, placeBranches)) {
        BendeySwitchRow(
            label = "En la carta, para vender",
            checked = form.availableForSale,
            onCheckedChange = { checked -> onFormChange { it.copy(availableForSale = checked) } },
        )
        BendeySwitchRow(
            label = "En el menú digital",
            checked = form.menuChannelEnabled,
            onCheckedChange = { checked -> onFormChange { it.copy(menuChannelEnabled = checked) } },
        )
        PlaceFields(form, placeBranches, onFormChange)
    }
    BendeyFormSection(
        title = "Más datos",
        summary = "Código, ${if (isIngredient) "" else "costo, unidad, "}${LabelKey.TAX_NAME.text} y descripción",
    ) {
        BendeyTextField(
            value = form.description,
            onValueChange = { value -> onFormChange { it.copy(description = value) } },
            label = "Descripción",
            singleLine = false,
        )
        BendeyTextField(
            value = form.code,
            onValueChange = { value -> onFormChange { it.copy(code = value) } },
            label = "Código",
        )
        if (isIngredient) {
            SalePriceField(form, onFormChange)
        } else {
            PurchasePriceField(form, onFormChange)
            UnitField(form, onFormChange)
        }
        TaxFields(form, onFormChange)
    }
}

private typealias FormChange = ((ProductFormInput) -> ProductFormInput) -> Unit

@Composable
private fun SalePriceField(form: ProductFormInput, onFormChange: FormChange) {
    BendeyDecimalTextField(
        value = form.salePrice,
        onValueChange = { value -> onFormChange { it.copy(salePrice = value) } },
        label = if (form.productType == ProductType.INSUMO) "Precio de venta" else "Precio de venta *",
        placeholder = "0.00",
    )
}

@Composable
private fun PurchasePriceField(form: ProductFormInput, onFormChange: FormChange) {
    BendeyDecimalTextField(
        value = form.purchasePrice,
        onValueChange = { value -> onFormChange { it.copy(purchasePrice = value) } },
        label = "Lo que te cuesta (precio de compra)",
        placeholder = "0.00",
    )
}

@Composable
private fun UnitField(form: ProductFormInput, onFormChange: FormChange) {
    BendeySimpleSelect(
        options = UnitOfMeasure.entries.map { BendeyOption(it.code, it.label) },
        selectedValue = form.unit,
        onSelect = { code -> onFormChange { it.copy(unit = UnitOfMeasure.fromCode(code).code) } },
        label = "Se mide en",
    )
}

@Composable
private fun ProductTypeChoice(form: ProductFormInput, onFormChange: FormChange) {
    BendeySettingsGroup(title = "¿Qué es?") {
        ProductType.entries.sortedBy { it == ProductType.INSUMO }.forEachIndexed { index, type ->
            if (index > 0) BendeySettingsDivider()
            BendeySettingsOptionRow(
                title = type.label,
                subtitle = type.hint,
                selected = form.productType == type,
                onSelect = { onFormChange { it.withProductType(type) } },
            )
        }
    }
}

@Composable
private fun RecipeRow(
    productName: String,
    editingProductId: Int?,
    recipeDraft: RecipeDraft?,
    onSaveRecipeDraft: (RecipeDraft) -> Unit,
) {
    var editorOpen by remember { mutableStateOf(false) }
    BendeySettingsGroup(title = null) {
        BendeySettingsRow(
            title = "Receta",
            subtitle = when {
                recipeDraft != null -> {
                    val count = recipeDraft.items.size
                    "$count ingrediente${if (count == 1) "" else "s"}. Se guarda junto con el producto"
                }
                editingProductId != null -> "Ver o cambiar los ingredientes"
                else -> "Elige los ingredientes y calcula el costo"
            },
            onClick = { editorOpen = true },
        )
    }
    if (editorOpen) {
        RecipeEditorSheet(
            productId = editingProductId ?: 0,
            productName = productName,
            initialDraft = recipeDraft,
            onDismiss = { editorOpen = false },
            onSave = onSaveRecipeDraft,
        )
    }
}

@Composable
private fun CategoryField(
    form: ProductFormInput,
    categories: List<CategoryItem>,
    onFormChange: FormChange,
    onCreateCategory: () -> Unit,
) {
    val options = remember(categories) {
        listOf(BendeySelectOption(-1, "Sin categoría")) + categories.map { BendeySelectOption(it.id, it.name) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs)) {
        BendeySearchableSelect(
            options = options,
            selectedId = form.categoryId ?: -1,
            onSelect = { id -> onFormChange { it.copy(categoryId = if (id == -1) null else id) } },
            label = "Categoría",
            placeholder = "Buscar categoría…",
        )
        BendeyTextButton(text = "Crear una categoría", onClick = onCreateCategory)
    }
}

@Composable
private fun PreparationAreaField(
    form: ProductFormInput,
    preparationAreas: List<PreparationAreaItem>,
    onFormChange: FormChange,
) {
    val options = remember(preparationAreas) {
        listOf(BendeySelectOption(-1, "Sin área")) +
            preparationAreas.filter { it.active }.map { BendeySelectOption(it.id, it.name) }
    }
    BendeySearchableSelect(
        options = options,
        selectedId = form.preparationAreaId ?: -1,
        onSelect = { id -> onFormChange { it.copy(preparationAreaId = if (id == -1) null else id) } },
        label = "¿Dónde se prepara?",
        placeholder = "Buscar área…",
    )
}

@Composable
private fun StockFields(form: ProductFormInput, isEditing: Boolean, onFormChange: FormChange) {
    BendeySwitchRow(
        label = "Contar el stock",
        checked = form.manageStock,
        onCheckedChange = { checked ->
            onFormChange {
                it.copy(
                    manageStock = checked,
                    minStock = if (checked) it.minStock.ifBlank { "0" } else "0",
                    initialStock = if (checked) it.initialStock else "",
                )
            }
        },
    )
    if (!form.manageStock) return
    if (!isEditing) {
        BendeyDecimalTextField(
            value = form.initialStock,
            onValueChange = { value -> onFormChange { it.copy(initialStock = value) } },
            label = "¿Cuánto hay ahora?",
            minDecimals = 0,
            placeholder = "0",
        )
    }
    BendeyDecimalTextField(
        value = form.minStock,
        onValueChange = { value -> onFormChange { it.copy(minStock = value) } },
        label = "Avisar cuando queden menos de",
        minDecimals = 0,
    )
    // Sin tamaños no hay nada que repartir y el servidor lo rechazaría.
    if (form.presentations.any { it.name.isNotBlank() }) {
        BendeySwitchRow(
            label = "Cada tamaño lleva su propio stock",
            checked = form.stockByPresentation,
            onCheckedChange = { checked -> onFormChange { it.copy(stockByPresentation = checked) } },
        )
    }
}

@Composable
private fun TaxFields(form: ProductFormInput, onFormChange: FormChange) {
    val tax = LabelKey.TAX_NAME.text
    BendeySimpleSelect(
        // Perú: catálogo SUNAT 07; Ecuador: tarifas del IVA del locale (el código es el del SRI).
        options = IgvAffectation.formOptions().map { (code, label) -> BendeyOption(code, label) },
        selectedValue = form.igvAffectationCode,
        onSelect = { code ->
            val igv = IgvAffectation.formCode(code)
            onFormChange { it.copy(igvAffectationCode = igv) }
        },
        label = "Tipo de $tax",
    )
    if (IgvAffectation.isGravado(form.igvAffectationCode)) {
        BendeySwitchRow(
            label = "El precio ya incluye $tax",
            checked = form.priceIncludesIgv,
            onCheckedChange = { checked -> onFormChange { it.copy(priceIncludesIgv = checked) } },
        )
    }
}

private fun modifiersSummary(form: ProductFormInput, groups: List<ModifierGroup>): String =
    groups.filter { it.id in form.modifierGroupIds }.joinToString(" · ") { it.name }
        .ifEmpty { "Término, cremas, agregados…" }

private fun placeSummary(form: ProductFormInput, branches: List<BranchBrief>): String {
    val shown = form.branchIds
    return listOfNotNull(
        form.visibilitySummary(),
        "Bendey".takeIf { form.showInErp == true },
        when {
            shown == null || branches.isEmpty() -> null
            shown.isEmpty() -> "Falta marcar una sucursal"
            else -> branches.filter { it.id in shown }.joinToString(", ") { it.name }.ifEmpty { null }
        },
    ).joinToString(" · ")
}

@Composable
private fun PlaceFields(form: ProductFormInput, placeBranches: List<BranchBrief>, onFormChange: FormChange) {
    form.showInErp?.let { shown ->
        BendeySwitchRow(
            label = "Mostrar en Bendey",
            checked = shown,
            onCheckedChange = { checked -> onFormChange { it.copy(showInErp = checked) } },
        )
        Text(
            "Para venderlo también en tu tienda. Es el mismo producto: mismo precio y mismo stock.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
    val branchIds = form.branchIds
    if (placeBranches.isEmpty() || branchIds == null) return
    Text("Sucursales donde está", style = MaterialTheme.typography.titleSmall)
    placeBranches.forEach { branch ->
        BendeySwitchRow(
            label = branch.name,
            checked = branch.id in branchIds,
            onCheckedChange = { checked ->
                onFormChange {
                    val current = it.branchIds.orEmpty()
                    it.copy(branchIds = if (checked) (current + branch.id).distinct() else current - branch.id)
                }
            },
        )
    }
    if (branchIds.isEmpty()) {
        Text("Marca al menos una sucursal.", style = MaterialTheme.typography.bodySmall, color = BendeyColors.WarningText)
    }
}
