package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.domain.locale.Money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyTextField

/**
 * «Pedido mínimo y tiempo de entrega» (D3): dos reglas opcionales del delivery del marketplace, apagadas por
 * defecto (0). Solo `s.m` las cambia; el resto las ve en solo lectura.
 */
@Composable
fun DeliveryRulesCard(viewModel: ConfiguracionViewModel) {
    val st by viewModel.rules.collectAsState()
    BendeySettingsGroup(title = "Pedido mínimo y tiempo de entrega", note = "Con 0 queda apagado.") {
        if (!st.canEdit) {
            BendeySettingsRow(title = st.summary)
            return@BendeySettingsGroup
        }
        Column(Modifier.padding(BendeySpacing.s16), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
            BendeyTextField(
                value = st.minOrderText,
                onValueChange = viewModel::setRulesMinOrder,
                label = "Pedido mínimo (${Money.symbol})",
                supportingText = "Sin contar el envío.",
                enabled = !st.saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            BendeyTextField(
                value = st.etaText,
                onValueChange = viewModel::setRulesEta,
                label = "Tiempo de entrega (minutos)",
                supportingText = "Es lo que se le promete al cliente.",
                enabled = !st.saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            st.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.ErrorText) }
            if (st.dirty || st.saving) {
                BendeyPrimaryButton(
                    text = if (st.saving) "Guardando…" else "Guardar",
                    onClick = viewModel::saveRules,
                    enabled = !st.saving,
                )
            } else if (st.savedNotice) {
                Text("Guardado.", style = MaterialTheme.typography.bodySmall, color = BendeyColors.SuccessText)
            }
        }
    }
}
