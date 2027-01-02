package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsTone
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import com.bendey.restaurant.core.ui.layout.BendeyContentWidth
import com.bendey.restaurant.core.ui.layout.bendeyCenteredMaxWidth
import com.bendey.restaurant.core.domain.locale.CountryText
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.Money
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.billing.DocumentSeries
import com.bendey.restaurant.core.domain.catalog.BranchItem
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyHorizontalScrollRow
import com.bendey.restaurant.core.ui.components.BendeyIconButton
import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.components.BendeyTextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfiguracionScreen(
    onBack: () -> Unit = {},
    onOpenPrinting: () -> Unit = {},
    onNavigateToSubscription: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ConfiguracionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Menú digital se guarda con botón: aquí se sabe si quedó algo sin guardar antes de salir.
    val menuViewModel = if (state.tab == ConfigTab.MENU_DIGITAL) hiltViewModel<MenuDigitalViewModel>() else null
    val marketplaceViewModel = if (state.tab == ConfigTab.MARKETPLACE) hiltViewModel<MarketplaceViewModel>() else null
    val menuState = menuViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    var confirmDiscard by remember { mutableStateOf(false) }
    val leave = { if (!viewModel.closeSection()) onBack() }
    val goBack = { if (menuState?.dirty == true) confirmDiscard = true else leave() }
    val reload = {
        when {
            menuViewModel != null -> if (menuState?.dirty != true) menuViewModel.load()
            marketplaceViewModel != null -> {
                marketplaceViewModel.load()
                marketplaceViewModel.loadHours()
            }
            else -> viewModel.reloadAll()
        }
    }
    BackHandler(enabled = state.tab != null) { goBack() }

    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = { reload() }, modifier = modifier.fillMaxSize().bendeyCenteredMaxWidth(BendeyContentWidth.Form)) {
        Column(Modifier.fillMaxSize()) {
            BendeyScreenToolbar(
                title = state.tab?.title ?: "Configuración",
                subtitle = if (state.tab == null) state.config?.tradeName?.ifBlank { state.config?.businessName } else null,
                onBack = { goBack() },
                actions = {
                    if (menuViewModel != null && menuState?.dirty == true) {
                        BendeyTextButton(
                            text = if (menuState.saving) "Guardando…" else "Guardar",
                            onClick = menuViewModel::save,
                            enabled = !menuState.saving,
                        )
                    } else {
                        BendeyIconButton(
                            onClick = onOpenHelp,
                            icon = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Ayuda",
                        )
                        BendeyIconButton(
                            onClick = { reload() },
                            icon = Icons.Default.Refresh,
                            contentDescription = "Actualizar",
                        )
                    }
                },
            )
            // Con un formulario abierto el error ya se ve dentro de él.
            if (!state.anyFormOpen) {
                state.error?.let {
                    Text(it, color = BendeyColors.ErrorText, modifier = Modifier.padding(horizontal = BendeySpacing.s16, vertical = BendeySpacing.s8))
                }
            }
            val content = Modifier.weight(1f).fillMaxWidth()
            key(state.tab) {
                when (state.tab) {
                    null -> ConfigIndex(state, viewModel, onOpenPrinting, content)
                    ConfigTab.GENERAL -> GeneralTab(state, viewModel, content)
                    ConfigTab.PERSONAL -> PersonalTab(state, viewModel, content)
                    ConfigTab.OPERACION -> OperacionTab(state, viewModel, content)
                    ConfigTab.DELIVERY -> DeliveryTab(state, viewModel, content)
                    ConfigTab.BRANCHES -> BranchesTab(state, viewModel, content)
                    ConfigTab.SERIES -> SeriesTab(state, viewModel, onNavigateToSubscription, content)
                    ConfigTab.MENU_DIGITAL -> MenuDigitalTab(modifier = content)
                    ConfigTab.MARKETPLACE -> MarketplaceTab(modifier = content)
                }
            }
        }
    }

    if (confirmDiscard) {
        BendeyAlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = "¿Salir sin guardar?",
            message = "Cambiaste el menú digital y todavía no lo guardaste.",
            confirmText = "Salir sin guardar",
            dismissText = "Seguir aquí",
            onConfirm = {
                confirmDiscard = false
                menuViewModel?.discardChanges()
                leave()
            },
        )
    }
    if (state.configFormOpen) ConfigFormDialog(state, viewModel)
    if (state.sunatFormOpen) SunatFormDialog(state, viewModel)
    if (state.pinDialogOpen) PinDialog(state, viewModel)
    if (state.earningDialogOpen) EarningDialog(state, viewModel)
    DeliveryFeeDialog(viewModel)
    StaffCreateDialog(state, viewModel)
    StaffEditDialog(state, viewModel)
    if (state.branchFormOpen) BranchFormDialog(state, viewModel)
    if (state.serviceChargeDialogBranchId != null) ServiceChargeFormDialog(state, viewModel)
    if (state.saleDetailDialogBranchId != null) SaleDetailFormDialog(state, viewModel)
    if (state.seriesFormOpen) SeriesFormDialog(state, viewModel)
    state.deleteBranchId?.let {
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissDeleteBranch,
            title = "Eliminar sucursal",
            message = "¿Eliminar esta sucursal?",
            confirmText = "Eliminar",
            onConfirm = viewModel::confirmDeleteBranch,
            confirmEnabled = !state.actionLoading,
            onDismiss = viewModel::dismissDeleteBranch,
            destructive = true,
        )
    }
    state.deleteSeriesId?.let {
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissDeleteSeries,
            title = "Eliminar serie",
            message = "¿Eliminar esta serie de comprobante?",
            confirmText = "Eliminar",
            onConfirm = viewModel::confirmDeleteSeries,
            confirmEnabled = !state.actionLoading,
            onDismiss = viewModel::dismissDeleteSeries,
            destructive = true,
        )
    }
}

private val ConfiguracionUiState.anyFormOpen: Boolean
    get() = configFormOpen || sunatFormOpen || pinDialogOpen || earningDialogOpen || branchFormOpen ||
        seriesFormOpen || staffCreateOpen || staffEditOpen

/** Lista de secciones: todo a la vista y con una línea que dice qué hay dentro. */
@Composable
private fun ConfigIndex(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
    onOpenPrinting: () -> Unit,
    modifier: Modifier,
) {
    ConfigSettingsList(modifier) {
        item(key = "negocio") {
            BendeySettingsGroup(title = "Mi negocio") {
                SectionRow(ConfigTab.GENERAL, "Datos del negocio y tasa de ${LabelKey.TAX_NAME.text}", Icons.Default.Storefront, viewModel)
                BendeySettingsDivider()
                SectionRow(ConfigTab.BRANCHES, "Locales, ${LabelKey.SERVICE_CHARGE.peruAs("recargo al consumo").lowercase()} y venta por consumo", Icons.Default.LocationOn, viewModel)
                BendeySettingsDivider()
                SectionRow(ConfigTab.SERIES, "Numeración de ${LabelKey.DOC_RECEIPT.text.lowercase()}s, ${LabelKey.DOC_INVOICE.text.lowercase()}s y notas", Icons.Default.Receipt, viewModel)
            }
        }
        item(key = "diario") {
            BendeySettingsGroup(title = "Trabajo diario") {
                SectionRow(ConfigTab.PERSONAL, "Usuarios, su rol y su PIN de acceso", Icons.Default.Group, viewModel)
                BendeySettingsDivider()
                SectionRow(ConfigTab.OPERACION, "PIN para anular, descuentos y stock al vender", Icons.Default.PointOfSale, viewModel)
            }
        }
        item(key = "en-linea") {
            BendeySettingsGroup(title = "Pedidos en línea") {
                SectionRow(ConfigTab.DELIVERY, "Tarifa, zonas, pedido mínimo y formas de cobro", Icons.Default.DeliveryDining, viewModel)
                BendeySettingsDivider()
                SectionRow(ConfigTab.MENU_DIGITAL, "Tu carta en la web, su QR y su diseño", Icons.Default.QrCode2, viewModel)
                BendeySettingsDivider()
                SectionRow(ConfigTab.MARKETPLACE, "Aparecer en Bendey Cliente, horario y pausas", Icons.Default.ShoppingBag, viewModel)
            }
        }
        item(key = "equipo") {
            BendeySettingsGroup(title = "Este equipo") {
                BendeySettingsRow(
                    title = "Impresoras",
                    subtitle = "Comandas, precuenta y comprobantes",
                    icon = Icons.Default.Print,
                    onClick = onOpenPrinting,
                )
            }
        }
        if (state.firstStepsHidden || state.firstStepsMessage != null) {
            item(key = "primeros-pasos") {
                BendeySettingsGroup(title = "Ayuda") {
                    BendeySettingsRow(
                        title = if (state.firstStepsHidden) "Mostrar primeros pasos" else "Primeros pasos",
                        subtitle = state.firstStepsMessage ?: "La lista para dejar tu restaurante listo.",
                        tone = when {
                            state.firstStepsMessage == null -> BendeySettingsTone.Neutral
                            state.firstStepsMessageIsError -> BendeySettingsTone.Problem
                            else -> BendeySettingsTone.Ok
                        },
                        icon = Icons.Default.Checklist,
                        onClick = if (state.firstStepsHidden) ({ viewModel.showFirstSteps() }) else null,
                        enabled = !state.firstStepsBusy,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionRow(tab: ConfigTab, subtitle: String, icon: ImageVector, viewModel: ConfiguracionViewModel) {
    BendeySettingsRow(title = tab.title, subtitle = subtitle, icon = icon, onClick = { viewModel.setTab(tab) })
}

@Composable
private fun GeneralTab(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel, modifier: Modifier) {
    val canEdit = state.canManageRestaurantSettings
    ConfigSettingsList(modifier) {
        if (!canEdit) item(key = "solo-lectura") { ConfigNote("Solo el administrador puede cambiar estos datos.") }
        state.config?.let { config ->
            item(key = "legal") {
                BendeySettingsGroup(title = "Datos legales") {
                    BendeySettingsRow(title = LabelKey.TAX_ID.text, subtitle = config.ruc)
                    BendeySettingsDivider()
                    BendeySettingsRow(title = "Razón social", subtitle = config.businessName)
                }
            }
            item(key = "contacto") {
                BendeySettingsGroup(title = "Datos de contacto", note = "Salen en tus comprobantes.") {
                    val edit: (() -> Unit)? = if (canEdit) ({ viewModel.openEditConfig() }) else null
                    listOf(
                        "Nombre comercial" to config.tradeName,
                        "Dirección" to config.address,
                        "Teléfono" to config.phone,
                        "Correo" to config.email,
                    ).forEachIndexed { index, (label, value) ->
                        if (index > 0) BendeySettingsDivider()
                        BendeySettingsRow(title = label, subtitle = value.ifBlank { "Sin completar" }, onClick = edit)
                    }
                }
            }
        }
        state.sunat?.let { sunat ->
            item(key = "impuesto") {
                // Ecuador: el IVA se elige en cada producto; no hay tasa única, NRUS ni Amazonía que editar.
                val countryRates = TenantLocaleHolder.current.countryTaxRates
                BendeySettingsGroup(title = "${LabelKey.TAX_AUTHORITY.text} e ${LabelKey.TAX_NAME.text}") {
                    if (countryRates == null) {
                        BendeySettingsRow(
                            title = "Tasa de ${LabelKey.TAX_NAME.text}",
                            subtitle = listOfNotNull(
                                "${normalizeIgvRateOption(sunat.taxRate)} %",
                                "Nuevo RUS".takeIf { sunat.isNRUS },
                                "Beneficio de la Amazonía".takeIf { sunat.hasAmazonBenefit },
                            ).joinToString(" · "),
                            onClick = if (canEdit) ({ viewModel.openEditSunat() }) else null,
                        )
                    } else {
                        BendeySettingsRow(
                            title = "Tarifa de ${LabelKey.TAX_NAME.text}",
                            subtitle = "Se elige en cada producto: " + countryRates.joinToString { it.label } + ".",
                        )
                    }
                    BendeySettingsDivider()
                    BendeySettingsRow(
                        title = "Facturación electrónica",
                        subtitle = if (sunat.sunatEnabled) "Activa" else "Desactivada",
                        tone = if (sunat.sunatEnabled) BendeySettingsTone.Ok else BendeySettingsTone.Neutral,
                    )
                }
            }
        }
    }
}

@Composable
private fun BranchesTab(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel, modifier: Modifier) {
    val canManage = state.canManageRestaurantSettings
    ConfigSettingsList(modifier) {
        if (canManage) {
            item(key = "nueva") {
                BendeySettingsGroup(title = null) {
                    BendeySettingsRow(title = "Agregar sucursal", icon = Icons.Default.Add, onClick = viewModel::openCreateBranch)
                }
            }
        }
        items(state.branches, key = { it.id }) { branch -> BranchGroup(branch, viewModel, canManage) }
    }
}

/** Una sucursal con todo lo suyo escrito: antes eran cuatro íconos sin nombre. */
@Composable
private fun BranchGroup(branch: BranchItem, viewModel: ConfiguracionViewModel, canManage: Boolean) {
    BendeySettingsGroup(title = branch.name + if (branch.isMain && !branch.name.contains("principal", ignoreCase = true)) " · Principal" else "") {
        BendeySettingsRow(
            title = "Datos de la sucursal",
            subtitle = listOfNotNull(
                branch.address.ifBlank { null },
                branch.fiscalDomicileCode.ifBlank { null }?.let { "Domicilio fiscal: $it" },
                "Inactiva".takeIf { !branch.active },
            ).joinToString(" · ").ifBlank { "Sin dirección" },
            onClick = if (canManage) ({ viewModel.openEditBranch(branch) }) else null,
        )
        if (canManage) {
            BendeySettingsDivider()
            BendeySettingsRow(
                title = LabelKey.SERVICE_CHARGE.peruAs("Recargo al consumo"),
                subtitle = "Porcentaje que se suma a la cuenta",
                onClick = { viewModel.openServiceChargeDialog(branch.id) },
            )
            BendeySettingsDivider()
            BendeySettingsRow(
                title = "Venta por consumo",
                subtitle = "Mostrar un solo concepto en vez del detalle",
                onClick = { viewModel.openSaleDetailDialog(branch.id) },
            )
            if (!branch.isMain) {
                BendeySettingsDivider()
                BendeySettingsRow(
                    title = "Eliminar sucursal",
                    titleColor = BendeyColors.ErrorText,
                    onClick = { viewModel.requestDeleteBranch(branch.id) },
                )
            }
        }
    }
}

@Composable
private fun SeriesTab(
    state: ConfiguracionUiState,
    viewModel: ConfiguracionViewModel,
    onNavigateToSubscription: () -> Unit,
    modifier: Modifier,
) {
    val canManage = state.canManageRestaurantSettings
    ConfigSettingsList(modifier) {
        if (!state.billingModuleEnabled) {
            item(key = "plan") {
                BendeySettingsGroup(title = null) {
                    BendeySettingsRow(
                        title = "Tu plan no incluye facturación electrónica",
                        subtitle = "Solo puedes usar series de ${LabelKey.DOC_SALES_NOTE.text.lowercase()}. Toca para ver los planes.",
                        onClick = onNavigateToSubscription,
                    )
                }
            }
        }
        if (state.branches.size > 1) {
            item(key = "sucursal") {
                BendeyHorizontalScrollRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s8),
                ) {
                    state.branches.forEach { branch ->
                        BendeyFilterChip(
                            selected = state.selectedBranchId == branch.id,
                            onClick = { viewModel.selectBranch(branch.id) },
                            text = branch.name,
                        )
                    }
                }
            }
        }
        if (canManage) {
            item(key = "nueva") {
                BendeySettingsGroup(title = null) {
                    BendeySettingsRow(
                        title = "Agregar serie",
                        icon = Icons.Default.Add,
                        onClick = viewModel::openCreateSeries,
                        enabled = state.selectedBranchId != null,
                    )
                }
            }
        }
        // Primero las que se usan; las apagadas aparte para que no estorben.
        val (active, inactive) = state.series.partition { it.active }
        seriesGroup("Activas", active, viewModel, canManage)
        seriesGroup("Inactivas", inactive, viewModel, canManage)
        if (state.series.isEmpty()) item(key = "vacio") { ConfigNote("Esta sucursal todavía no tiene series.") }
    }
}

private fun LazyListScope.seriesGroup(
    title: String,
    series: List<DocumentSeries>,
    viewModel: ConfiguracionViewModel,
    canManage: Boolean,
) {
    if (series.isEmpty()) return
    item(key = title) {
        BendeySettingsGroup(title = title) {
            series.forEachIndexed { index, item ->
                if (index > 0) BendeySettingsDivider()
                BendeySettingsRow(
                    title = "${item.docType} · ${item.series}",
                    subtitle = listOfNotNull(
                        "Correlativo ${item.currentNumber}",
                        "${LabelKey.TAX_AUTHORITY.text} ${item.sunatCode ?: "—"}",
                        "En uso".takeIf { item.locked },
                        // Sin esto, la serie no aparece al cobrar y no hay donde enterarse de por que.
                        "No aplica a tu régimen".takeIf { item.regimeBlocked },
                    ).joinToString(" · "),
                    onClick = if (canManage) ({ viewModel.openEditSeries(item) }) else null,
                    trailing = if (canManage && item.canDelete) {
                        {
                            BendeyIconButton(
                                onClick = { viewModel.requestDeleteSeries(item.id) },
                                icon = Icons.Default.Delete,
                                contentDescription = "Eliminar serie ${item.series}",
                                tint = BendeyColors.Error,
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable private fun ConfigFormDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissEditConfig,
        title = "Datos de contacto",
        confirmText = if (state.actionLoading) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveConfig,
        onDismiss = viewModel::dismissEditConfig,
        confirmEnabled = !state.actionLoading,
        loading = state.actionLoading,
        validationError = state.error,
    ) {
        BendeyTextField(state.configForm.tradeName, { v -> viewModel.updateConfigForm { it.copy(tradeName = v) } }, "Nombre comercial")
        BendeyTextField(state.configForm.address, { v -> viewModel.updateConfigForm { it.copy(address = v) } }, "Dirección", singleLine = false)
        // Ubigeo en cascada: Departamento → Provincia → Distrito
        BendeySimpleSelect(
            options = state.ubigeoRegiones.map { BendeyOption(it.id, it.nombre) },
            selectedValue = state.ubigeoRegionId,
            onSelect = { v -> viewModel.onUbigeoRegion(v) },
            label = LabelKey.GEO_REGION.text,
        )
        BendeySimpleSelect(
            options = state.ubigeoProvincias.map { BendeyOption(it.id, it.nombre) },
            selectedValue = state.ubigeoProvinciaId,
            onSelect = { v -> viewModel.onUbigeoProvincia(v) },
            label = LabelKey.GEO_PROVINCE.text,
        )
        BendeySimpleSelect(
            options = state.ubigeoDistritos.map { BendeyOption(it.id, it.nombre) },
            selectedValue = state.configForm.ubigeo,
            onSelect = { v -> viewModel.onUbigeoDistrito(v) },
            label = LabelKey.GEO_DISTRICT.text,
        )
        BendeyTextField(state.configForm.phone, { v -> viewModel.updateConfigForm { it.copy(phone = v) } }, "Teléfono")
        BendeyTextField(state.configForm.email, { v -> viewModel.updateConfigForm { it.copy(email = v) } }, "Correo")
    }
}

@Composable private fun SunatFormDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    val igvOptions = igvRateOptions(state.sunat?.taxRate).map { BendeyOption(it, "${LabelKey.TAX_NAME.text} $it%") }
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissEditSunat,
        title = "Configuración ${LabelKey.TAX_NAME.text}",
        confirmText = if (state.actionLoading) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveSunat,
        onDismiss = viewModel::dismissEditSunat,
        confirmEnabled = !state.actionLoading,
        loading = state.actionLoading,
        validationError = state.error,
    ) {
        BendeySimpleSelect(
            options = igvOptions,
            selectedValue = state.sunatForm.taxRate,
            onSelect = { value -> viewModel.updateSunatForm { it.copy(taxRate = value) } },
            label = "Tasa ${LabelKey.TAX_NAME.text}",
        )
        // El «Regimen IGV» que habia aca no existe en SUNAT: mezclaba el regimen tributario del
        // contribuyente, la afectacion del IGV (que es por linea, catalogo 07) y un beneficio
        // territorial. Son dos condiciones independientes.
        BendeySwitchRow(
            label = "Contribuyente del Nuevo RUS (NRUS)",
            checked = state.sunatForm.isNRUS,
            onCheckedChange = { checked -> viewModel.updateSunatForm { it.copy(isNRUS = checked) } },
        )
        BendeySwitchRow(
            label = "Beneficio tributario de la Amazonia (Ley 27037)",
            checked = state.sunatForm.hasAmazonBenefit,
            onCheckedChange = { checked -> viewModel.updateSunatForm { it.copy(hasAmazonBenefit = checked) } },
        )
    }
}

@Composable private fun PinDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissPinDialog,
        title = "PIN de anulación",
        confirmText = if (state.actionLoading) "Guardando…" else "Guardar",
        onConfirm = viewModel::savePin,
        onDismiss = viewModel::dismissPinDialog,
        confirmEnabled = !state.actionLoading,
        loading = state.actionLoading,
        validationError = state.error,
    ) {
        BendeyTextField(state.pinValue, { v -> viewModel.setPinValue(v.filter { it.isDigit() }.take(6)) }, "Nuevo PIN (4-6 dígitos)")
    }
}

@Composable private fun EarningDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissEarningDialog,
        title = "Ganancia por entrega",
        confirmText = if (state.actionLoading) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveEarning,
        onDismiss = viewModel::dismissEarningDialog,
        confirmEnabled = !state.actionLoading,
        loading = state.actionLoading,
        validationError = state.error,
    ) {
        BendeyTextField(
            state.earningValue,
            { v -> viewModel.setEarningValue(v.filter { it.isDigit() || it == '.' || it == ',' }) },
            "Monto en ${Money.symbol} (ej. 5.00)",
        )
    }
}

@Composable private fun BranchFormFields(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    BendeyTextField(state.branchForm.name, { v -> viewModel.updateBranchForm { it.copy(name = v) } }, "Nombre *")
    BendeyTextField(state.branchForm.address, { v -> viewModel.updateBranchForm { it.copy(address = v) } }, "Dirección")
    BendeyTextField(state.branchForm.phone, { v -> viewModel.updateBranchForm { it.copy(phone = v) } }, "Teléfono")
    BendeyTextField(state.branchForm.fiscalDomicileCode, { v -> viewModel.updateBranchForm { it.copy(fiscalDomicileCode = v) } }, "Código domicilio fiscal")
    BendeySwitchRow(
        label = "Sucursal principal",
        checked = state.branchForm.isMain,
        onCheckedChange = { checked -> viewModel.updateBranchForm { it.copy(isMain = checked) } },
    )
    if (state.branchForm.id != null) {
        BendeySwitchRow(
            label = "Activa",
            checked = state.branchForm.active,
            onCheckedChange = { checked -> viewModel.updateBranchForm { it.copy(active = checked) } },
        )
    }
}

@Composable private fun BranchFormDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissBranchForm,
        title = if (state.branchForm.id == null) "Nueva sucursal" else "Editar sucursal",
        confirmText = if (state.actionLoading) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveBranch,
        onDismiss = viewModel::dismissBranchForm,
        confirmEnabled = !state.actionLoading,
        loading = state.actionLoading,
        enableContentScroll = true,
        validationError = state.error,
    ) {
        BranchFormFields(state, viewModel)
    }
}

/**
 * Recargo al Consumo (RC) de una sucursal, desde Bendey Resto Android.
 *
 * No todos los restaurantes usan el ERP — esta pantalla existe para que un tenant que solo
 * trabaja con Bendey Resto también pueda activarlo/configurarlo. Mismo endpoint que el ERP; el
 * backend es quien valida el rango (0-13% en Perú, 0-10% en Ecuador) y quien realmente aplica el RC al facturar.
 */
@Composable private fun ServiceChargeFormDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissServiceChargeDialog,
        title = LabelKey.SERVICE_CHARGE.peruAs("Recargo al Consumo"),
        confirmText = if (state.serviceChargeDialogSaving) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveServiceChargeDialog,
        onDismiss = viewModel::dismissServiceChargeDialog,
        confirmEnabled = !state.serviceChargeDialogSaving && !state.serviceChargeDialogLoading,
        loading = state.serviceChargeDialogSaving,
        enableContentScroll = true,
    ) {
        if (state.serviceChargeDialogLoading) {
            Text("Cargando…", style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
        } else {
            BendeySwitchRow(
                label = "Activar ${LabelKey.SERVICE_CHARGE.peruAs("Recargo al Consumo")}",
                checked = state.serviceChargeDialogEnabled,
                onCheckedChange = viewModel::setServiceChargeDialogEnabled,
            )
            BendeyTextField(
                state.serviceChargeDialogRate,
                viewModel::setServiceChargeDialogRate,
                "Porcentaje",
                enabled = state.serviceChargeDialogEnabled,
            )
            Text("Máximo permitido: ${TenantLocaleHolder.current.serviceChargeMaxRate.toInt()}%", style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
            state.serviceChargeDialogError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.Error)
            }
        }
    }
}

/**
 * "Venta por consumo" de una sucursal, desde Bendey Resto Android.
 *
 * Mismo criterio que RC arriba: administrable desde cualquier frontend. Habilitarla acá NO obliga
 * a que las ventas salgan agrupadas — solo permite elegirlo al vender; el backend revalida todo al
 * crear cada venta.
 */
@Composable private fun SaleDetailFormDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissSaleDetailDialog,
        title = "Venta por consumo",
        confirmText = if (state.saleDetailDialogSaving) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveSaleDetailDialog,
        onDismiss = viewModel::dismissSaleDetailDialog,
        confirmEnabled = !state.saleDetailDialogSaving && !state.saleDetailDialogLoading,
        loading = state.saleDetailDialogSaving,
        enableContentScroll = true,
    ) {
        if (state.saleDetailDialogLoading) {
            Text("Cargando…", style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
        } else {
            BendeySwitchRow(
                label = "Permitir venta por consumo",
                checked = state.saleDetailDialogEnabled,
                onCheckedChange = viewModel::setSaleDetailDialogEnabled,
            )
            Text(
                "Al vender, se podrá elegir mostrar el detalle normal o un solo concepto agrupado " +
                    "(ej. \"Consumo restaurante — S/85.00\") en la ${LabelKey.DOC_SALES_NOTE.peruAs("Nota de Venta")}, ${LabelKey.DOC_RECEIPT.text} o ${LabelKey.DOC_INVOICE.text}. " +
                    "Detallado sigue siendo lo predeterminado.",
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
            )
            BendeyTextField(
                state.saleDetailDialogText,
                viewModel::setSaleDetailDialogText,
                "Texto del concepto agrupado",
                enabled = state.saleDetailDialogEnabled,
            )
            Text(
                "Se congela en cada venta al crearla: cambiarlo aquí no altera las ventas ya emitidas.",
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
            )
            state.saleDetailDialogError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = BendeyColors.Error)
            }
        }
    }
}

@Composable private fun SeriesFormFields(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    val form = state.seriesForm
    val billingModuleEnabled = state.billingModuleEnabled
    val fieldsLocked = form.locked && form.id != null
    if (!billingModuleEnabled) {
        Text(
            "Tu plan no incluye facturación electrónica: solo series de ${LabelKey.DOC_SALES_NOTE.peruAs("nota de venta")} (código ${LabelKey.TAX_AUTHORITY.text} 00)",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
    // Ecuador: se elige el comprobante y con él van el código, el tipo y la categoría (04 es nota de crédito, no 07).
    val countryDocs = TenantLocaleHolder.current.seriesDocs.filter { billingModuleEnabled || it.code == "00" }
    if (countryDocs.isNotEmpty()) {
        BendeySimpleSelect(
            options = countryDocs.map { BendeyOption(it.code, "${it.code} - ${it.label}") },
            selectedValue = form.sunatCode,
            onSelect = { code ->
                countryDocs.firstOrNull { it.code == code }?.let { doc ->
                    viewModel.updateSeriesForm { it.copy(sunatCode = doc.code, docType = doc.docType, category = doc.category) }
                }
            },
            label = "Comprobante",
            enabled = !fieldsLocked,
        )
    } else {
        BendeyTextField(form.docType, { v -> viewModel.updateSeriesForm { it.copy(docType = v) } }, "Tipo documento", enabled = !fieldsLocked)
    }
    BendeyTextField(form.series, { v -> viewModel.updateSeriesForm { it.copy(series = v) } }, "Serie *", enabled = !fieldsLocked)
    if (countryDocs.isEmpty()) {
        BendeyTextField(
            form.sunatCode,
            { v -> viewModel.updateSeriesForm { it.copy(sunatCode = v) } },
            "Código ${LabelKey.TAX_AUTHORITY.text}",
            enabled = !fieldsLocked && billingModuleEnabled,
        )
    }
    if (form.id != null) {
        // EL CORRELATIVO NO LLEVA `enabled = !fieldsLocked`: es lo único editable con la serie en uso.
        // Los campos de arriba definen la identidad del comprobante ante SUNAT y para cambiarlos se crea
        // una serie nueva; la numeración es un contador, y hay que poder corregirla cuando el tenant
        // migra desde otro proveedor o SUNAT rechaza por números ya informados. Bloquearla obligaba a
        // editar la base de datos. Ver docs/BILLING-HALLAZGOS-2026-08-15.md (BUG-05).
        BendeyTextField(
            form.currentNumber.toString(),
            { v -> viewModel.updateSeriesForm { it.copy(currentNumber = v.toIntOrNull() ?: 0) } },
            "Correlativo",
        )
        if (form.documentsCount > 0) {
            Text(
                "Esta serie ya emitió ${form.documentsCount} comprobante(s); el último fue el " +
                    CountryText.localize("${form.lastCorrelativeUsed}. Cambiar la numeración afecta lo que se declara a SUNAT."),
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
            )
        }
        BendeySwitchRow(
            label = "Activa",
            checked = form.active,
            onCheckedChange = { checked -> viewModel.updateSeriesForm { it.copy(active = checked) } },
        )
    }
}

@Composable private fun SeriesFormDialog(state: ConfiguracionUiState, viewModel: ConfiguracionViewModel) {
    BendeyFormDialog(
        onDismissRequest = viewModel::dismissSeriesForm,
        title = if (state.seriesForm.id == null) "Nueva serie" else "Editar serie",
        confirmText = if (state.actionLoading) "Guardando…" else "Guardar",
        onConfirm = viewModel::saveSeries,
        onDismiss = viewModel::dismissSeriesForm,
        confirmEnabled = !state.actionLoading,
        loading = state.actionLoading,
        enableContentScroll = true,
        validationError = state.error,
    ) {
        SeriesFormFields(state, viewModel)
    }
}
