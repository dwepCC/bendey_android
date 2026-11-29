package com.bendey.restaurant.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.components.BendeyManagementCard
import com.bendey.restaurant.core.designsystem.components.BendeyStatusChip
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.designsystem.theme.accentColor
import com.bendey.restaurant.core.domain.restaurant.SessionComandaSummary
import com.bendey.restaurant.core.domain.restaurant.SessionOrderSummary

@Composable
fun BendeySessionOrderCard(
    order: SessionOrderSummary,
    reprinting: Boolean,
    reprintEnabled: Boolean,
    onReprint: () -> Unit,
    modifier: Modifier = Modifier,
    comandaActions: @Composable (SessionComandaSummary) -> Unit = {},
) {
    BendeyManagementCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(BendeySpacing.sm),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Comanda #${order.orderNumber}",
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = BendeySpacing.sm),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = BendeyColors.OnSurface,
                )
                Box(
                    modifier = Modifier
                        .size(BendeySpacing.touchMin)
                        .clickable(enabled = reprintEnabled, onClick = onReprint),
                    contentAlignment = Alignment.Center,
                ) {
                    if (reprinting) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                            color = BendeyColors.Primary,
                        )
                    } else {
                        Icon(
                            Icons.Default.Print,
                            contentDescription = "Reimprimir",
                            tint = if (reprintEnabled) BendeyColors.Primary else BendeyColors.OnSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            order.comandas.forEach { comanda ->
              // Una línea anulada queda con estado «entregada» en el backend (para que salga de cocina):
              // sin esta marca se leía como un plato servido. Se muestra tachada y «Anulado».
              val anulada = comanda.cancelledAt != null
              Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                ) {
                    Text(
                        text = "${comanda.quantity.toInt()}× ${comanda.productName}",
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (anulada) BendeyColors.OnSurfaceVariant else BendeyColors.OnSurface,
                        textDecoration = if (anulada) TextDecoration.LineThrough else null,
                    )
                    if (!anulada) comandaActions(comanda)
                    BendeyStatusChip(
                        label = if (anulada) "Anulado" else comanda.status.label,
                        accentColor = if (anulada) BendeyColors.Error else comanda.status.accentColor(),
                    )
                }
                // Qué lleva el combo. Sin esto la ronda dice «1× MENU DEL DIA» y el mozo tiene que
                // reimprimir la comanda para saber qué platos incluye.
                if (comanda.comboPlatos.isNotEmpty()) {
                    Text(
                        text = comanda.comboPlatos.joinToString(", "),
                        modifier = Modifier.padding(start = BendeySpacing.md),
                        style = MaterialTheme.typography.bodySmall,
                        color = BendeyColors.OnSurfaceVariant,
                    )
                }
                // La nota de la línea ya viaja en `comanda.notes` desde la API (se ve bien en el
                // editor de "Editar notas") pero esta card nunca la pintaba — el mozo tenía que
                // abrir el editor para enterarse de que un plato llevaba una nota. Igual que
                // comboPlatos: solo ocupa espacio si hay algo que mostrar.
                val noteText = comanda.notes?.trim().orEmpty()
                if (noteText.isNotEmpty()) {
                    Text(
                        text = "Nota: $noteText",
                        modifier = Modifier.padding(start = BendeySpacing.md),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = BendeyColors.OnSurfaceVariant,
                    )
                }
              }
            }
        }
    }
}
