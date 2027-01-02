package com.bendey.restaurant.feature.modificadores

import com.bendey.restaurant.core.domain.catalog.withoutOption
import com.bendey.restaurant.core.domain.catalog.limitsError
import com.bendey.restaurant.core.domain.catalog.withSelectionMode
import com.bendey.restaurant.core.ui.components.BendeySettingsOptionRow
import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeyCompactIconButton
import com.bendey.restaurant.core.ui.components.rememberDiscardGuard
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import com.bendey.restaurant.core.ui.components.BendeySnackMessage
import com.bendey.restaurant.core.ui.layout.BendeyContentWidth
import com.bendey.restaurant.core.ui.layout.bendeyCenteredMaxWidth
import com.bendey.restaurant.core.domain.locale.Money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyIconButton
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.designsystem.components.BendeySectionTitle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.components.BendeyManagementCard
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.ModifierGroup
import com.bendey.restaurant.core.domain.catalog.ModifierGroupFormInput
import com.bendey.restaurant.core.domain.catalog.ModifierOption
import com.bendey.restaurant.core.domain.catalog.ModifierSelectionMode
import com.bendey.restaurant.core.domain.catalog.withMinSelect
import com.bendey.restaurant.core.domain.catalog.withRequired
import com.bendey.restaurant.core.domain.products.CatalogSection
import com.bendey.restaurant.core.ui.components.CatalogSectionNav
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyNumberField
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.components.BendeyLazyColumn
import com.bendey.restaurant.core.ui.components.BendeyListPlaceholder
import com.bendey.restaurant.core.domain.copy.EmptyStatesCopy
import com.bendey.restaurant.core.domain.copy.ListStateDecider
import com.bendey.restaurant.core.domain.copy.showsPlaceholder
import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModificadoresScreen(
    onBack: () -> Unit = {},
    onOpenProductos: () -> Unit = {},
    onOpenCategorias: () -> Unit = {},
    onOpenAreasPreparacion: () -> Unit = {},
    onOpenCombos: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ModificadoresViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currency = Money.currencyFormat()

    BendeySnackMessage(
        message = state.snackMessage,
        onShow = onShowMessage,
        onConsume = viewModel::consumeSnackMessage,
    )

    PullToRefreshBox(
        isRefreshing = state.loading,
        onRefresh = viewModel::refresh,
        modifier = modifier.fillMaxSize().bendeyCenteredMaxWidth(BendeyContentWidth.List),
    ) {
        Column(Modifier.fillMaxSize()) {
            BendeyScreenToolbar(
                title = "Modificadores",
                subtitle = if (state.groups.size == 1) "1 grupo" else "${state.groups.size} grupos",
                onBack = onBack,
                actions = {
                    BendeyIconButton(
                        onClick = viewModel::refresh,
                        icon = Icons.Default.Refresh,
                        contentDescription = "Actualizar",
                    )
                    BendeyIconButton(
                        onClick = viewModel::openCreate,
                        icon = Icons.Default.Add,
                        contentDescription = "Nuevo grupo",
                    )
                },
            )
            CatalogSectionNav(
                current = CatalogSection.MODIFICADORES,
                onOpenProductos = onOpenProductos,
                onOpenCategorias = onOpenCategorias,
                onOpenModificadores = {},
                onOpenAreasPreparacion = onOpenAreasPreparacion,
                onOpenCombos = onOpenCombos,
            )
            val viewState = ListStateDecider.decide(state.loading, state.loadError, state.groups.size)
            state.error?.takeIf { !viewState.showsPlaceholder }?.let {
                Text(it, color = BendeyColors.Error, modifier = Modifier.padding(BendeySpacing.md))
            }
            val listState = rememberLazyListState()
            if (viewState.showsPlaceholder) {
                BendeyListPlaceholder(
                    viewState = viewState,
                    emptyCopy = EmptyStatesCopy.modificadores,
                    onRetry = viewModel::refresh,
                    onCreate = viewModel::openCreate,
                    modifier = Modifier.weight(1f),
                )
            } else BendeyLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(BendeySpacing.md),
                verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
            ) {
                items(state.groups, key = { it.id }) { group ->
                    ModifierGroupRow(
                        group = group,
                        currency = currency,
                        onEdit = { viewModel.openEdit(group.id) },
                        onDelete = { viewModel.requestDelete(group.id) },
                    )
                }
            }
        }
    }

    if (state.formOpen) {
        ModifierGroupFormDialog(
            form = state.form,
            loading = state.actionLoading,
            error = state.error,
            isEditing = state.editingId != null,
            onDismiss = viewModel::dismissForm,
            onFormChange = viewModel::updateForm,
            onSave = viewModel::save,
        )
    }

    state.deleteId?.let {
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = "Eliminar grupo",
            message = "¿Eliminar este grupo de modificadores?",
            onConfirm = viewModel::confirmDelete,
            confirmText = "Eliminar",
            destructive = true,
        )
    }
}

@Composable
private fun ModifierGroupRow(
    group: ModifierGroup,
    currency: NumberFormat,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    BendeyManagementCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(BendeySpacing.xxs)) {
                Text(group.name, fontWeight = FontWeight.SemiBold)
                Text(
                    "${group.selectionMode.label}${if (group.required) " · Obligatorio" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
                group.options.take(3).forEach { option ->
                    Text(
                        if (option.extraPrice > 0) "• ${option.name} (+${currency.format(option.extraPrice)})" else "• ${option.name}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (group.options.size > 3) {
                    Text("+${group.options.size - 3} más", style = MaterialTheme.typography.labelSmall)
                }
            }
            BendeyIconButton(
                onClick = onEdit,
                icon = Icons.Default.Edit,
                contentDescription = "Editar",
            )
            BendeyIconButton(
                onClick = onDelete,
                icon = Icons.Default.Delete,
                contentDescription = "Eliminar",
                tint = BendeyColors.Error,
            )
        }
    }
}

@Composable
private fun ModifierGroupFormDialog(
    form: ModifierGroupFormInput,
    loading: Boolean,
    error: String?,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onFormChange: ((ModifierGroupFormInput) -> ModifierGroupFormInput) -> Unit,
    onSave: () -> Unit,
) {
    val initial = remember { form }
    val close = rememberDiscardGuard(hasChanges = form != initial, onDiscard = onDismiss)
    BendeyFormDialog(
        onDismissRequest = close,
        title = if (isEditing) "Editar grupo" else "Nuevo grupo",
        confirmText = if (loading) "Guardando…" else "Guardar",
        onConfirm = onSave,
        onDismiss = close,
        confirmEnabled = !loading,
        loading = loading,
        enableContentScroll = true,
        validationError = error,
    ) {
        BendeyTextField(
            form.name,
            { v -> onFormChange { it.copy(name = v) } },
            "Nombre *",
            placeholder = "Término, cremas, agregados…",
        )
        BendeySettingsGroup(title = "¿Cuántas puede elegir el cliente?") {
            ModifierSelectionMode.entries.forEachIndexed { index, mode ->
                if (index > 0) BendeySettingsDivider()
                BendeySettingsOptionRow(
                    title = mode.label,
                    selected = form.selectionMode == mode,
                    onSelect = { onFormChange { it.withSelectionMode(mode) } },
                )
            }
        }
        BendeySwitchRow(
            label = "Obligatorio: no se puede pedir sin elegir",
            checked = form.required,
            onCheckedChange = { checked -> onFormChange { it.withRequired(checked) } },
        )
        // Con «Solo una» los límites ya están dichos; solo se muestran si venían distintos.
        if (form.selectionMode != ModifierSelectionMode.SINGLE || form.limitsError() != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
                BendeyNumberField(
                    (form.minSelect.toIntOrNull() ?: 0).toDouble(),
                    { v -> onFormChange { it.withMinSelect(v.toInt()) } },
                    "Mínimo",
                    allowDecimals = false,
                    modifier = Modifier.weight(1f),
                )
                BendeyNumberField(
                    (form.maxSelect.toIntOrNull() ?: 0).toDouble(),
                    { v -> onFormChange { it.copy(maxSelect = v.toInt().toString()) } },
                    "Máximo",
                    allowDecimals = false,
                    blankWhenZero = true,
                    placeholder = "Sin límite",
                    modifier = Modifier.weight(1f),
                )
            }
        }
        BendeySectionTitle(text = "Opciones")
        Text(
            "El extra se suma al precio. Vacío: no cuesta más.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
        form.options.forEachIndexed { index, option ->
            // Sin clave, al quitar una fila el precio escrito se quedaría pegado en la de abajo.
            key(form.options.size, index) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BendeyTextField(
                        option.name,
                        { v -> onFormChange { f -> f.copy(options = f.options.mapIndexed { i, o -> if (i == index) o.copy(name = v) else o }) } },
                        "Opción",
                        modifier = Modifier.weight(1f),
                    )
                    BendeyNumberField(
                        option.extraPrice,
                        { v -> onFormChange { f -> f.copy(options = f.options.mapIndexed { i, o -> if (i == index) o.copy(extraPrice = v) else o }) } },
                        "Extra",
                        minDecimals = 2,
                        blankWhenZero = true,
                        placeholder = "0.00",
                        modifier = Modifier.weight(0.6f),
                    )
                    BendeyCompactIconButton(
                        onClick = { onFormChange { f -> f.withoutOption(index) } },
                        icon = Icons.Default.Delete,
                        contentDescription = "Quitar opción",
                        tint = BendeyColors.Error,
                    )
                }
            }
        }
        BendeyTextButton(
            text = "Agregar opción",
            onClick = { onFormChange { it.copy(options = it.options + ModifierOption(name = "")) } },
        )
    }
}
