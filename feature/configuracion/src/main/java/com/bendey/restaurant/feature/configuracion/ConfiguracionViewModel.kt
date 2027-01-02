package com.bendey.restaurant.feature.configuracion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.domain.billing.DocumentSeries
import com.bendey.restaurant.core.domain.catalog.BranchFormInput
import com.bendey.restaurant.core.domain.catalog.BranchItem
import com.bendey.restaurant.core.domain.catalog.CompanyConfig
import com.bendey.restaurant.core.domain.catalog.CompanyConfigFormInput
import com.bendey.restaurant.core.domain.catalog.DeliveryRepository
import com.bendey.restaurant.core.domain.catalog.UbiItem
import com.bendey.restaurant.core.domain.catalog.RestaurantEmployeeType
import com.bendey.restaurant.core.domain.catalog.RestaurantSettings
import com.bendey.restaurant.core.domain.catalog.RestaurantStaffManagementRow
import com.bendey.restaurant.core.domain.catalog.StaffCreateFormInput
import com.bendey.restaurant.core.domain.catalog.StaffEditFormInput
import com.bendey.restaurant.core.domain.catalog.SeriesFormInput
import com.bendey.restaurant.core.domain.catalog.SettingsRepository
import com.bendey.restaurant.core.domain.catalog.SunatConfig
import com.bendey.restaurant.core.domain.catalog.SunatConfigFormInput
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.onboarding.ConfigTabHint
import com.bendey.restaurant.core.domain.onboarding.OnboardingPreferencesUpdate
import com.bendey.restaurant.core.domain.onboarding.OnboardingRepository
import com.bendey.restaurant.core.domain.onboarding.canSeeOnboarding
import com.bendey.restaurant.core.domain.permission.RestaurantPermissions
import com.bendey.restaurant.core.domain.session.UserSessionStore
import com.bendey.restaurant.core.domain.subscription.BILLING_MODULE_KEY
import com.bendey.restaurant.core.domain.subscription.hasModule
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Secciones de Configuración. Los nombres los usa el checklist de Inicio ([ConfigTabHint]). */
enum class ConfigTab(val label: String) {
    GENERAL("Empresa"),
    BRANCHES("Sucursales"),
    SERIES("Series de comprobantes"),
    PERSONAL("Personal y PIN"),
    OPERACION("Ventas y permisos"),
    DELIVERY("Delivery"),
    MENU_DIGITAL("Menú digital"),
    MARKETPLACE("Marketplace"),
}

data class ConfiguracionUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val actionLoading: Boolean = false,
    /** Sección abierta; null = la lista de secciones. */
    val tab: ConfigTab? = null,
    /** Se entró directo a la sección desde Inicio: «Atrás» vuelve a Inicio, no a la lista. */
    val openedFromHint: Boolean = false,
    val config: CompanyConfig? = null,
    val sunat: SunatConfig? = null,
    val settings: RestaurantSettings? = null,
    val branches: List<BranchItem> = emptyList(),
    val series: List<DocumentSeries> = emptyList(),
    val selectedBranchId: Int? = null,
    val configFormOpen: Boolean = false,
    val configForm: CompanyConfigFormInput = CompanyConfigFormInput(),
    // Ubigeo en cascada (Departamento → Provincia → Distrito). El distrito seleccionado
    // es configForm.ubigeo; region/provincia se guardan aparte para la carga en cascada.
    val ubigeoRegiones: List<UbiItem> = emptyList(),
    val ubigeoProvincias: List<UbiItem> = emptyList(),
    val ubigeoDistritos: List<UbiItem> = emptyList(),
    val ubigeoRegionId: String = "",
    val ubigeoProvinciaId: String = "",
    val sunatFormOpen: Boolean = false,
    val sunatForm: SunatConfigFormInput = SunatConfigFormInput(),
    val pinDialogOpen: Boolean = false,
    val pinValue: String = "",
    val earningDialogOpen: Boolean = false,
    val earningValue: String = "",
    val branchFormOpen: Boolean = false,
    val branchForm: BranchFormInput = BranchFormInput(),
    val deleteBranchId: Int? = null,
    // Recargo al Consumo (RC) — no todos los restaurantes usan el ERP, así que esto también se
    // configura desde acá. serviceChargeDialogBranchId != null abre el diálogo para esa sucursal.
    val serviceChargeDialogBranchId: Int? = null,
    val serviceChargeDialogLoading: Boolean = false,
    val serviceChargeDialogSaving: Boolean = false,
    val serviceChargeDialogEnabled: Boolean = false,
    val serviceChargeDialogRate: String = "0.00",
    val serviceChargeDialogError: String? = null,
    // "Venta por consumo" — mismo criterio que RC arriba.
    val saleDetailDialogBranchId: Int? = null,
    val saleDetailDialogLoading: Boolean = false,
    val saleDetailDialogSaving: Boolean = false,
    val saleDetailDialogEnabled: Boolean = false,
    val saleDetailDialogText: String = "Por consumo",
    val saleDetailDialogError: String? = null,
    val seriesFormOpen: Boolean = false,
    val seriesForm: SeriesFormInput = SeriesFormInput(),
    val deleteSeriesId: Int? = null,
    val staffRows: List<RestaurantStaffManagementRow> = emptyList(),
    val staffLoading: Boolean = false,
    /** Fallo al CARGAR la lista de personal (distinto de un error de guardado): muestra Reintentar, no «Sin personal». */
    val staffLoadError: String? = null,
    val staffCreateOpen: Boolean = false,
    val staffEditOpen: Boolean = false,
    val staffCreateForm: StaffCreateFormInput = StaffCreateFormInput(),
    val staffEditForm: StaffEditFormInput = StaffEditFormInput(),
    val canManageRestaurantSettings: Boolean = false,
    val billingModuleEnabled: Boolean = false,
    /** El administrador ocultó el checklist de primeros pasos: se le ofrece volver a mostrarlo. */
    val firstStepsHidden: Boolean = false,
    val firstStepsBusy: Boolean = false,
    val firstStepsMessage: String? = null,
    val firstStepsMessageIsError: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ConfiguracionViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val sessionStore: UserSessionStore,
    private val onboardingRepository: OnboardingRepository,
    deliveryRepository: DeliveryRepository,
    manualPaymentRepository: com.bendey.restaurant.core.domain.delivery.ManualPaymentRepository,
    opsRepository: com.bendey.restaurant.core.domain.ops.OpsRepository,
    cashRepository: com.bendey.restaurant.core.domain.cash.CashRepository,
    productImageRepository: com.bendey.restaurant.core.domain.catalog.ProductImageRepository,
    zonesRepository: com.bendey.restaurant.core.domain.delivery.DeliveryZonesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConfiguracionUiState())
    val uiState: StateFlow<ConfiguracionUiState> = _uiState.asStateFlow()

    /** "Tarifa de delivery" (D2.0): su lógica vive en [DeliveryFeeSettingsPresenter] (testeable sin Android). */
    private val deliveryFeePresenter = DeliveryFeeSettingsPresenter(viewModelScope, deliveryRepository)
    val deliveryFee: StateFlow<DeliveryFeeSettingsState> = deliveryFeePresenter.state
    fun openDeliveryFeeDialog() = deliveryFeePresenter.openDialog()
    fun dismissDeliveryFeeDialog() = deliveryFeePresenter.dismissDialog()
    fun setDeliveryFeeEnabled(value: Boolean) = deliveryFeePresenter.setEnabled(value)
    fun setDeliveryFeeAmount(text: String) = deliveryFeePresenter.setAmountText(text)
    fun setDeliveryFeeAffectation(code: String) = deliveryFeePresenter.setAffectation(code)
    fun saveDeliveryFee() = deliveryFeePresenter.save()

    /** "Pago contra entrega" (D2b): su lógica vive en [CodSettingsPresenter] (testeable sin Android). */
    private val codPresenter = CodSettingsPresenter(viewModelScope, deliveryRepository)
    val cod: StateFlow<CodSettingsState> = codPresenter.state
    fun toggleCod(value: Boolean) = codPresenter.toggle(value)
    fun dismissCodConfirm() = codPresenter.dismissConfirm()
    fun confirmCodEnable() = codPresenter.confirmEnable()

    /** «Pedido mínimo y tiempo de entrega» (D3): lógica en [DeliveryRulesPresenter]. */
    private val rulesPresenter = DeliveryRulesPresenter(viewModelScope, deliveryRepository)
    val rules: StateFlow<DeliveryRulesState> = rulesPresenter.state
    fun setRulesMinOrder(text: String) = rulesPresenter.setMinOrderText(text)
    fun setRulesEta(text: String) = rulesPresenter.setEtaText(text)
    fun saveRules() = rulesPresenter.save()

    /** «Zonas de reparto» (§26): lógica en [DeliveryZonesPresenter]. Región/provincia/distrito salen del ubigeo central. */
    private val zonesPresenter = DeliveryZonesPresenter(
        viewModelScope, zonesRepository, deliveryRepository,
        repository::getUbigeoRegiones, repository::getUbigeoProvincias, repository::getUbigeoDistritos,
    )
    val zones: StateFlow<DeliveryZonesState> = zonesPresenter.state
    fun toggleZonesRestrict(value: Boolean) = zonesPresenter.toggleRestrict(value)
    fun openZoneCreate() = zonesPresenter.openCreate()
    fun openZoneEdit(z: com.bendey.restaurant.core.domain.delivery.DeliveryZone) = zonesPresenter.openEdit(z)
    fun dismissZoneForm() = zonesPresenter.dismissForm()
    fun selectZoneRegion(id: String) = zonesPresenter.selectRegion(id)
    fun selectZoneProvincia(id: String) = zonesPresenter.selectProvincia(id)
    fun selectZoneDistrito(code: String) = zonesPresenter.selectDistrito(code)
    fun setZoneName(text: String) = zonesPresenter.setName(text)
    fun setZoneFee(text: String) = zonesPresenter.setFee(text)
    fun setZoneMinOrder(text: String) = zonesPresenter.setMinOrder(text)
    fun setZoneEta(text: String) = zonesPresenter.setEta(text)
    fun setZoneActive(value: Boolean) = zonesPresenter.setActive(value)
    fun saveZoneForm() = zonesPresenter.saveForm()
    fun toggleZoneActive(z: com.bendey.restaurant.core.domain.delivery.DeliveryZone, active: Boolean) = zonesPresenter.toggleActive(z, active)
    fun askZoneDelete(z: com.bendey.restaurant.core.domain.delivery.DeliveryZone) = zonesPresenter.askDelete(z)
    fun dismissZoneDelete() = zonesPresenter.dismissDelete()
    fun confirmZoneDelete() = zonesPresenter.confirmDelete()

    /** «Control de descuentos»: lógica en [DiscountControlPresenter]. */
    private val discountControlPresenter = DiscountControlPresenter(viewModelScope, opsRepository)
    val discountControl: StateFlow<DiscountControlState> = discountControlPresenter.state
    fun setDiscountControl(value: Boolean) = discountControlPresenter.toggle(value)

    /** «Stock en el POS»: lógica en [PosStockControlPresenter]. */
    private val posStockPresenter = PosStockControlPresenter(viewModelScope, opsRepository)
    val posStockControl: StateFlow<PosStockControlState> = posStockPresenter.state
    fun setShowPosStock(value: Boolean) = posStockPresenter.toggle(value)

    /** «Detalle de productos en comprobantes»: lógica en [ReceiptDetailPresenter]. */
    private val receiptDetailPresenter = ReceiptDetailPresenter(viewModelScope, opsRepository)
    val receiptDetail: StateFlow<ReceiptDetailState> = receiptDetailPresenter.state
    fun setDetailComboItems(value: Boolean) = receiptDetailPresenter.toggle(value)

    /** «Pago con captura» (D2a): su lógica vive en [ManualPaymentSettingsPresenter] (testeable sin Android). */
    private val manualPayPresenter = ManualPaymentSettingsPresenter(viewModelScope, deliveryRepository, manualPaymentRepository, cashRepository::listPaymentMethods)
    val manualPay: StateFlow<ManualPaymentSettingsState> = manualPayPresenter.state
    val assetsBaseUrl: String? = productImageRepository.tenantAssetsBaseUrl()
    fun toggleManualPay(value: Boolean) = manualPayPresenter.toggle(value)
    fun setManualPayMinutes(text: String) = manualPayPresenter.setMinutesText(text)
    fun saveManualPayMinutes() = manualPayPresenter.saveMinutes()
    fun openPayMethodCreate() = manualPayPresenter.openCreate()
    fun openPayMethodEdit(m: com.bendey.restaurant.core.domain.delivery.PayMethod) = manualPayPresenter.openEdit(m)
    fun dismissPayMethodForm() = manualPayPresenter.dismissForm()
    fun updatePayMethodForm(change: (PayMethodFormState) -> PayMethodFormState) = manualPayPresenter.updateForm(change)
    fun pickPayMethodQr(bytes: ByteArray, mime: String) = manualPayPresenter.pickQr(bytes, mime)
    fun clearPayMethodQr() = manualPayPresenter.clearPendingQr()
    fun savePayMethodForm() = manualPayPresenter.saveForm()
    fun askPayMethodDelete(m: com.bendey.restaurant.core.domain.delivery.PayMethod) = manualPayPresenter.askDelete(m)
    fun dismissPayMethodDelete() = manualPayPresenter.dismissDelete()
    fun confirmPayMethodDelete() = manualPayPresenter.confirmDelete()
    fun togglePayMethodActive(m: com.bendey.restaurant.core.domain.delivery.PayMethod, active: Boolean) = manualPayPresenter.toggleActive(m, active)

    init {
        applyCachedSettings()
        // El checklist de Inicio puede pedir una pestaña concreta (no hay deep-link a pestañas).
        viewModelScope.launch {
            ConfigTabHint.pending.collect { request ->
                if (request == null) return@collect
                ConfigTabHint.freshTab(request)
                    ?.let { name -> ConfigTab.entries.firstOrNull { it.name == name } }
                    ?.let { setTab(it, fromHint = true) }
                ConfigTabHint.consume()
            }
        }
        viewModelScope.launch {
            sessionStore.userSessionFlow
                .map { it.canSeeOnboarding() }
                .distinctUntilChanged()
                .collect { canSee -> if (canSee) loadFirstStepsHidden() else _uiState.update { it.copy(firstStepsHidden = false) } }
        }
        viewModelScope.launch {
            sessionStore.userSessionFlow.collect { user ->
                val perms = user?.restaurantPermissions.orEmpty()
                deliveryFeePresenter.setPermissions(perms)
                codPresenter.setPermissions(perms)
                manualPayPresenter.setPermissions(perms)
                rulesPresenter.setPermissions(perms)
                zonesPresenter.setPermissions(perms)
                discountControlPresenter.setPermissions(perms)
                posStockPresenter.setPermissions(perms)
                receiptDetailPresenter.setPermissions(perms)
                _uiState.update {
                    it.copy(
                        canManageRestaurantSettings = RestaurantPermissions.canManageRestaurantSettings(perms),
                        billingModuleEnabled = hasModule(user?.modules.orEmpty(), BILLING_MODULE_KEY),
                    )
                }
            }
        }
        loadPresenters(forceDelivery = false)
        refresh(forceNetwork = false)
    }

    /** Lo que no viaja con los datos de la empresa: delivery, descuentos, stock y detalle de productos. */
    private fun loadPresenters(forceDelivery: Boolean) {
        deliveryFeePresenter.load(forceRefresh = forceDelivery)
        codPresenter.load(forceRefresh = forceDelivery)
        manualPayPresenter.load(forceRefresh = forceDelivery)
        rulesPresenter.load(forceRefresh = forceDelivery)
        zonesPresenter.load()
        discountControlPresenter.load(forceRefresh = true)
        posStockPresenter.load(forceRefresh = true)
        receiptDetailPresenter.load(forceRefresh = true)
    }

    /** «Actualizar» y deslizar hacia abajo: vuelve a traer TODO lo que se ve en Configuración. */
    fun reloadAll() {
        loadPresenters(forceDelivery = true)
        if (_uiState.value.tab == ConfigTab.PERSONAL) loadStaffManagement()
        refresh(forceNetwork = true)
    }

    /** Solo se ofrece "Mostrar primeros pasos" si de verdad están ocultos; un fallo aquí no molesta. */
    private suspend fun loadFirstStepsHidden() {
        val result = onboardingRepository.getState()
        if (result is AppResult.Success) {
            _uiState.update { it.copy(firstStepsHidden = result.data.dismissed) }
        }
    }

    fun showFirstSteps() {
        if (_uiState.value.firstStepsBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(firstStepsBusy = true, firstStepsMessage = null) }
            when (val result = onboardingRepository.updatePreferences(OnboardingPreferencesUpdate(dismissed = false))) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        firstStepsBusy = false,
                        firstStepsHidden = result.data.dismissed,
                        firstStepsMessage = "Listo. Verás tus primeros pasos en Inicio.",
                        firstStepsMessageIsError = false,
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(firstStepsBusy = false, firstStepsMessage = result.message, firstStepsMessageIsError = true)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun applyCachedSettings() {
        repository.peekTenantSettings()?.let { cached ->
            _uiState.update {
                it.copy(
                    loading = false,
                    config = cached.config,
                    sunat = cached.sunat,
                    settings = cached.settings,
                    branches = cached.branches,
                    selectedBranchId = it.selectedBranchId ?: cached.branches.firstOrNull()?.id,
                )
            }
        }
    }

    private fun requireManageSettings(): Boolean {
        if (_uiState.value.canManageRestaurantSettings) return true
        _uiState.update { it.copy(error = "No tiene permiso para modificar la configuración del restaurante") }
        return false
    }

    /** Vuelve a la lista. Devuelve false si ya no hay a dónde volver dentro de Configuración. */
    fun closeSection(): Boolean {
        val state = _uiState.value
        if (state.tab == null || state.openedFromHint) return false
        _uiState.update { it.copy(tab = null, error = null) }
        return true
    }

    fun setTab(tab: ConfigTab, fromHint: Boolean = false) {
        _uiState.update { it.copy(tab = tab, openedFromHint = fromHint, error = null) }
        when (tab) {
            ConfigTab.SERIES -> loadSeries()
            ConfigTab.PERSONAL -> loadStaffManagement()
            else -> Unit
        }
    }

    fun refresh(forceNetwork: Boolean = true) {
        viewModelScope.launch {
            if (!forceNetwork) {
                repository.peekTenantSettings()?.let { cached ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            config = cached.config,
                            sunat = cached.sunat,
                            settings = cached.settings,
                            branches = cached.branches,
                            selectedBranchId = it.selectedBranchId ?: cached.branches.firstOrNull()?.id,
                            error = null,
                        )
                    }
                    return@launch
                }
            }
            val hasData = _uiState.value.config != null
            if (forceNetwork) repository.invalidateTenantSettingsCache()
            _uiState.update {
                it.copy(
                    loading = !hasData,
                    refreshing = hasData && forceNetwork,
                    error = null,
                )
            }
            coroutineScope {
                val config = async { repository.getCompanyConfig() }
                val sunat = async { repository.getSunatConfig() }
                val settings = async { repository.getRestaurantSettings() }
                val branches = async { repository.listBranches() }
                val configResult = config.await()
                val sunatResult = sunat.await()
                val settingsResult = settings.await()
                val branchesResult = branches.await()
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        config = (configResult as? AppResult.Success)?.data ?: it.config,
                        sunat = (sunatResult as? AppResult.Success)?.data ?: it.sunat,
                        settings = (settingsResult as? AppResult.Success)?.data ?: it.settings,
                        branches = (branchesResult as? AppResult.Success)?.data ?: it.branches,
                        selectedBranchId = it.selectedBranchId
                            ?: (branchesResult as? AppResult.Success)?.data?.firstOrNull()?.id,
                        error = listOfNotNull(
                            (configResult as? AppResult.Error)?.message,
                            (sunatResult as? AppResult.Error)?.message,
                            (settingsResult as? AppResult.Error)?.message,
                            (branchesResult as? AppResult.Error)?.message,
                        ).firstOrNull(),
                    )
                }
            }
            if (_uiState.value.tab == ConfigTab.SERIES) loadSeries()
        }
    }

    fun selectBranch(branchId: Int) {
        _uiState.update { it.copy(selectedBranchId = branchId) }
        loadSeries()
    }

    private fun loadSeries() {
        viewModelScope.launch {
            val branchId = _uiState.value.selectedBranchId
            when (val result = repository.listSeries(branchId)) {
                is AppResult.Success -> _uiState.update { it.copy(series = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openEditConfig() {
        if (!requireManageSettings()) return
        val config = _uiState.value.config ?: return
        val code = config.ubigeo.filter { it.isDigit() }
        val regionId = if (code.length >= 2) code.take(2) + "0000" else ""
        val provinciaId = if (code.length >= 4) code.take(4) + "00" else ""
        _uiState.update {
            it.copy(
                configFormOpen = true,
                configForm = CompanyConfigFormInput(
                    tradeName = config.tradeName,
                    address = config.address,
                    ubigeo = if (code.length == 6) code else "",
                    phone = config.phone,
                    email = config.email,
                ),
                ubigeoRegionId = regionId,
                ubigeoProvinciaId = provinciaId,
                ubigeoRegiones = emptyList(),
                ubigeoProvincias = emptyList(),
                ubigeoDistritos = emptyList(),
                error = null,
            )
        }
        loadUbigeoForEdit(regionId, provinciaId)
    }

    private fun loadUbigeoForEdit(regionId: String, provinciaId: String) {
        viewModelScope.launch {
            val reg = repository.getUbigeoRegiones()
            if (reg is AppResult.Success) _uiState.update { it.copy(ubigeoRegiones = reg.data) }
            if (regionId.isNotBlank()) {
                val prov = repository.getUbigeoProvincias(regionId)
                if (prov is AppResult.Success) _uiState.update { it.copy(ubigeoProvincias = prov.data) }
            }
            if (provinciaId.isNotBlank()) {
                val dist = repository.getUbigeoDistritos(provinciaId)
                if (dist is AppResult.Success) _uiState.update { it.copy(ubigeoDistritos = dist.data) }
            }
        }
    }

    fun onUbigeoRegion(regionId: String) {
        _uiState.update {
            it.copy(
                ubigeoRegionId = regionId,
                ubigeoProvinciaId = "",
                ubigeoProvincias = emptyList(),
                ubigeoDistritos = emptyList(),
                configForm = it.configForm.copy(ubigeo = ""),
            )
        }
        if (regionId.isNotBlank()) viewModelScope.launch {
            val prov = repository.getUbigeoProvincias(regionId)
            if (prov is AppResult.Success) _uiState.update { it.copy(ubigeoProvincias = prov.data) }
        }
    }

    fun onUbigeoProvincia(provinciaId: String) {
        _uiState.update {
            it.copy(
                ubigeoProvinciaId = provinciaId,
                ubigeoDistritos = emptyList(),
                configForm = it.configForm.copy(ubigeo = ""),
            )
        }
        if (provinciaId.isNotBlank()) viewModelScope.launch {
            val dist = repository.getUbigeoDistritos(provinciaId)
            if (dist is AppResult.Success) _uiState.update { it.copy(ubigeoDistritos = dist.data) }
        }
    }

    fun onUbigeoDistrito(distritoId: String) {
        _uiState.update { it.copy(configForm = it.configForm.copy(ubigeo = distritoId)) }
    }

    fun dismissEditConfig() { _uiState.update { it.copy(configFormOpen = false, error = null) } }
    fun updateConfigForm(transform: (CompanyConfigFormInput) -> CompanyConfigFormInput) {
        _uiState.update { it.copy(configForm = transform(it.configForm)) }
    }

    fun saveConfig() {
        if (!requireManageSettings()) return
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = repository.updateCompanyConfig(_uiState.value.configForm)) {
                is AppResult.Success -> _uiState.update { it.copy(actionLoading = false, configFormOpen = false, config = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openEditSunat() {
        if (!requireManageSettings()) return
        val sunat = _uiState.value.sunat ?: return
        _uiState.update {
            it.copy(
                sunatFormOpen = true,
                sunatForm = SunatConfigFormInput(
                    taxRate = normalizeIgvRateOption(sunat.taxRate),
                    isNRUS = sunat.isNRUS,
                    hasAmazonBenefit = sunat.hasAmazonBenefit,
                ),
                error = null,
            )
        }
    }

    fun dismissEditSunat() { _uiState.update { it.copy(sunatFormOpen = false, error = null) } }
    fun updateSunatForm(transform: (SunatConfigFormInput) -> SunatConfigFormInput) {
        _uiState.update { it.copy(sunatForm = transform(it.sunatForm)) }
    }

    fun saveSunat() {
        if (!requireManageSettings()) return
        val rateOption = _uiState.value.sunatForm.taxRate
        if (rateOption !in igvRateOptions(_uiState.value.sunat?.taxRate)) {
            _uiState.update { it.copy(error = "Selecciona una tasa de ${LabelKey.TAX_NAME.text} válida") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = repository.updateSunatConfig(_uiState.value.sunatForm)) {
                is AppResult.Success -> _uiState.update { it.copy(actionLoading = false, sunatFormOpen = false, sunat = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openPinDialog() {
        if (!requireManageSettings()) return
        _uiState.update { it.copy(pinDialogOpen = true, pinValue = "", error = null) }
    }
    fun dismissPinDialog() { _uiState.update { it.copy(pinDialogOpen = false, pinValue = "", error = null) } }
    fun setPinValue(value: String) { _uiState.update { it.copy(pinValue = value) } }

    fun savePin() {
        if (!requireManageSettings()) return
        val pin = _uiState.value.pinValue.filter { it.isDigit() }
        if (pin.length !in 4..6) {
            _uiState.update { it.copy(error = "PIN de autorización: 4 a 6 dígitos") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = repository.updateDeletionPin(pin)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(actionLoading = false, pinDialogOpen = false, pinValue = "") }
                    refresh()
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openEarningDialog() {
        if (!requireManageSettings()) return
        val current = _uiState.value.settings?.deliveryEarningPerOrder ?: 0.0
        _uiState.update { it.copy(earningDialogOpen = true, earningValue = if (current > 0) current.toString() else "", error = null) }
    }
    fun dismissEarningDialog() { _uiState.update { it.copy(earningDialogOpen = false, earningValue = "", error = null) } }
    fun setEarningValue(value: String) { _uiState.update { it.copy(earningValue = value) } }

    fun saveEarning() {
        if (!requireManageSettings()) return
        val amount = _uiState.value.earningValue.replace(',', '.').toDoubleOrNull()
        if (amount == null || amount < 0) {
            _uiState.update { it.copy(error = "Ingresa un monto válido") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = repository.updateDeliveryEarningPerOrder(amount)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(actionLoading = false, earningDialogOpen = false, earningValue = "") }
                    refresh()
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openCreateBranch() {
        if (!requireManageSettings()) return
        _uiState.update { it.copy(branchFormOpen = true, branchForm = BranchFormInput(), error = null) }
    }

    fun openEditBranch(branch: BranchItem) {
        if (!requireManageSettings()) return
        _uiState.update {
            it.copy(
                branchFormOpen = true,
                branchForm = BranchFormInput(
                    id = branch.id,
                    name = branch.name,
                    address = branch.address,
                    phone = branch.phone,
                    fiscalDomicileCode = branch.fiscalDomicileCode,
                    isMain = branch.isMain,
                    active = branch.active,
                ),
                error = null,
            )
        }
    }

    fun dismissBranchForm() { _uiState.update { it.copy(branchFormOpen = false, error = null) } }
    fun updateBranchForm(transform: (BranchFormInput) -> BranchFormInput) {
        _uiState.update { it.copy(branchForm = transform(it.branchForm)) }
    }

    fun saveBranch() {
        if (!requireManageSettings()) return
        val form = _uiState.value.branchForm
        if (form.name.isBlank()) {
            _uiState.update { it.copy(error = "Ingresa el nombre de la sucursal") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            val branchId = form.id
            val result = if (branchId == null) repository.createBranch(form) else repository.updateBranch(branchId, form)
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(actionLoading = false, branchFormOpen = false) }
                    refresh()
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openServiceChargeDialog(branchId: Int) {
        if (!requireManageSettings()) return
        _uiState.update {
            it.copy(serviceChargeDialogBranchId = branchId, serviceChargeDialogLoading = true, serviceChargeDialogError = null)
        }
        viewModelScope.launch {
            when (val result = repository.getServiceChargeConfig(branchId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        serviceChargeDialogLoading = false,
                        serviceChargeDialogEnabled = result.data.enabled,
                        serviceChargeDialogRate = String.format("%.2f", result.data.rate),
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(serviceChargeDialogLoading = false, serviceChargeDialogError = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun dismissServiceChargeDialog() { _uiState.update { it.copy(serviceChargeDialogBranchId = null) } }
    fun setServiceChargeDialogEnabled(enabled: Boolean) { _uiState.update { it.copy(serviceChargeDialogEnabled = enabled) } }
    fun setServiceChargeDialogRate(rate: String) {
        _uiState.update { it.copy(serviceChargeDialogRate = rate, serviceChargeDialogError = null) }
    }

    fun saveServiceChargeDialog() {
        val state = _uiState.value
        val branchId = state.serviceChargeDialogBranchId ?: return
        val rate = state.serviceChargeDialogRate.replace(',', '.').toDoubleOrNull()
        if (state.serviceChargeDialogEnabled && (rate == null || rate < 0.0 || rate > TenantLocaleHolder.current.serviceChargeMaxRate)) {
            _uiState.update { it.copy(serviceChargeDialogError = "El porcentaje debe estar entre 0% y ${TenantLocaleHolder.current.serviceChargeMaxRate.toInt()}%") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(serviceChargeDialogSaving = true, serviceChargeDialogError = null) }
            when (val result = repository.updateServiceChargeConfig(branchId, state.serviceChargeDialogEnabled, rate ?: 0.0)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(serviceChargeDialogSaving = false, serviceChargeDialogBranchId = null)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(serviceChargeDialogSaving = false, serviceChargeDialogError = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openSaleDetailDialog(branchId: Int) {
        if (!requireManageSettings()) return
        _uiState.update {
            it.copy(saleDetailDialogBranchId = branchId, saleDetailDialogLoading = true, saleDetailDialogError = null)
        }
        viewModelScope.launch {
            when (val result = repository.getSaleDetailConfig(branchId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        saleDetailDialogLoading = false,
                        saleDetailDialogEnabled = result.data.enabled,
                        saleDetailDialogText = result.data.defaultText,
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(saleDetailDialogLoading = false, saleDetailDialogError = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun dismissSaleDetailDialog() { _uiState.update { it.copy(saleDetailDialogBranchId = null) } }
    fun setSaleDetailDialogEnabled(enabled: Boolean) { _uiState.update { it.copy(saleDetailDialogEnabled = enabled) } }
    fun setSaleDetailDialogText(text: String) {
        _uiState.update { it.copy(saleDetailDialogText = text, saleDetailDialogError = null) }
    }

    fun saveSaleDetailDialog() {
        val state = _uiState.value
        val branchId = state.saleDetailDialogBranchId ?: return
        val text = state.saleDetailDialogText.trim()
        if (state.saleDetailDialogEnabled && text.isEmpty()) {
            _uiState.update { it.copy(saleDetailDialogError = "El texto no puede quedar vacío") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(saleDetailDialogSaving = true, saleDetailDialogError = null) }
            when (val result = repository.updateSaleDetailConfig(branchId, state.saleDetailDialogEnabled, text)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(saleDetailDialogSaving = false, saleDetailDialogBranchId = null)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(saleDetailDialogSaving = false, saleDetailDialogError = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun requestDeleteBranch(id: Int) {
        if (!requireManageSettings()) return
        val branch = _uiState.value.branches.find { it.id == id } ?: return
        if (branch.isMain) {
            _uiState.update { it.copy(error = "No se puede eliminar la sucursal principal") }
            return
        }
        _uiState.update { it.copy(deleteBranchId = id) }
    }
    fun dismissDeleteBranch() { _uiState.update { it.copy(deleteBranchId = null) } }

    fun confirmDeleteBranch() {
        val id = _uiState.value.deleteBranchId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = repository.deleteBranch(id)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(actionLoading = false, deleteBranchId = null) }
                    refresh()
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openCreateSeries() {
        if (!requireManageSettings()) return
        val billingModuleEnabled = _uiState.value.billingModuleEnabled
        _uiState.update {
            it.copy(
                seriesFormOpen = true,
                seriesForm = SeriesFormInput(
                    branchId = it.selectedBranchId,
                    sunatCode = if (billingModuleEnabled) "00" else "00",
                ),
                error = null,
            )
        }
    }

    fun openEditSeries(series: DocumentSeries) {
        if (!requireManageSettings()) return
        val billingModuleEnabled = _uiState.value.billingModuleEnabled
        val code = series.sunatCode.orEmpty()
        if (!billingModuleEnabled && code.isNotBlank() && code != "00") {
            _uiState.update {
                it.copy(error = "Tu plan no incluye facturación electrónica: solo puedes editar series de ${LabelKey.DOC_SALES_NOTE.text.lowercase()}")
            }
            return
        }
        _uiState.update {
            it.copy(
                seriesFormOpen = true,
                seriesForm = SeriesFormInput(
                    id = series.id,
                    branchId = series.branchId,
                    docType = series.docType,
                    series = series.series,
                    category = series.category,
                    sunatCode = if (billingModuleEnabled) code.ifBlank { "00" } else "00",
                    active = series.active,
                    currentNumber = series.currentNumber,
                    locked = series.locked,
                    documentsCount = series.documentsCount,
                    lastCorrelativeUsed = series.lastCorrelativeUsed,
                    canDelete = series.canDelete,
                ),
                error = null,
            )
        }
    }

    fun dismissSeriesForm() { _uiState.update { it.copy(seriesFormOpen = false, error = null) } }
    fun updateSeriesForm(transform: (SeriesFormInput) -> SeriesFormInput) {
        _uiState.update { it.copy(seriesForm = transform(it.seriesForm)) }
    }

    fun saveSeries() {
        if (!requireManageSettings()) return
        val form = _uiState.value.seriesForm
        val billingModuleEnabled = _uiState.value.billingModuleEnabled
        val sunatCode = if (billingModuleEnabled) form.sunatCode.trim().ifBlank { "00" } else "00"
        if (!billingModuleEnabled && sunatCode != "00") {
            _uiState.update { it.copy(error = "Tu plan no incluye facturación electrónica: solo se permiten series de ${LabelKey.DOC_SALES_NOTE.text.lowercase()}") }
            return
        }
        if (form.series.isBlank() || form.branchId == null) {
            _uiState.update { it.copy(error = "Completa sucursal y serie") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            val seriesId = form.id
            val payload = form.copy(sunatCode = sunatCode)
            val result = if (seriesId == null) repository.createSeries(payload) else repository.updateSeries(seriesId, payload)
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(actionLoading = false, seriesFormOpen = false) }
                    loadSeries()
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun requestDeleteSeries(id: Int) {
        if (!requireManageSettings()) return
        val series = _uiState.value.series.find { it.id == id } ?: return
        if (!series.canDelete) {
            _uiState.update { it.copy(error = "No se puede eliminar: la serie ya tiene documentos emitidos") }
            return
        }
        _uiState.update { it.copy(deleteSeriesId = id) }
    }
    fun dismissDeleteSeries() { _uiState.update { it.copy(deleteSeriesId = null) } }

    fun confirmDeleteSeries() {
        val id = _uiState.value.deleteSeriesId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = repository.deleteSeries(id)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(actionLoading = false, deleteSeriesId = null) }
                    loadSeries()
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun loadStaffManagement() {
        viewModelScope.launch {
            _uiState.update { it.copy(staffLoading = true, error = null, staffLoadError = null) }
            when (val result = repository.listStaffManagement()) {
                is AppResult.Success -> _uiState.update { it.copy(staffLoading = false, staffRows = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(staffLoading = false, staffLoadError = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openCreateStaff() {
        if (!requireManageSettings()) return
        val branches = _uiState.value.branches.filter { it.active }
        val defaultBranch = branches.firstOrNull { it.isMain } ?: branches.firstOrNull()
        _uiState.update {
            it.copy(
                staffCreateOpen = true,
                staffCreateForm = StaffCreateFormInput(
                    branchIds = defaultBranch?.let { b -> listOf(b.id) }.orEmpty(),
                ),
                error = null,
            )
        }
    }

    fun dismissCreateStaff() { _uiState.update { it.copy(staffCreateOpen = false, error = null) } }

    fun updateStaffCreateForm(transform: (StaffCreateFormInput) -> StaffCreateFormInput) {
        _uiState.update { it.copy(staffCreateForm = transform(it.staffCreateForm)) }
    }

    fun toggleStaffCreateBranch(branchId: Int) {
        _uiState.update { state ->
            val ids = state.staffCreateForm.branchIds.toMutableList()
            if (ids.contains(branchId)) {
                if (ids.size <= 1) return@update state
                ids.remove(branchId)
            } else {
                ids.add(branchId)
            }
            state.copy(staffCreateForm = state.staffCreateForm.copy(branchIds = ids))
        }
    }

    fun confirmCreateStaff() {
        if (!requireManageSettings()) return
        val form = _uiState.value.staffCreateForm
        val pin = form.pin.filter { it.isDigit() }
        when {
            form.name.isBlank() -> _uiState.update { it.copy(error = "Nombre requerido") }
            form.email.isBlank() -> _uiState.update { it.copy(error = "Email requerido") }
            pin.length !in 4..6 -> _uiState.update { it.copy(error = "PIN de acceso: 4 a 6 dígitos") }
            form.branchIds.isEmpty() -> _uiState.update { it.copy(error = "Selecciona al menos una sucursal") }
            else -> viewModelScope.launch {
                _uiState.update { it.copy(actionLoading = true, error = null) }
                when (val result = repository.createStaffUser(form.copy(pin = pin))) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(actionLoading = false, staffCreateOpen = false) }
                        loadStaffManagement()
                    }
                    is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                    AppResult.Loading -> Unit
                }
            }
        }
    }

    fun openEditStaff(row: RestaurantStaffManagementRow) {
        if (!requireManageSettings()) return
        _uiState.update {
            it.copy(
                staffEditOpen = true,
                staffEditForm = StaffEditFormInput(
                    userId = row.userId,
                    name = row.name,
                    email = row.email,
                    employeeType = row.employeeType.ifBlank { RestaurantEmployeeType.NONE.apiValue },
                    branchIds = row.branchIds,
                    hasPin = row.hasPin,
                    canDiscount = row.canDiscount,
                ),
                error = null,
            )
        }
    }

    fun dismissEditStaff() { _uiState.update { it.copy(staffEditOpen = false, error = null) } }

    fun updateStaffEditForm(transform: (StaffEditFormInput) -> StaffEditFormInput) {
        _uiState.update { it.copy(staffEditForm = transform(it.staffEditForm)) }
    }

    fun toggleStaffEditBranch(branchId: Int) {
        _uiState.update { state ->
            val ids = state.staffEditForm.branchIds.toMutableList()
            if (ids.contains(branchId)) {
                if (ids.size <= 1) return@update state
                ids.remove(branchId)
            } else {
                ids.add(branchId)
            }
            state.copy(staffEditForm = state.staffEditForm.copy(branchIds = ids))
        }
    }

    fun confirmEditStaff() {
        if (!requireManageSettings()) return
        val form = _uiState.value.staffEditForm
        val pin = form.pin.filter { it.isDigit() }
        if (pin.isNotEmpty() && pin.length !in 4..6) {
            _uiState.update { it.copy(error = "PIN de acceso: 4 a 6 dígitos") }
            return
        }
        if (form.branchIds.isEmpty() && form.employeeType.isNotBlank()) {
            _uiState.update { it.copy(error = "Selecciona al menos una sucursal") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = repository.updateStaffUser(form.copy(pin = pin))) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(actionLoading = false, staffEditOpen = false) }
                    loadStaffManagement()
                }
                is AppResult.Error -> _uiState.update { it.copy(actionLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }
}

/** General y especial de restaurantes (Perú, 2027). Si el negocio tiene otra tasa también se ofrece: guardar no debe cambiarla. */
internal fun igvRateOptions(current: Double?): List<String> =
    (listOf("18", "15") + normalizeIgvRateOption(current ?: 18.0)).distinct()

internal fun normalizeIgvRateOption(rate: Double): String =
    if (rate > 0) java.math.BigDecimal.valueOf(rate).stripTrailingZeros().toPlainString() else "18"
