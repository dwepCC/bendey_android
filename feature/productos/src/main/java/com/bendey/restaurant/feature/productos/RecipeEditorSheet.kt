package com.bendey.restaurant.feature.productos

import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import com.bendey.restaurant.core.designsystem.components.BendeyCard
import com.bendey.restaurant.core.domain.products.UnitOfMeasure
import com.bendey.restaurant.core.ui.components.rememberDiscardGuard
import com.bendey.restaurant.core.ui.components.BendeyDecimalTextField
import com.bendey.restaurant.core.domain.locale.Money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.ui.components.BendeyCompactIconButton
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeySearchableSelect
import com.bendey.restaurant.core.ui.components.BendeySelectOption
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyTextField
import java.text.NumberFormat
import java.util.Locale

/** Editor de receta de un producto elaborado. No persiste en el backend: arma un RecipeDraft
 * local que el formulario de producto guarda junto con internal/production recién al confirmar
 * el resto del formulario (ver RecipeEditorViewModel y ProductosViewModel.setRecipeDraft). */
@Composable
fun RecipeEditorSheet(
    productId: Int,
    productName: String,
    initialDraft: RecipeDraft?,
    onDismiss: () -> Unit,
    onSave: (RecipeDraft) -> Unit,
    viewModel: RecipeEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(productId) {
        viewModel.open(productId, productName, initialDraft)
    }

    val ingredientOptions = state.ingredientOptions.map {
        BendeySelectOption(it.id, "${it.name} (${UnitOfMeasure.fromCode(it.unit).label.lowercase()})")
    }

    // Lo que había al terminar de cargar: sirve para saber si hay cambios sin usar.
    val initial = remember(state.loading) { state.items.map { it.productId to it.quantity } to state.notes }
    val close = rememberDiscardGuard(
        hasChanges = !state.loading && initial != (state.items.map { it.productId to it.quantity } to state.notes),
        onDiscard = onDismiss,
    )
    BendeyFormDialog(
        onDismissRequest = close,
        title = "Receta",
        subtitle = productName,
        confirmText = "Usar esta receta",
        confirmEnabled = !state.loading,
        loading = state.loading,
        enableContentScroll = true,
        validationError = state.error,
        // `state` viene de un `collectAsState` delegado, así que el compilador no puede afinar el
        // tipo dentro del `when`: se copia a un local para poder leerlo sin repetir el `!!`.
        footerSummary = state.costeo.let { costeo ->
            when {
                costeo != null -> buildString {
                    append("Costo del plato: ")
                    append(formatSoles(costeo.total))
                    if (costeo.sinCostear > 0) append(" (${costeo.sinCostear} sin costo)")
                }
                state.costeando -> "Costo del plato: …"
                else -> null
            }
        },
        onConfirm = { viewModel.confirm(onConfirmed = { draft -> onSave(draft); onDismiss() }) },
        onDismiss = close,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {
            if (state.items.isEmpty()) {
                Text(
                    "Agrega lo que lleva un plato, con la cantidad que usa.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            state.items.forEach { row ->
                val linea = state.costeo?.items?.firstOrNull { it.productId == row.productId }
                BendeyCard(contentPadding = PaddingValues(BendeySpacing.sm)) {
                    BendeySearchableSelect(
                        options = ingredientOptions,
                        selectedId = row.productId,
                        onSelect = { id -> viewModel.setIngredientProduct(row.key, id) },
                        label = "Ingrediente",
                        placeholder = "Buscar ingrediente…",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = BendeySpacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BendeyDecimalTextField(
                            value = row.quantity,
                            onValueChange = { value -> viewModel.setIngredientQuantity(row.key, value) },
                            // LA UNIDAD EN LA ETIQUETA DEL CAMPO, no en un párrafo al pie: es donde
                            // se decide si se escribe 1 o 0.3, y ahí es donde hay que leerla.
                            label = row.productId
                                ?.let { id -> ingredientOptions.firstOrNull { it.id == id }?.label }
                                ?.let(::unidadDe)
                                ?.let { u -> "Cantidad ($u)" }
                                ?: "Cantidad",
                            minDecimals = 0,
                            modifier = Modifier.weight(1f),
                        )
                        BendeyCompactIconButton(
                            onClick = { viewModel.removeIngredient(row.key) },
                            icon = Icons.Default.Delete,
                            contentDescription = "Quitar ingrediente",
                            tint = BendeyColors.Error,
                        )
                    }
                    // EL UNITARIO AL LADO DEL SUBTOTAL, y no solo el subtotal: es lo que deshace el
                    // malentendido de leer «aceite S/8» y esperar S/8 en el plato. Si la receta usa
                    // 0.05, acá se lee «S/8.00 × 0.05 = S/0.40».
                    if (linea != null) {
                        if (linea.sinCostear) {
                            Text(
                                "Sin costo: escribe cuánto te cuesta en la ficha del ingrediente",
                                style = MaterialTheme.typography.bodySmall,
                                color = BendeyColors.WarningText,
                            )
                        } else {
                            Text(
                                "${formatSoles(linea.unitCost)} × ${formatQty(linea.quantity)} = " +
                                    formatSoles(linea.subtotal),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            BendeyTextButton(text = "Agregar ingrediente", icon = Icons.Default.Add, onClick = viewModel::addIngredient)
            BendeyTextField(
                value = state.notes,
                onValueChange = viewModel::setNotes,
                label = "Notas de preparación (opcional)",
                singleLine = false,
            )
        }
    }
}

/** Saca la unidad del rótulo del insumo — viene como "PAPA (kilogramo)". */
private fun unidadDe(label: String): String? =
    Regex("""\(([^)]+)\)\s*$""").find(label)?.groupValues?.get(1)

private fun formatQty(value: Double): String {
    val rounded = kotlin.math.round(value * 1000.0) / 1000.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}

private fun formatSoles(value: Double): String {
    val format = Money.currencyFormat()
    return format.format(value)
}
