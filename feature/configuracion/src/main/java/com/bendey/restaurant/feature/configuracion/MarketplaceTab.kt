package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsSwitchRow
import com.bendey.restaurant.core.ui.components.BendeySettingsTone
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.ui.components.BendeyOutlinedButton
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyTextField

private val PAUSE_OPTIONS = listOf(15 to "15 min", 30 to "30 min", 60 to "1 hora", 120 to "2 horas", 0 to "Hasta reanudar")

/** R-11: interruptor del marketplace en Resto Android + R-9: pausa de pedidos y pedidos sin atender. */
@Composable
fun MarketplaceTab(
    modifier: Modifier = Modifier,
    viewModel: MarketplaceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hours by viewModel.hours.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.snackMessage) {
        state.snackMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearSnack()
        }
    }

    if (state.loading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val ops = state.ops
    ConfigSettingsList(modifier) {
        state.error?.let { msg -> item { Text(msg, color = BendeyColors.ErrorText) } }

        item(key = "publicar") {
            BendeySettingsGroup(title = "Bendey Cliente") {
                BendeySettingsSwitchRow(
                    title = "Publicar mi restaurante",
                    subtitle = "Apareces en la aplicación Bendey Cliente y te pueden pedir delivery o para recoger. Apagarlo solo te quita de la lista, no borra nada.",
                    checked = state.enabled,
                    onCheckedChange = viewModel::setEnabled,
                    enabled = state.canManage && !state.busy,
                )
                if (!state.menuDigitalEnabled) {
                    BendeySettingsDivider()
                    BendeySettingsRow(
                        title = "Falta activar el menú digital",
                        subtitle = "El marketplace muestra tu carta desde ahí. Actívalo en Configuración, Menú digital.",
                        tone = BendeySettingsTone.Problem,
                    )
                }
            }
        }

        if (state.enabled && ops != null) {
            item(key = "pausa") {
                BendeySettingsGroup(title = if (ops.paused) "No estás recibiendo pedidos" else "Recibiendo pedidos") {
                    Column(Modifier.padding(BendeySpacing.s16), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
                        if (ops.paused) {
                            Text(
                                buildString {
                                    append(if (ops.pausedUntil != null) "Se reanuda sola a la hora indicada." else "Se queda así hasta que lo reanudes.")
                                    if (ops.pauseReason.isNotBlank()) append(" Motivo: ${ops.pauseReason}.")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = BendeyColors.OnSurfaceVariant,
                            )
                            BendeyPrimaryButton(text = "Volver a recibir pedidos", onClick = { viewModel.pause(false) }, enabled = !state.busy)
                        } else {
                            Text(
                                "Haz una pausa si te quedaste sin insumos o la cocina está llena. Tus clientes verán que no estás recibiendo.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BendeyColors.OnSurfaceVariant,
                            )
                            BendeySimpleSelect(
                                options = PAUSE_OPTIONS.map { (minutes, label) -> BendeyOption(minutes.toString(), label) },
                                selectedValue = state.pauseMinutes.toString(),
                                onSelect = { value -> value.toIntOrNull()?.let(viewModel::setPauseMinutes) },
                                label = "¿Por cuánto tiempo?",
                                enabled = !state.busy,
                            )
                            BendeyTextField(
                                value = state.pauseReason,
                                onValueChange = viewModel::setPauseReason,
                                label = "Motivo (opcional)",
                                enabled = !state.busy,
                            )
                            BendeyOutlinedButton(
                                text = "Pausar pedidos",
                                onClick = { viewModel.pause(true) },
                                enabled = !state.busy,
                                fillWidth = true,
                            )
                        }
                    }
                }
            }
        }

        item(key = "horario") {
            BusinessHoursCard(
                state = hours,
                onDayOpen = viewModel::setHoursDayOpen,
                onAddSlot = viewModel::addHoursSlot,
                onRemoveSlot = viewModel::removeHoursSlot,
                onUpdateSlot = viewModel::updateHoursSlot,
                onCopyToAll = viewModel::copyHoursToAll,
                onSave = viewModel::saveHours,
                onRetry = viewModel::loadHours,
            )
        }

        if (state.enabled && ops != null) {
            item(key = "sin-atender") {
                BendeySettingsGroup(title = "Pedidos sin atender", note = "Son los que la cocina todavía no empezó. Con 0 queda apagado.") {
                    Column(Modifier.padding(BendeySpacing.s16), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
                        BendeyTextField(
                            value = state.alertMinutes,
                            onValueChange = viewModel::setAlertMinutes,
                            label = "Avisar al personal (minutos)",
                            enabled = state.canManage,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        BendeyTextField(
                            value = state.autoCancelMinutes,
                            onValueChange = viewModel::setAutoCancelMinutes,
                            label = "Cancelar el pedido (minutos)",
                            enabled = state.canManage,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        val changed = state.alertMinutes != ops.unattendedAlertMinutes.toString() ||
                            state.autoCancelMinutes != ops.autoCancelMinutes.toString()
                        if (state.canManage && changed) {
                            BendeyPrimaryButton(text = "Guardar", onClick = viewModel::saveThresholds, enabled = !state.busy)
                        }
                    }
                }
            }
        }
    }
}
