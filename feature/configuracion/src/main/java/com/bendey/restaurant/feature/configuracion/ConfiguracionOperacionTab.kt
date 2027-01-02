package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsSwitchRow
import com.bendey.restaurant.core.ui.components.BendeySettingsTone
import androidx.compose.material.icons.filled.PersonAdd
import com.bendey.restaurant.core.domain.locale.Money
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.designsystem.components.BendeySectionTitle
import androidx.compose.material3.MaterialTheme
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.bendey.restaurant.core.domain.delivery.DeliveryCopy
import com.bendey.restaurant.core.domain.delivery.DeliveryFeeCopy
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.domain.delivery.DeliveryFeeRules
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.RestaurantEmployeeType
import com.bendey.restaurant.core.domain.ops.OpsControlsCopy
import com.bendey.restaurant.core.domain.catalog.RestaurantStaffManagementRow
import com.bendey.restaurant.core.ui.components.BendeyListPlaceholder
import com.bendey.restaurant.core.domain.copy.EmptyStatesCopy
import com.bendey.restaurant.core.domain.copy.ListStateDecider
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyHorizontalScrollRow
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeyTextField

/** Personal: quién trabaja en el restaurante, su rol y su PIN. */
@Composable
fun PersonalTab(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
    modifier: Modifier = Modifier,
) {
    val canEdit = state.canManageRestaurantSettings
    ConfigSettingsList(modifier) {
        when {
            state.staffRows.isEmpty() && state.staffLoading -> item(key = "cargando") { ConfigNote("Cargando usuarios…") }
            state.staffRows.isEmpty() -> item(key = "vacio") {
                BendeyListPlaceholder(
                    viewState = ListStateDecider.decide(state.staffLoading, state.staffLoadError, state.staffRows.size),
                    emptyCopy = EmptyStatesCopy.personal,
                    onRetry = viewModel::loadStaffManagement,
                    onCreate = viewModel::openCreateStaff,
                    canAct = canEdit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> {
                if (canEdit) {
                    item(key = "nuevo") {
                        BendeySettingsGroup(title = null) {
                            BendeySettingsRow(title = "Agregar usuario", icon = Icons.Default.PersonAdd, onClick = viewModel::openCreateStaff)
                        }
                    }
                }
                item(key = "usuarios") {
                    BendeySettingsGroup(title = staffCountLabel(state.staffRows)) {
                        sortStaffForSettings(state.staffRows).forEachIndexed { index, row ->
                            if (index > 0) BendeySettingsDivider()
                            BendeySettingsRow(
                                title = row.name.ifBlank { row.email },
                                subtitle = staffSummary(row),
                                onClick = if (canEdit) ({ viewModel.openEditStaff(row) }) else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** «Mozo · Con PIN · Local principal» y el correo debajo. */
private fun staffSummary(row: RestaurantStaffManagementRow): String {
    val details = listOfNotNull(
        "Inactivo".takeIf { !row.active },
        RestaurantEmployeeType.fromApi(row.employeeType).label,
        if (row.hasPin) "Con PIN" else "Sin PIN",
        row.branchNames.joinToString(", ").ifBlank { null },
    ).joinToString(" · ")
    return if (row.name.isBlank() || row.email.isBlank()) details else "$details\n${row.email}"
}

/** Ventas y permisos: lo que controla la caja y la venta en el local. */
@Composable
fun OperacionTab(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
    modifier: Modifier = Modifier,
) {
    val discounts by viewModel.discountControl.collectAsState()
    val stock by viewModel.posStockControl.collectAsState()
    val detail by viewModel.receiptDetail.collectAsState()
    ConfigSettingsList(modifier) {
        if (!state.canManageRestaurantSettings) {
            item(key = "solo-lectura") { ConfigNote("Solo el administrador puede cambiar estos ajustes.") }
        }
        item(key = "pin") {
            val hasPin = state.settings?.hasDeletionPin == true
            BendeySettingsGroup(title = "Anulaciones", note = "Se pide para anular un plato o un pedido.") {
                BendeySettingsRow(
                    title = "PIN de anulación",
                    subtitle = if (hasPin) "Configurado" else "Sin configurar",
                    tone = if (hasPin) BendeySettingsTone.Ok else BendeySettingsTone.Problem,
                    onClick = if (state.canManageRestaurantSettings) ({ viewModel.openPinDialog() }) else null,
                )
            }
        }
        item(key = "ventas") {
            BendeySettingsGroup(title = "Al vender") {
                BendeySettingsSwitchRow(
                    title = OpsControlsCopy.SWITCH_LABEL,
                    subtitle = OpsControlsCopy.SWITCH_HELP,
                    checked = discounts.enabled,
                    onCheckedChange = viewModel::setDiscountControl,
                    enabled = discounts.canEdit && !discounts.saving && discounts.controls != null,
                )
                ConfigGroupError(discounts.error)
                BendeySettingsDivider()
                BendeySettingsSwitchRow(
                    title = OpsControlsCopy.POS_STOCK_LABEL,
                    subtitle = OpsControlsCopy.POS_STOCK_HELP,
                    checked = stock.enabled,
                    onCheckedChange = viewModel::setShowPosStock,
                    enabled = stock.canEdit && !stock.saving && stock.controls != null,
                )
                ConfigGroupError(stock.error)
            }
        }
        // No aplica a Ecuador: su RIDE tiene formato propio.
        if (TenantLocaleHolder.current.isPeru) {
            item(key = "comprobantes") {
                BendeySettingsGroup(title = "Comprobantes") {
                    BendeySettingsSwitchRow(
                        title = OpsControlsCopy.RECEIPT_DETAIL_LABEL,
                        subtitle = OpsControlsCopy.RECEIPT_DETAIL_HELP,
                        checked = detail.enabled,
                        onCheckedChange = viewModel::setDetailComboItems,
                        enabled = detail.canEdit && !detail.saving && detail.controls != null,
                    )
                    ConfigGroupError(detail.error)
                }
            }
        }
    }
}

/** Delivery: reparto y pedidos del marketplace, en el orden en que se configuran. */
@Composable
fun DeliveryTab(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
    modifier: Modifier = Modifier,
) {
    val fee by viewModel.deliveryFee.collectAsState()
    ConfigSettingsList(modifier) {
        if (!state.canManageRestaurantSettings) {
            item(key = "solo-lectura") { ConfigNote("Solo el administrador puede cambiar estos ajustes.") }
        }
        item(key = "precios") {
            val earning = state.settings?.deliveryEarningPerOrder ?: 0.0
            BendeySettingsGroup(title = "Precios") {
                BendeySettingsRow(
                    title = DeliveryFeeCopy.SECTION_TITLE,
                    subtitle = fee.summary,
                    onClick = if (fee.canEdit) ({ viewModel.openDeliveryFeeDialog() }) else null,
                )
                BendeySettingsDivider()
                BendeySettingsRow(
                    title = "Ganancia del repartidor",
                    subtitle = if (earning > 0) Money.prefix() + "%.2f por entrega. La ve en Bendey Delivery.".format(earning) else "Sin configurar",
                    onClick = if (state.canManageRestaurantSettings) ({ viewModel.openEarningDialog() }) else null,
                )
            }
        }
        item(key = "reglas") { DeliveryRulesCard(viewModel) }
        item(key = "zonas") { DeliveryZonesCard(viewModel) }
        item(key = "contra-entrega") { CodCard(viewModel) }
        item(key = "captura") { ManualPaymentCard(viewModel) }
    }
}

/**
 * "Pago contra entrega" (D2b): solo `s.m` lo mueve; sin él es solo lectura. Encender pide confirmación; un
 * rechazo del servidor (503) se muestra aquí y el interruptor queda apagado.
 */
@Composable
private fun CodCard(viewModel: ConfiguracionViewModel) {
    val cod by viewModel.cod.collectAsState()
    BendeySettingsGroup(title = DeliveryCopy.text("cod.title")) {
        BendeySettingsSwitchRow(
            title = DeliveryCopy.text("cod.switch"),
            subtitle = DeliveryCopy.text("cod.help"),
            checked = cod.enabled,
            onCheckedChange = viewModel::toggleCod,
            enabled = cod.canEdit && !cod.saving,
        )
        ConfigGroupError(cod.error)
    }
    if (cod.confirmOpen) {
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissCodConfirm,
            title = { Text(DeliveryCopy.text("cod.confirm_title")) },
            text = { Text(DeliveryCopy.text("cod.confirm_text")) },
            confirmButton = {
                BendeyPrimaryButton(
                    text = DeliveryCopy.text("cod.confirm_action"),
                    onClick = viewModel::confirmCodEnable,
                    fillWidth = false,
                )
            },
            dismissButton = { BendeyTextButton(text = "Volver", onClick = viewModel::dismissCodConfirm) },
        )
    }
}

/** Diálogo de la tarifa: interruptor, monto y "Opciones fiscales" (afectación al IGV). */
@Composable
fun DeliveryFeeDialog(viewModel: ConfiguracionViewModel) {
    val fee by viewModel.deliveryFee.collectAsState()
    if (!fee.dialogOpen) return
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissDeliveryFeeDialog,
        title = DeliveryFeeCopy.SECTION_TITLE,
        confirmText = if (fee.saving) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveDeliveryFee,
        onDismiss = viewModel::dismissDeliveryFeeDialog,
        confirmEnabled = !fee.saving,
        loading = fee.saving,
        enableContentScroll = true,
        validationError = fee.error,
    ) {
        BendeySwitchRow(
            label = DeliveryFeeCopy.SWITCH_LABEL,
            checked = fee.enabled,
            onCheckedChange = viewModel::setDeliveryFeeEnabled,
            enabled = !fee.saving,
        )
        BendeyTextField(
            value = fee.amountText,
            onValueChange = viewModel::setDeliveryFeeAmount,
            label = DeliveryFeeCopy.AMOUNT_LABEL,
            placeholder = "0.00",
            enabled = !fee.saving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        BendeySectionTitle(text = DeliveryFeeCopy.FISCAL_TITLE)
        BendeySimpleSelect(
            options = DeliveryFeeRules.affectations.map { BendeyOption(it.first, it.second) },
            selectedValue = fee.affectation,
            onSelect = viewModel::setDeliveryFeeAffectation,
            label = DeliveryFeeCopy.AFFECTATION_LABEL,
            enabled = !fee.saving,
        )
        Text(
            DeliveryFeeCopy.FISCAL_HINT,
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
        Text(
            DeliveryFeeCopy.NEW_ORDERS_NOTICE,
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
}

@Composable
fun StaffCreateDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    if (!state.staffCreateOpen) return
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissCreateStaff,
        title = "Nuevo usuario",
        confirmText = if (state.actionLoading) "Guardando…" else "Guardar",
        onConfirm = viewModel::confirmCreateStaff,
        onDismiss = viewModel::dismissCreateStaff,
        confirmEnabled = !state.actionLoading,
        loading = state.actionLoading,
        enableContentScroll = true,
        // Mismo hallazgo que CloseCashDialog/ProveedorFormDialog: un rechazo del backend (PIN
        // duplicado, email inválido, etc.) se guardaba en `state.error` pero nunca se pintaba acá.
        validationError = state.error,
    ) {
        StaffCreateFields(state, viewModel)
    }
}

@Composable
fun StaffEditDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    if (!state.staffEditOpen) return
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissEditStaff,
        title = "Editar usuario",
        confirmText = if (state.actionLoading) "Guardando…" else "Guardar",
        onConfirm = viewModel::confirmEditStaff,
        onDismiss = viewModel::dismissEditStaff,
        confirmEnabled = !state.actionLoading,
        loading = state.actionLoading,
        enableContentScroll = true,
        validationError = state.error,
    ) {
        StaffEditFields(state, viewModel)
    }
}

@Composable
private fun StaffCreateFields(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    val form = state.staffCreateForm
    BendeyTextField(form.name, { v -> viewModel.updateStaffCreateForm { it.copy(name = v) } }, "Nombre")
    BendeyTextField(form.email, { v -> viewModel.updateStaffCreateForm { it.copy(email = v) } }, "Correo")
    BendeyTextField(form.phone, { v -> viewModel.updateStaffCreateForm { it.copy(phone = v) } }, "Teléfono (opcional)")
    EmployeeTypePicker(form.employeeType) { type ->
        viewModel.updateStaffCreateForm { it.copy(employeeType = type) }
    }
    BendeyTextField(form.pin, { v ->
        viewModel.updateStaffCreateForm { it.copy(pin = v.filter { c -> c.isDigit() }.take(6)) }
    }, "PIN acceso (4-6 dígitos)")
    BranchMultiSelect(state.branches, form.branchIds, viewModel::toggleStaffCreateBranch)
}

@Composable
private fun StaffEditFields(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    val form = state.staffEditForm
    Text(form.name, fontWeight = FontWeight.SemiBold)
    Text(form.email, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
    EmployeeTypePicker(form.employeeType) { type ->
        viewModel.updateStaffEditForm { it.copy(employeeType = type) }
    }
    BendeyTextField(form.pin, { v ->
        viewModel.updateStaffEditForm { it.copy(pin = v.filter { c -> c.isDigit() }.take(6), clearPin = false) }
    }, "Nuevo PIN (opcional)")
    BendeySwitchRow(
        label = "Quitar PIN",
        checked = form.clearPin,
        onCheckedChange = { checked ->
            viewModel.updateStaffEditForm { it.copy(clearPin = checked, pin = if (checked) "" else it.pin) }
        },
    )
    BendeySwitchRow(
        label = OpsControlsCopy.STAFF_SWITCH_LABEL,
        checked = form.canDiscount,
        onCheckedChange = { checked -> viewModel.updateStaffEditForm { it.copy(canDiscount = checked) } },
    )
    if (form.employeeType.isNotBlank()) {
        BranchMultiSelect(state.branches, form.branchIds, viewModel::toggleStaffEditBranch)
    }
}

@Composable
private fun EmployeeTypePicker(selected: String, onSelect: (String) -> Unit) {
    val options = RestaurantEmployeeType.entries
        .filter { it != RestaurantEmployeeType.NONE }
        .map { BendeyOption(it.apiValue, it.label) } +
        listOf(BendeyOption("", "Sin acceso"))
    BendeySimpleSelect(
        options = options,
        selectedValue = selected,
        onSelect = onSelect,
        label = "Rol",
    )
}

@Composable
private fun BranchMultiSelect(
    branches: List<com.bendey.restaurant.core.domain.catalog.BranchItem>,
    selectedIds: List<Int>,
    onToggle: (Int) -> Unit,
) {
    Text("Sucursales", style = MaterialTheme.typography.labelMedium)
    BendeyHorizontalScrollRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
    ) {
        branches.filter { it.active }.forEach { branch ->
            BendeyFilterChip(
                selected = selectedIds.contains(branch.id),
                onClick = { onToggle(branch.id) },
                label = { Text(branch.name) },
            )
        }
    }
}
