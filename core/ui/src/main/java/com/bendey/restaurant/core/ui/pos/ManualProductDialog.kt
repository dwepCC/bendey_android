package com.bendey.restaurant.core.ui.pos

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.bendey.restaurant.core.domain.locale.NumberText
import com.bendey.restaurant.core.ui.components.rememberDiscardGuard
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeyFormSection
import com.bendey.restaurant.core.ui.components.BendeyDecimalTextField
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.pos.ManualProductInput
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.layout.adaptive.rememberBendeyAdaptiveProfile
import com.bendey.restaurant.core.ui.layout.adaptive.rememberPhysicalPortrait
import com.bendey.restaurant.core.ui.pos.PosPolishTokens

// Etiquetas por país (I5): en Perú «10 - Gravado IGV», «20 - Exonerado», «30 - Inafecto».
// Ecuador: las tarifas del IVA del locale (`tax_rates`; el código es el del SRI, «10» ahí es IVA 13 %).
private val MANUAL_IGV_OPTIONS: List<Pair<String, String>>
    get() = TenantLocaleHolder.current.countryTaxRates?.map { it.code to it.label } ?: listOf(
        "10" to "10 - ${LabelKey.TAX_TAXED.text} ${LabelKey.TAX_NAME.text}",
        "20" to "20 - ${LabelKey.TAX_EXEMPT.text}",
        "30" to "30 - ${LabelKey.TAX_UNAFFECTED.text}",
    )

private fun isGravadoIgv(code: String): Boolean {
    // Ecuador: grava lo que tiene tarifa > 0; sin elegir (vacío) cuenta la tarifa por defecto.
    val locale = TenantLocaleHolder.current
    if (locale.countryTaxRates != null) {
        return (locale.taxRateOf(code.trim().ifEmpty { locale.defaultTaxCode.orEmpty() }) ?: 0.0) > 0.0
    }
    val c = code.trim()
    return c !in setOf("20", "21", "30", "31", "32", "33", "34", "35", "36", "40")
}

@Composable
fun ManualProductDialog(
    open: Boolean,
    onDismiss: () -> Unit,
    onAdd: (ManualProductInput) -> Unit,
) {
    if (!open) return
    var form by remember(open) { mutableStateOf(ManualProductInput()) }
    val missing = when {
        form.description.isBlank() -> "Escribe qué es"
        (form.quantity.toIntOrNull() ?: 0) < 1 -> "Escribe la cantidad"
        NumberText.parse(form.unitPrice) == null -> "Escribe el precio"
        else -> null
    }
    var showMissing by remember { mutableStateOf(false) }
    val close = rememberDiscardGuard(hasChanges = form != ManualProductInput(), onDiscard = onDismiss)
    val profile = rememberBendeyAdaptiveProfile()
    val physicalPortrait = rememberPhysicalPortrait()
    val useTwoColumns = PosPolishTokens.usesPosTabletDialogLayout(profile, physicalPortrait)

    BendeyFormDialog(
        onDismissRequest = close,
        title = "Producto manual",
        subtitle = "Solo para este pedido. No se guarda en tu carta.",
        confirmText = "Agregar",
        validationError = missing?.takeIf { showMissing },
        enableContentScroll = true,
        posTabletOptimized = true,
        onConfirm = {
            showMissing = missing != null
            if (missing != null) return@BendeyFormDialog
            onAdd(form)
            onDismiss()
        },
    ) {
        BendeyTextField(
            value = form.description,
            onValueChange = { form = form.copy(description = it) },
            label = "¿Qué es? *",
            placeholder = "Ej. Torta entera",
        )
        val quantityField: @Composable (Modifier) -> Unit = { fieldModifier ->
            BendeyTextField(
                value = form.quantity,
                onValueChange = { text ->
                    NumberText.accept(text, allowDecimals = false)?.let { form = form.copy(quantity = it) }
                },
                label = "Cantidad *",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = fieldModifier,
            )
        }
        val priceField: @Composable (Modifier) -> Unit = { fieldModifier ->
            BendeyDecimalTextField(
                value = form.unitPrice,
                onValueChange = { form = form.copy(unitPrice = it) },
                label = "Precio por unidad *",
                placeholder = "0.00",
                modifier = fieldModifier,
            )
        }
        if (useTwoColumns) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BendeySpacing.md),
            ) {
                quantityField(Modifier.weight(1f))
                priceField(Modifier.weight(1f))
            }
        } else {
            quantityField(Modifier)
            priceField(Modifier)
        }
        BendeyTextField(
            value = form.notes,
            onValueChange = { form = form.copy(notes = it) },
            label = "Notas para cocina",
            singleLine = false,
        )
        val tax = LabelKey.TAX_NAME.text
        BendeyFormSection(title = tax, summary = taxSummary(form, tax)) {
            BendeySimpleSelect(
                // Vacío = el usuario no eligió: el servidor aplica el del negocio (en zona exonerada no es «Gravado»).
                options = listOf(BendeyOption("", "El de mi negocio")) +
                    MANUAL_IGV_OPTIONS.map { (code, label) -> BendeyOption(code, label) },
                selectedValue = form.igvAffectationType,
                onSelect = { code -> form = form.copy(igvAffectationType = code) },
                label = "Tipo de $tax",
            )
            if (isGravadoIgv(form.igvAffectationType)) {
                BendeySwitchRow(
                    label = "El precio ya incluye $tax",
                    checked = form.priceIncludesIgv,
                    onCheckedChange = { checked -> form = form.copy(priceIncludesIgv = checked) },
                )
            }
        }
    }
}

private fun taxSummary(form: ManualProductInput, tax: String): String {
    val type = MANUAL_IGV_OPTIONS.firstOrNull { it.first == form.igvAffectationType }?.second ?: "El de mi negocio"
    return when {
        !isGravadoIgv(form.igvAffectationType) -> type
        form.priceIncludesIgv -> "$type · ya incluido en el precio"
        else -> "$type · se suma al precio"
    }
}
