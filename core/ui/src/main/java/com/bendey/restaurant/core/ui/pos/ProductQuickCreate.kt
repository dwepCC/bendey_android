package com.bendey.restaurant.core.ui.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.PreparationAreaItem
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.Money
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductQuickCreateDialog(
    state: ProductQuickCreateState?,
    categories: List<ProductCategory>,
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
    val canConfirm = name.isNotBlank() && priceValue != null && priceValue > 0 && !state.saving
    val gravado = IgvAffectation.isGravado(affectation)

    BendeyFormDialog(
        onDismissRequest = { if (!state.saving) onDismiss() },
        title = "Nuevo producto",
        subtitle = "Queda guardado en tu carta y se agrega al pedido.",
        confirmText = "Guardar y agregar",
        confirmIcon = Icons.Default.Add,
        confirmEnabled = canConfirm,
        loading = state.saving,
        loadingMessage = "Guardando…",
        enableContentScroll = true,
        posTabletOptimized = true,
        validationError = state.error,
        onConfirm = {
            if (!canConfirm) return@BendeyFormDialog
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.md),
        ) {
            BendeyTextField(
                value = name,
                onValueChange = { name = it.take(250) },
                label = "Nombre *",
                placeholder = "Ej. Lomo saltado",
                modifier = Modifier.weight(1.6f),
            )
            BendeyTextField(
                value = price,
                onValueChange = { v -> if (Regex("^\\d*[.,]?\\d{0,2}$").matches(v)) price = v },
                label = "Precio (${Money.symbol}) *",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
        }
        BendeySearchableSelect(
            options = listOf(BendeySelectOption(NO_SELECTION, "Sin categoría")) +
                categories.map { BendeySelectOption(it.id, it.name) },
            selectedId = categoryId ?: NO_SELECTION,
            onSelect = { id -> categoryId = id.takeIf { it != NO_SELECTION } },
            label = "Categoría",
        )
        BendeySearchableSelect(
            options = listOf(BendeySelectOption(NO_SELECTION, "Sin área (impresora por defecto)")) +
                preparationAreas.map { BendeySelectOption(it.id, it.name) },
            selectedId = areaId ?: NO_SELECTION,
            onSelect = { id -> areaId = id.takeIf { it != NO_SELECTION } },
            label = "Área de preparación",
        )
        ConfigureSectionHeader(title = "Afectación ${LabelKey.TAX_NAME.text}")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IgvAffectation.formOptions().forEach { (code, label) ->
                FilterChip(
                    selected = affectation == code,
                    onClick = { affectation = code },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        if (gravado) {
            BendeySwitchRow(
                label = "Precio incluye ${LabelKey.TAX_NAME.text}",
                checked = includesIgv,
                onCheckedChange = { includesIgv = it },
            )
        }
        BendeySwitchRow(
            label = "Controlar stock (bebidas o envasados)",
            checked = manageStock,
            onCheckedChange = { manageStock = it },
        )
        if (manageStock) {
            BendeyTextField(
                value = initialStock,
                onValueChange = { v -> if (Regex("^\\d*[.,]?\\d*$").matches(v)) initialStock = v },
                label = "Stock inicial",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
        BendeySwitchRow(
            label = "Visible en menú digital",
            checked = inMenu,
            onCheckedChange = { inMenu = it },
        )
        Text(
            text = "Receta, presentaciones, extras e imagen se completan después en Productos.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
}
