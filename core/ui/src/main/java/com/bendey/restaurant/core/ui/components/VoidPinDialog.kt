package com.bendey.restaurant.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import androidx.compose.foundation.text.KeyboardOptions

@Composable
fun VoidPinDialog(
    open: Boolean,
    title: String,
    description: String? = null,
    itemLabel: String? = null,
    reason: String,
    pin: String,
    loading: Boolean,
    error: String? = null,
    confirmLabel: String = "Anular",
    /**
     * Anular por unidades: con [unitsMax] ≥ 2 y [onUnitsChange] se muestra «Unidades a anular» (1…unitsMax).
     * Sin ellos el diálogo es el de siempre (anula la línea completa).
     */
    units: Int = 1,
    unitsMax: Int = 0,
    unitsName: String = "",
    onUnitsChange: ((Int) -> Unit)? = null,
    onReasonChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (!open) return
    // Mismo molde visual que VoidReasonDialog (Ventas): motivo + PIN, un solo BendeyFormDialog —
    // antes cada flujo de anulación tenía su propio AlertDialog crudo con estructura casi
    // idéntica pero nunca reutilizada.
    BendeyFormDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = title,
        confirmText = if (loading) "Anulando…" else confirmLabel,
        confirmEnabled = !loading && reason.isNotBlank() && pin.isNotBlank(),
        destructive = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            itemLabel?.let {
                Text(it, color = BendeyColors.Primary, style = MaterialTheme.typography.bodyMedium)
            }
            description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
            }
            if (onUnitsChange != null && unitsMax >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Unidades a anular", style = MaterialTheme.typography.bodyMedium)
                    UnitStepper(
                        value = units.toDouble(),
                        max = unitsMax.toDouble(),
                        name = unitsName,
                        verb = "Anular",
                        onChange = onUnitsChange,
                    )
                }
            }
            BendeyTextField(
                value = reason,
                onValueChange = onReasonChange,
                label = "Motivo de anulación",
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
            BendeyTextField(
                value = pin,
                onValueChange = { onPinChange(it.filter { ch -> ch.isDigit() }.take(6)) },
                label = "PIN de operaciones",
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Mismo PIN configurado en Ajustes del restaurante.",
                style = MaterialTheme.typography.labelSmall,
                color = BendeyColors.OnSurfaceVariant,
            )
            error?.let {
                Text(it, color = BendeyColors.Error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
