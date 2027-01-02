package com.bendey.restaurant.core.ui.pos

import com.bendey.restaurant.core.ui.components.rememberDiscardGuard
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeyFormSection
import com.bendey.restaurant.core.ui.components.BendeyDecimalTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.PreparationAreaItem
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.products.IgvAffectation
import com.bendey.restaurant.core.domain.products.ProductFormInput
import com.bendey.restaurant.core.domain.products.ProductType
import com.bendey.restaurant.core.domain.products.generateProductCode
import com.bendey.restaurant.core.domain.restaurant.ProductCategory
import com.bendey.restaurant.core.ui.components.BendeyButtonDefaults
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeySearchableSelect
import com.bendey.restaurant.core.ui.components.BendeySelectOption
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyTextField

/** Estado del alta rápida de un producto desde el POS o la mesa (null en el ViewModel = cerrado). */
data class ProductQuickCreateState(
    val initialName: String = "",
    val saving: Boolean = false,
    val error: String? = null,
    /** Todas las de Bendey Resto (también las vacías), no solo los botones para vender. */
    val categories: List<ProductCategory> = emptyList(),
)

/** Botón «Nuevo» junto al buscador del catálogo: crea un producto sin salir del POS / la mesa. */
@Composable
fun PosNewProductButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = BendeySpacing.touchMin,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = height),
        shape = MaterialTheme.shapes.small,
        colors = BendeyButtonDefaults.outlinedColors(contentColor = BendeyColors.Primary),
        border = ButtonDefaults.outlinedButtonBorder(enabled = true),
        contentPadding = PaddingValues(horizontal = BendeySpacing.sm),
    ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            text = "Nuevo",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/** Hueco de la grilla cuando lo buscado no existe: ofrece crearlo ahí mismo. */
@Composable
fun PosCreateFromSearchEmpty(
    query: String,
    onCreate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val q = query.trim()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = BendeySpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
    ) {
        Text(
            text = "No hay «$q» en la carta",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = BendeyColors.OnSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Créalo ahora y se agrega al pedido.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(
            onClick = { onCreate(q) },
            modifier = Modifier.heightIn(min = BendeySpacing.touchMin),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = BendeyColors.Primary,
                contentColor = BendeyColors.OnPrimary,
            ),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = "Crear «$q»",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp),
                maxLines = 1,
            )
        }
    }
}

private const val NO_SELECTION = 0

/**
 * Alta rápida de un producto de la carta sin salir del POS ni de la mesa. Solo lo básico para venderlo
 * y que la comanda llegue al área correcta; receta, presentaciones, extras e imagen se completan en
 * Productos. Mismo [ProductFormInput] que el formulario de Productos (código EAN-13 autogenerado).
 */
@Composable
fun ProductQuickCreateDialog(
    state: ProductQuickCreateState?,
    preparationAreas: List<PreparationAreaItem>,
    onDismiss: () -> Unit,
    onSubmit: (ProductFormInput) -> Unit,
) {
    if (state == null) return
    var name by remember { mutableStateOf(state.initialName.trim()) }
    var price by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Int?>(null) }
    var areaId by remember { mutableStateOf<Int?>(null) }
    var affectation by remember { mutableStateOf(IgvAffectation.defaultFormCode()) }
    var includesIgv by remember { mutableStateOf(true) }
    var manageStock by remember { mutableStateOf(false) }
    var initialStock by remember { mutableStateOf("") }
    var inMenu by remember { mutableStateOf(true) }

    val priceValue = price.replace(",", ".").toDoubleOrNull()
    val missing = when {
        name.isBlank() && (priceValue ?: 0.0) <= 0 -> "Escribe el nombre y el precio"
        name.isBlank() -> "Escribe el nombre"
        (priceValue ?: 0.0) <= 0 -> "Escribe el precio"
        else -> null
    }
    var showMissing by remember { mutableStateOf(false) }
    val close = rememberDiscardGuard(
        hasChanges = !state.saving && (name.isNotBlank() && name != state.initialName.trim() || price.isNotBlank()),
        onDiscard = onDismiss,
    )
    val gravado = IgvAffectation.isGravado(affectation)

    BendeyFormDialog(
        onDismissRequest = { if (!state.saving) close() },
        title = "Nuevo producto",
        subtitle = "Queda guardado en tu carta y se agrega al pedido.",
        confirmText = "Guardar",
        confirmEnabled = !state.saving,
        loading = state.saving,
        loadingMessage = "Guardando…",
        enableContentScroll = true,
        posTabletOptimized = true,
        validationError = missing?.takeIf { showMissing } ?: state.error,
        onConfirm = {
            showMissing = missing != null
            if (missing != null || state.saving) return@BendeyFormDialog
            onSubmit(
                ProductFormInput(
                    name = name.trim(),
                    code = generateProductCode(),
                    salePrice = price.replace(",", "."),
                    unit = "NIU",
                    categoryId = categoryId,
                    preparationAreaId = areaId,
                    igvAffectationCode = affectation,
                    priceIncludesIgv = gravado && includesIgv,
                    availableForSale = true,
                    menuChannelEnabled = inMenu,
                    productType = ProductType.COMERCIAL,
                    manageStock = manageStock,
                    initialStock = if (manageStock) initialStock.replace(",", ".") else "",
                ),
            )
        },
    ) {
        BendeyTextField(
            value = name,
            onValueChange = { name = it.take(250) },
            label = "Nombre *",
            placeholder = "Ej. Lomo saltado",
        )
        BendeyDecimalTextField(
            value = price,
            onValueChange = { price = it },
            label = "Precio de venta *",
            placeholder = "0.00",
        )
        BendeySearchableSelect(
            options = listOf(BendeySelectOption(NO_SELECTION, "Sin categoría")) +
                state.categories.map { BendeySelectOption(it.id, it.name) },
            selectedId = categoryId ?: NO_SELECTION,
            onSelect = { id -> categoryId = id.takeIf { it != NO_SELECTION } },
            label = "Categoría",
        )
        BendeySearchableSelect(
            options = listOf(BendeySelectOption(NO_SELECTION, "Sin área")) +
                preparationAreas.map { BendeySelectOption(it.id, it.name) },
            selectedId = areaId ?: NO_SELECTION,
            onSelect = { id -> areaId = id.takeIf { it != NO_SELECTION } },
            label = "¿Dónde se prepara?",
        )
        val tax = LabelKey.TAX_NAME.text
        BendeyFormSection(
            title = "Más datos",
            summary = "Stock, menú digital y $tax",
        ) {
            BendeySwitchRow(
                label = "Contar el stock",
                checked = manageStock,
                onCheckedChange = { manageStock = it },
            )
            if (manageStock) {
                BendeyDecimalTextField(
                    value = initialStock,
                    onValueChange = { initialStock = it },
                    label = "¿Cuánto hay ahora?",
                    minDecimals = 0,
                    placeholder = "0",
                )
            }
            BendeySwitchRow(
                label = "Mostrar en el menú digital",
                checked = inMenu,
                onCheckedChange = { inMenu = it },
            )
            BendeySimpleSelect(
                options = IgvAffectation.formOptions().map { (code, label) -> BendeyOption(code, label) },
                selectedValue = affectation,
                onSelect = { code -> affectation = code },
                label = "Tipo de $tax",
            )
            if (gravado) {
                BendeySwitchRow(
                    label = "El precio ya incluye $tax",
                    checked = includesIgv,
                    onCheckedChange = { includesIgv = it },
                )
            }
        }
        Text(
            text = "La foto, la receta, los tamaños y los extras se agregan después en Productos.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
}
