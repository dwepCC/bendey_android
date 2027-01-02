package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsSwitchRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.ops.BusinessHoursRules
import com.bendey.restaurant.core.domain.ops.DayDraft
import com.bendey.restaurant.core.domain.ops.SlotDraft
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyOutlinedButton
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyTextButton

/**
 * Horario de atención del marketplace: por día un interruptor «Abierto» y hasta 4 tramos con selector de hora.
 * Solo `s.m` lo edita (el PUT reemplaza TODO el horario); el resto lo ve en solo lectura.
 */
@Composable
fun BusinessHoursCard(
    state: BusinessHoursState,
    onDayOpen: (Int, Boolean) -> Unit,
    onAddSlot: (Int) -> Unit,
    onRemoveSlot: (Int, Int) -> Unit,
    onUpdateSlot: (Int, Int, SlotDraft) -> Unit,
    onCopyToAll: (Int) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
) {
    val closedNow = state.status.configured && !state.status.open
    // Sin ningún día encendido no está cerrado: recibe pedidos siempre.
    val noSchedule = !state.status.configured && state.week.values.none { it.open }
    BendeySettingsGroup(
        title = "Horario de atención",
        note = "Fuera de este horario Bendey Cliente no recibe pedidos de tu restaurante. " + BusinessHoursRules.MIDNIGHT_NOTE,
    ) {
        BendeySettingsRow(
            title = state.status.summary,
            subtitle = BusinessHoursRules.ALWAYS_OPEN_NOTICE.takeIf { noSchedule && it != state.status.summary },
            titleColor = if (closedNow) BendeyColors.ErrorText else BendeyColors.OnSurface,
        )
        BendeySettingsDivider()
        when {
            state.loading && state.saved == null -> BendeySettingsRow(title = "Cargando…")
            state.saved == null && state.loadFailed -> BendeySettingsRow(
                title = "No se pudo cargar el horario",
                subtitle = state.error ?: "Toca para intentarlo otra vez.",
                onClick = onRetry,
            )
            else -> {
                for (day in 1..7) {
                    if (day > 1) BendeySettingsDivider()
                    DayEditor(
                        day = day,
                        draft = state.week[day] ?: DayDraft(),
                        closedLabel = if (noSchedule) null else "Cerrado",
                        editable = state.canEdit && !state.saving,
                        onOpen = { onDayOpen(day, it) },
                        onAddSlot = { onAddSlot(day) },
                        onRemoveSlot = { onRemoveSlot(day, it) },
                        onUpdateSlot = { i, slot -> onUpdateSlot(day, i, slot) },
                        onCopyToAll = { onCopyToAll(day) },
                    )
                }
                if (state.canEdit) {
                    BendeySettingsDivider()
                    Column(Modifier.padding(BendeySpacing.s16), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s8)) {
                        (state.validation ?: state.error)?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.ErrorText)
                        }
                        if (state.savedNotice) {
                            Text("Guardado.", style = MaterialTheme.typography.bodySmall, color = BendeyColors.SuccessText)
                        }
                        BendeyPrimaryButton(
                            text = if (state.saving) "Guardando…" else "Guardar horario",
                            onClick = onSave,
                            enabled = state.canSave,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayEditor(
    day: Int,
    draft: DayDraft,
    closedLabel: String?,
    editable: Boolean,
    onOpen: (Boolean) -> Unit,
    onAddSlot: () -> Unit,
    onRemoveSlot: (Int) -> Unit,
    onUpdateSlot: (Int, SlotDraft) -> Unit,
    onCopyToAll: () -> Unit,
) {
    BendeySettingsSwitchRow(
        title = BusinessHoursRules.DAY_NAMES[day].orEmpty(),
        subtitle = if (draft.open) "Abierto" else closedLabel,
        checked = draft.open,
        onCheckedChange = onOpen,
        enabled = editable,
    )
    if (!draft.open) return
    Column(
        modifier = Modifier.padding(start = BendeySpacing.s16, end = BendeySpacing.s16, bottom = BendeySpacing.s12),
        verticalArrangement = Arrangement.spacedBy(BendeySpacing.s4),
    ) {
        draft.slots.forEachIndexed { index, slot ->
            SlotEditor(
                slot = slot,
                editable = editable,
                onChange = { onUpdateSlot(index, it) },
                onRemove = if (draft.slots.size > 1) ({ onRemoveSlot(index) }) else null,
            )
        }
        if (editable) {
            Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s4)) {
                if (draft.slots.size < BusinessHoursRules.MAX_PER_DAY) {
                    BendeyTextButton(text = "Agregar turno", onClick = onAddSlot)
                }
                BendeyTextButton(text = "Copiar a todos", onClick = onCopyToAll)
            }
        }
    }
}

@Composable
private fun SlotEditor(
    slot: SlotDraft,
    editable: Boolean,
    onChange: (SlotDraft) -> Unit,
    onRemove: (() -> Unit)?,
) {
    var picking by remember { mutableStateOf<Boolean?>(null) } // true = apertura, false = cierre
    Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BendeyOutlinedButton(
                text = "Abre ${slot.openAt.ifBlank { "--:--" }}",
                onClick = { picking = true },
                enabled = editable,
            )
            BendeyOutlinedButton(
                text = "Cierra ${slot.closeAt.ifBlank { "--:--" }}",
                onClick = { picking = false },
                enabled = editable,
            )
            if (onRemove != null && editable) BendeyTextButton(text = "Quitar", onClick = onRemove)
        }
        BusinessHoursRules.midnightExplanation(slot)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
        }
        BusinessHoursRules.validateSlot(slot)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.ErrorText)
        }
    }
    picking?.let { isOpen ->
        TimePickerDialog(
            title = if (isOpen) "Hora de apertura" else "Hora de cierre",
            initial = if (isOpen) slot.openAt else slot.closeAt,
            onDismiss = { picking = null },
            onPick = { hm ->
                picking = null
                onChange(if (isOpen) slot.copy(openAt = hm) else slot.copy(closeAt = hm))
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(title: String, initial: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val minutes = BusinessHoursRules.parseHm(initial)
        ?: BusinessHoursRules.parseHm(BusinessHoursRules.DEFAULT_OPEN)!!
    val state = rememberTimePickerState(initialHour = minutes / 60, initialMinute = minutes % 60, is24Hour = true)
    BendeyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            BendeyTextButton(text = "Aceptar", onClick = { onPick(BusinessHoursRules.formatHm(state.hour, state.minute)) })
        },
        dismissButton = { BendeyTextButton(text = "Cancelar", onClick = onDismiss) },
    )
}
