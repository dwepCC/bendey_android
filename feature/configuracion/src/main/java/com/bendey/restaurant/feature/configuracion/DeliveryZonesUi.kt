package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsSwitchRow
import com.bendey.restaurant.core.ui.components.BendeySettingsTone
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.input.KeyboardType
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.domain.delivery.DeliveryZoneCopy
import com.bendey.restaurant.core.domain.delivery.DeliveryZoneRules
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyTextField

/**
 * «Zonas de reparto» (§26): tarifa, mínimo y hora prometida por distrito, y el interruptor «Repartir solo en estas
 * zonas». Solo `s.m` lo cambia; el resto lo ve en solo lectura.
 */
@Composable
fun DeliveryZonesCard(viewModel: ConfiguracionViewModel) {
    val st by viewModel.zones.collectAsState()
    val canEdit = st.canEdit && !st.saving
    BendeySettingsGroup(title = DeliveryZoneCopy.SECTION_TITLE, note = DeliveryZoneCopy.HELP) {
        st.zones.forEach { z ->
            BendeySettingsSwitchRow(
                title = z.name,
                subtitle = DeliveryZoneRules.describe(z),
                checked = z.active,
                onCheckedChange = { viewModel.toggleZoneActive(z, it) },
                enabled = canEdit,
                onClick = if (canEdit) ({ viewModel.openZoneEdit(z) }) else null,
            )
            BendeySettingsDivider()
        }
        if (st.zones.isEmpty()) {
            BendeySettingsRow(title = if (st.loading) "Cargando…" else DeliveryZoneCopy.EMPTY)
            BendeySettingsDivider()
        }
        if (st.canEdit) {
            BendeySettingsRow(title = "Agregar zona", icon = Icons.Default.Add, onClick = viewModel::openZoneCreate, enabled = canEdit)
            BendeySettingsDivider()
        }
        BendeySettingsSwitchRow(
            title = DeliveryZoneCopy.RESTRICT_LABEL,
            subtitle = if (st.restrictWarning) DeliveryZoneCopy.RESTRICT_WARNING else DeliveryZoneCopy.RESTRICT_HELP,
            tone = if (st.restrictWarning) BendeySettingsTone.Problem else BendeySettingsTone.Neutral,
            checked = st.restrictToZones,
            onCheckedChange = viewModel::toggleZonesRestrict,
            enabled = canEdit && st.loaded,
        )
        ConfigGroupError(st.error)
    }
    ZoneFormDialog(viewModel)
    st.deleteTarget?.let { t ->
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissZoneDelete,
            title = "Quitar «${t.name}»",
            message = "Los pedidos de ese ${LabelKey.GEO_DISTRICT.text.lowercase()} volverán a usar la tarifa única" +
                (if (st.restrictToZones) " o, como repartes solo en tus zonas, ya no se podrá pedir delivery allí" else "") + ". ¿Quitar la zona?",
            confirmText = "Quitar",
            onConfirm = viewModel::confirmZoneDelete,
            onDismiss = viewModel::dismissZoneDelete,
            destructive = true,
        )
    }
}

@Composable
private fun ZoneFormDialog(viewModel: ConfiguracionViewModel) {
    val st by viewModel.zones.collectAsState()
    val f = st.form ?: return
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissZoneForm,
        title = if (f.editingId == null) "Nueva zona de reparto" else "Editar zona de reparto",
        confirmText = if (f.saving) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveZoneForm,
        onDismiss = viewModel::dismissZoneForm,
        confirmEnabled = !f.saving,
        loading = f.saving,
        enableContentScroll = true,
        validationError = f.error,
    ) {
        if (f.editingId == null) {
            BendeySimpleSelect(
                options = f.regiones.map { BendeyOption(it.id, it.nombre) },
                selectedValue = f.regionId,
                onSelect = viewModel::selectZoneRegion,
                label = "Región",
                enabled = !f.saving,
            )
            BendeySimpleSelect(
                options = f.provincias.map { BendeyOption(it.id, it.nombre) },
                selectedValue = f.provinciaId,
                onSelect = viewModel::selectZoneProvincia,
                label = LabelKey.GEO_PROVINCE.text,
                enabled = !f.saving && f.regionId.isNotBlank(),
            )
            BendeySimpleSelect(
                options = f.distritos.map { BendeyOption(it.id, it.nombre) },
                selectedValue = f.code,
                onSelect = viewModel::selectZoneDistrito,
                label = LabelKey.GEO_DISTRICT.text,
                enabled = !f.saving && f.provinciaId.isNotBlank(),
            )
        } else {
            Text("${LabelKey.GEO_DISTRICT.text} ${f.code}", style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
        }
        BendeyTextField(f.name, viewModel::setZoneName, "Nombre de la zona", enabled = !f.saving)
        BendeyTextField(
            f.feeText, viewModel::setZoneFee, DeliveryZoneCopy.FEE_LABEL,
            enabled = !f.saving, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        BendeyTextField(
            f.minOrderText, viewModel::setZoneMinOrder, DeliveryZoneCopy.MIN_LABEL,
            enabled = !f.saving, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        BendeyTextField(
            f.etaText, viewModel::setZoneEta, DeliveryZoneCopy.ETA_LABEL,
            enabled = !f.saving, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        BendeySwitchRow(label = "Activa", checked = f.active, onCheckedChange = viewModel::setZoneActive, enabled = !f.saving)
        st.zones.firstOrNull { it.id == f.editingId }?.let { zone ->
            BendeyTextButton(
                text = "Quitar esta zona",
                onClick = {
                    viewModel.dismissZoneForm()
                    viewModel.askZoneDelete(zone)
                },
                enabled = !f.saving,
                textColor = BendeyColors.ErrorText,
            )
        }
    }
}
