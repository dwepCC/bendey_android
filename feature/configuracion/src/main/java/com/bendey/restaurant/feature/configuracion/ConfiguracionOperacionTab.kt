package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.domain.locale.Money
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.designsystem.components.BendeySectionTitle
import com.bendey.restaurant.core.ui.components.BendeyIconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.bendey.restaurant.core.designsystem.components.BendeyCard
import com.bendey.restaurant.core.designsystem.components.BendeyManagementCard
import com.bendey.restaurant.core.designsystem.components.BendeyStatusChip
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.RestaurantEmployeeType
import com.bendey.restaurant.core.domain.ops.OpsControlsCopy
import com.bendey.restaurant.core.domain.catalog.RestaurantStaffManagementRow
import com.bendey.restaurant.core.ui.components.BendeyLazyColumn
import com.bendey.restaurant.core.ui.components.BendeyListPlaceholder
import com.bendey.restaurant.core.domain.copy.EmptyStatesCopy
import com.bendey.restaurant.core.domain.copy.ListStateDecider
import com.bendey.restaurant.core.domain.copy.showsPlaceholder
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyHorizontalScrollRow
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.layout.rememberBendeyLazyListContentPadding
import androidx.compose.ui.unit.dp

/**
 * Ajustes > Operación estaba todo en una pestaña: usuarios, controles de caja y seis tarjetas de
 * delivery, con el «+ Usuario» arriba y la lista de usuarios al final. Ahora son tres pestañas:
 * Personal, Operación y Delivery, cada una una sola lista que se desplaza completa (con el margen
 * de la barra inferior, para que la última fila no quede debajo de ella).
 */
@Composable
private fun ConfigSettingsList(
    modifier: Modifier,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    BendeyLazyColumn(
        state = rememberLazyListState(),
        contentPadding = rememberBendeyLazyListContentPadding(horizontal = 0.dp, top = BendeySpacing.xs),
        modifier = modifier.fillMaxSize(),
        content = content,
    )
}

/** Personal: quién trabaja en el restaurante, su rol y su PIN. */
@Composable
fun PersonalTab(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
    modifier: Modifier = Modifier,
) {
    ConfigSettingsList(modifier) {
        item(key = "staff-header") { OperacionStaffHeader(state, viewModel) }
        operacionStaffItems(state, viewModel)
    }
}

/** Operación: lo que controla la caja y la venta en el local. */
@Composable
fun OperacionTab(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
    modifier: Modifier = Modifier,
) {
    ConfigSettingsList(modifier) {
        item(key = "pin") {
            BendeyManagementCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
                    BendeySectionTitle(text = "PIN de anulación")
                    Text(
                        if (state.settings?.hasDeletionPin == true) "Configurado" else "Sin configurar",
                        style = MaterialTheme.typography.bodySmall,
                        color = BendeyColors.OnSurfaceVariant,
                    )
                    if (state.canManageRestaurantSettings) {
                        BendeyPrimaryButton("Configurar PIN", viewModel::openPinDialog, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item(key = "discounts") { DiscountControlCard(viewModel) }
        item(key = "pos-stock") { PosStockControlCard(viewModel) }
        // No aplica a Ecuador: su RIDE tiene formato propio.
        if (TenantLocaleHolder.current.isPeru) item(key = "receipt-detail") { ReceiptDetailCard(viewModel) }
    }
}

/** Delivery: reparto y pedidos del marketplace, en el orden en que se configuran. */
@Composable
fun DeliveryTab(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
    modifier: Modifier = Modifier,
) {
    ConfigSettingsList(modifier) {
        item(key = "earning") {
            BendeyManagementCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
                    BendeySectionTitle(text = "Ganancia por entrega")
                    val earning = state.settings?.deliveryEarningPerOrder ?: 0.0
                    Text(
                        if (earning > 0) Money.prefix() + "%.2f por entrega, mostrado en Bendey Delivery".format(earning) else "Sin configurar",
                        style = MaterialTheme.typography.bodySmall,
                        color = BendeyColors.OnSurfaceVariant,
                    )
                    if (state.canManageRestaurantSettings) {
                        BendeyPrimaryButton("Configurar monto", viewModel::openEarningDialog, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item(key = "fee") { DeliveryFeeCard(viewModel) }
        item(key = "rules") { DeliveryRulesCard(viewModel) }
        item(key = "zones") { DeliveryZonesCard(viewModel) }
        item(key = "cod") { CodCard(viewModel) }
        item(key = "manual-pay") { ManualPaymentCard(viewModel) }
    }
}

/** «Control de descuentos»: interruptor del restaurante (solo `s.m`; apagado por defecto). */
@Composable
private fun DiscountControlCard(viewModel: ConfiguracionViewModel) {
    val st by viewModel.discountControl.collectAsState()
    BendeyManagementCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            BendeySectionTitle(text = OpsControlsCopy.SECTION_TITLE)
            BendeySwitchRow(
                label = OpsControlsCopy.SWITCH_LABEL,
                checked = st.enabled,
                onCheckedChange = viewModel::setDiscountControl,
                enabled = st.canEdit && !st.saving && st.controls != null,
            )
            Text(OpsControlsCopy.SWITCH_HELP, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
            if (!st.canEdit) {
                Text(
                    "Solo el administrador puede cambiar este control.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            st.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.ErrorText) }
        }
    }
}

/** "Tarifa de delivery" (D2.0): resumen + botón que abre el diálogo (solo con `s.m`; sin él es solo lectura). */
@Composable
private fun DeliveryFeeCard(viewModel: ConfiguracionViewModel) {
    val fee by viewModel.deliveryFee.collectAsState()
    BendeyManagementCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            BendeySectionTitle(text = DeliveryFeeCopy.SECTION_TITLE)
            Text(
                fee.summary,
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
            )
            if (fee.canEdit) {
                BendeyPrimaryButton("Configurar tarifa", viewModel::openDeliveryFeeDialog, modifier = Modifier.fillMaxWidth())
            } else {
                Text(
                    DeliveryFeeCopy.READ_ONLY_HINT,
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
        }
    }
}

/**
 * "Pago contra entrega" (D2b): interruptor con su texto de apoyo. Solo `s.m` lo mueve; sin él es solo lectura.
 * Encender pide confirmación; un rechazo del servidor (503) se muestra aquí y el interruptor queda apagado.
 */
@Composable
private fun CodCard(viewModel: ConfiguracionViewModel) {
    val cod by viewModel.cod.collectAsState()
    BendeyManagementCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            BendeySectionTitle(text = DeliveryCopy.text("cod.title"))
            BendeySwitchRow(
                label = DeliveryCopy.text("cod.switch"),
                checked = cod.enabled,
                onCheckedChange = viewModel::toggleCod,
                enabled = cod.canEdit && !cod.saving,
            )
            Text(
                DeliveryCopy.text("cod.help"),
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
            )
            if (!cod.canEdit) {
                Text(
                    DeliveryCopy.text("cod.read_only"),
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            cod.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.ErrorText)
            }
        }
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
private fun OperacionStaffHeader(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    Row(
        Modifier.fillMaxWidth().padding(BendeySpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BendeySectionTitle(text = "Usuarios del restaurante")
            if (state.staffRows.isNotEmpty()) {
                Text(
                    staffCountLabel(state.staffRows),
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
        }
        if (state.canManageRestaurantSettings) {
            BendeyPrimaryButton("+ Usuario", viewModel::openCreateStaff, fillWidth = false)
        }
    }
}

/** Usuarios del restaurante, como filas de la misma lista que las tarjetas de ajustes. */
private fun LazyListScope.operacionStaffItems(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
) {
    if (state.staffLoading && state.staffRows.isEmpty()) {
        item(key = "staff-loading") {
            Text("Cargando usuarios…", modifier = Modifier.padding(BendeySpacing.md), color = BendeyColors.OnSurfaceVariant)
        }
    } else if (state.staffRows.isEmpty()) {
        item(key = "staff-empty") {
            val viewState = ListStateDecider.decide(state.staffLoading, state.staffLoadError, state.staffRows.size)
            BendeyListPlaceholder(
                viewState = viewState,
                emptyCopy = EmptyStatesCopy.personal,
                onRetry = viewModel::loadStaffManagement,
                onCreate = viewModel::openCreateStaff,
                canAct = state.canManageRestaurantSettings,
                modifier = Modifier.fillMaxWidth().padding(BendeySpacing.md),
            )
        }
    } else {
        item(key = "staff-gap") { Spacer(Modifier.height(BendeySpacing.xs)) }
        items(sortStaffForSettings(state.staffRows), key = { it.userId }) { row ->
            Box(Modifier.padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs)) {
                StaffManagementCard(
                    row = row,
                    onEdit = { viewModel.openEditStaff(row) },
                    canEdit = state.canManageRestaurantSettings,
                )
            }
        }
    }
}

@Composable
private fun StaffManagementCard(
    row: RestaurantStaffManagementRow,
    onEdit: () -> Unit,
    canEdit: Boolean,
) {
    BendeyCard(
        containerColor = BendeyColors.Surface,
        contentPadding = PaddingValues(BendeySpacing.cardPadding),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs)) {
                Text(row.name.ifBlank { row.email }, fontWeight = FontWeight.SemiBold)
                Text(row.email, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
                    BendeyStatusChip(
                        label = RestaurantEmployeeType.fromApi(row.employeeType).label,
                        accentColor = if (row.profileComplete) BendeyColors.Primary else BendeyColors.Warning,
                    )
                    if (row.hasPin) BendeyStatusChip("PIN", BendeyColors.AccentTeal)
                    if (!row.active) BendeyStatusChip("Inactivo", BendeyColors.Error)
                }
                if (row.branchNames.isNotEmpty()) {
                    Text(
                        row.branchNames.joinToString(", "),
                        style = MaterialTheme.typography.labelSmall,
                        color = BendeyColors.OnSurfaceVariant,
                    )
                }
            }
            if (canEdit) {
                BendeyIconButton(
                    onClick = onEdit,
                    icon = Icons.Default.Edit,
                    contentDescription = "Editar",
                )
            }
        }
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
    BendeyTextField(form.email, { v -> viewModel.updateStaffCreateForm { it.copy(email = v) } }, "Email")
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

/** «Stock en el POS»: ícono de stock en las tarjetas del POS y de la mesa (solo `s.m`; apagado por defecto). */
@Composable
private fun PosStockControlCard(viewModel: ConfiguracionViewModel) {
    val st by viewModel.posStockControl.collectAsState()
    BendeyManagementCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            BendeySectionTitle(text = OpsControlsCopy.POS_STOCK_TITLE)
            BendeySwitchRow(
                label = OpsControlsCopy.POS_STOCK_LABEL,
                checked = st.enabled,
                onCheckedChange = viewModel::setShowPosStock,
                enabled = st.canEdit && !st.saving && st.controls != null,
            )
            Text(OpsControlsCopy.POS_STOCK_HELP, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
            if (!st.canEdit) {
                Text(
                    "Solo el administrador puede cambiar este control.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            st.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.ErrorText) }
        }
    }
}

/** «Detalle de productos en comprobantes»: los productos de cada combo en ticket y PDF (solo `s.m`; apagado por defecto). */
@Composable
private fun ReceiptDetailCard(viewModel: ConfiguracionViewModel) {
    val st by viewModel.receiptDetail.collectAsState()
    BendeyManagementCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xxs),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            BendeySectionTitle(text = OpsControlsCopy.RECEIPT_DETAIL_TITLE)
            BendeySwitchRow(
                label = OpsControlsCopy.RECEIPT_DETAIL_LABEL,
                checked = st.enabled,
                onCheckedChange = viewModel::setDetailComboItems,
                enabled = st.canEdit && !st.saving && st.controls != null,
            )
            Text(OpsControlsCopy.RECEIPT_DETAIL_HELP, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
            if (!st.canEdit) {
                Text(
                    "Solo el administrador puede cambiar este control.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            st.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.ErrorText) }
        }
    }
}
