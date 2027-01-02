package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsSwitchRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.delivery.ManualPaymentRules
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeyOutlinedButton
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyTextField

/**
 * «Pago con captura» (D2a): interruptor, minutos para pagar y medios (Yape, Plin, transferencia...).
 * Solo `s.m` lo cambia; el resto lo ve en solo lectura. Apagado por defecto.
 */
@Composable
fun ManualPaymentCard(viewModel: ConfiguracionViewModel) {
    val st by viewModel.manualPay.collectAsState()
    val canEdit = st.canEdit && !st.saving
    BendeySettingsGroup(title = "Pago con captura") {
        BendeySettingsSwitchRow(
            title = "Cobrar por adelantado con Yape, Plin o transferencia",
            subtitle = "El cliente paga y sube la captura. La validas en Entregas > Pagos y recién entonces el pedido pasa a cocina. Necesitas al menos un medio activo.",
            checked = st.enabled,
            onCheckedChange = viewModel::toggleManualPay,
            enabled = canEdit,
        )
        ConfigGroupError(st.error)
        BendeySettingsDivider()
        st.methods.forEach { m ->
            BendeySettingsSwitchRow(
                title = m.label,
                subtitle = listOf(m.methodCode, m.holder, m.accountNumber, if (m.qrUrl.isNotBlank()) "con QR" else "")
                    .filter { it.isNotBlank() }.joinToString(" · "),
                checked = m.active,
                onCheckedChange = { viewModel.togglePayMethodActive(m, it) },
                enabled = canEdit,
                onClick = if (canEdit) ({ viewModel.openPayMethodEdit(m) }) else null,
            )
            BendeySettingsDivider()
        }
        if (!st.canEdit) {
            BendeySettingsRow(title = st.summary)
            return@BendeySettingsGroup
        }
        BendeySettingsRow(
            title = "Agregar medio de pago",
            subtitle = if (st.methods.isEmpty()) "Aún no ofreces ninguno." else null,
            icon = Icons.Default.Add,
            onClick = viewModel::openPayMethodCreate,
            enabled = canEdit,
        )
        BendeySettingsDivider()
        val savedMinutes = (st.settings?.paymentReviewMinutes ?: ManualPaymentRules.DEFAULT_REVIEW_MINUTES).toString()
        Column(Modifier.padding(BendeySpacing.s16), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
            BendeyTextField(
                value = st.minutesText,
                onValueChange = viewModel::setManualPayMinutes,
                label = "Minutos para pagar",
                supportingText = "De 5 a 120.",
                enabled = !st.saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            if (st.minutesText != savedMinutes) {
                BendeyPrimaryButton(text = "Guardar minutos", onClick = viewModel::saveManualPayMinutes, enabled = !st.saving)
            }
        }
    }
    PayMethodFormDialog(viewModel)
    st.deleteTarget?.let { t ->
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissPayMethodDelete,
            title = "Quitar «${t.label}»",
            message = "Los pagos ya hechos con este medio se conservan. ¿Quitarlo de la lista?",
            confirmText = "Quitar",
            onConfirm = viewModel::confirmPayMethodDelete,
            onDismiss = viewModel::dismissPayMethodDelete,
            destructive = true,
        )
    }
}

@Composable
private fun PayMethodFormDialog(viewModel: ConfiguracionViewModel) {
    val st by viewModel.manualPay.collectAsState()
    val f = st.form ?: return
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        if (bytes != null) viewModel.pickPayMethodQr(bytes, mime)
    }
    val options = st.codeOptionsFor(f.editingId).map { BendeyOption(it.code, it.name) }
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissPayMethodForm,
        title = if (f.editingId == null) "Nuevo medio de pago" else "Editar medio de pago",
        confirmText = if (f.saving) "Guardando…" else "Guardar",
        onConfirm = viewModel::savePayMethodForm,
        onDismiss = viewModel::dismissPayMethodForm,
        confirmEnabled = !f.saving,
        loading = f.saving,
        enableContentScroll = true,
        validationError = f.error,
    ) {
        if (f.editingId == null) {
            if (options.isEmpty()) {
                Text(
                    "No hay medios de pago sin usar en Caja y Bancos. Registra primero Yape, Plin o transferencia en Caja y Bancos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            } else {
                BendeySimpleSelect(
                    options = options,
                    selectedValue = f.methodCode,
                    onSelect = { code ->
                        viewModel.updatePayMethodForm {
                            it.copy(methodCode = code, label = it.label.ifBlank { options.firstOrNull { o -> o.value == code }?.label.orEmpty() })
                        }
                    },
                    label = "Medio de Caja y Bancos (donde entra la plata)",
                    enabled = !f.saving,
                )
            }
        } else {
            Text("Medio de Caja y Bancos: ${f.methodCode}", style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
        }
        BendeyTextField(f.label, { v -> viewModel.updatePayMethodForm { it.copy(label = v.take(100)) } }, "Nombre que ve el cliente", enabled = !f.saving)
        BendeyTextField(f.holder, { v -> viewModel.updatePayMethodForm { it.copy(holder = v.take(120)) } }, "Titular", enabled = !f.saving)
        BendeyTextField(
            f.accountNumber,
            { v -> viewModel.updatePayMethodForm { it.copy(accountNumber = v.take(60)) } },
            "Celular o número de cuenta",
            enabled = !f.saving,
        )
        BendeyTextField(f.cci, { v -> viewModel.updatePayMethodForm { it.copy(cci = v.take(40)) } }, "CCI (opcional)", enabled = !f.saving)
        BendeyTextField(
            f.instructions,
            { v -> viewModel.updatePayMethodForm { it.copy(instructions = v.take(255)) } },
            "Indicaciones (opcional)",
            enabled = !f.saving,
        )
        BendeySwitchRow(
            label = "Activo",
            checked = f.active,
            onCheckedChange = { v -> viewModel.updatePayMethodForm { it.copy(active = v) } },
            enabled = !f.saving,
        )
        Text("Imagen QR (opcional)", style = MaterialTheme.typography.labelMedium)
        val preview: Any? = f.pendingQr?.bytes
            ?: f.existingQrUrl.takeIf { it.isNotBlank() }?.let { ManualPaymentRules.resolveAssetUrl(viewModel.assetsBaseUrl, it) }
        if (preview != null) {
            Box(
                Modifier
                    .size(160.dp)
                    .clip(BendeyShapeTokens.xs)
                    .background(BendeyColors.SurfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = preview,
                    contentDescription = "Vista previa del QR",
                    modifier = Modifier.size(160.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            BendeyOutlinedButton(
                text = if (preview == null) "Elegir imagen" else "Cambiar imagen",
                onClick = { picker.launch("image/*") },
                enabled = !f.saving,
            )
            if (f.pendingQr != null) {
                BendeyTextButton(text = "Quitar selección", onClick = viewModel::clearPayMethodQr, enabled = !f.saving)
            }
        }
        st.methods.firstOrNull { it.id == f.editingId }?.let { method ->
            BendeyTextButton(
                text = "Quitar este medio",
                onClick = {
                    viewModel.dismissPayMethodForm()
                    viewModel.askPayMethodDelete(method)
                },
                enabled = !f.saving,
                textColor = BendeyColors.ErrorText,
            )
        }
    }
}
