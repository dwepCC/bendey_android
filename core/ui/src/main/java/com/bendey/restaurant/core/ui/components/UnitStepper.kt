package com.bendey.restaurant.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.domain.billing.SplitUnits

/**
 * «− 1 de 3 +»: cuántas unidades de una línea (1…max). Lo usan el cobro por unidades y la anulación por
 * unidades; [verb] («Cobrar», «Anular») arma lo que dice el lector de pantalla. Igual que Tauri.
 */
@Composable
fun UnitStepper(
    value: Double,
    max: Double,
    name: String,
    verb: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange((kotlin.math.ceil(value).toInt() - 1).coerceAtLeast(1)) }, enabled = value > 1.0) {
                Icon(Icons.Default.Remove, contentDescription = "$verb una unidad menos de $name")
            }
            Text(SplitUnits.qtyLabel(value), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = { onChange((value + 1).coerceAtMost(max).let { kotlin.math.ceil(it).toInt() }) }, enabled = value < max) {
                Icon(Icons.Default.Add, contentDescription = "$verb una unidad más de $name")
            }
        }
        Text("de ${SplitUnits.qtyLabel(max)}", style = MaterialTheme.typography.labelSmall, color = BendeyColors.OnSurfaceVariant)
    }
}
