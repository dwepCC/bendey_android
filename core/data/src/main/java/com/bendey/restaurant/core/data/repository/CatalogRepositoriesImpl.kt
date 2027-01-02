package com.bendey.restaurant.core.data.repository

import com.bendey.restaurant.core.domain.locale.NumberText
import com.bendey.restaurant.core.data.cache.CachedTenantSettings
import com.bendey.restaurant.core.data.cache.OperationalDataCache
import com.bendey.restaurant.core.domain.catalog.BranchFormInput
import com.bendey.restaurant.core.domain.catalog.BranchItem
import com.bendey.restaurant.core.domain.catalog.TenantSettingsSnapshot
import com.bendey.restaurant.core.domain.catalog.SeriesFormInput
import com.bendey.restaurant.core.domain.catalog.SaleDetailConfig
import com.bendey.restaurant.core.domain.catalog.ServiceChargeConfig
import com.bendey.restaurant.core.network.dto.SaleDetailConfigUpdateRequestDto
import com.bendey.restaurant.core.network.dto.ServiceChargeUpdateRequestDto
import com.bendey.restaurant.core.domain.billing.DocumentSeries
import com.bendey.restaurant.core.network.api.CompanyApi
import com.bendey.restaurant.core.network.dto.BranchUpsertRequestDto
import com.bendey.restaurant.core.network.dto.DocumentSeriesDto
import com.bendey.restaurant.core.network.dto.SeriesCreateRequestDto
import com.bendey.restaurant.core.network.dto.SeriesUpdateRequestDto
import com.bendey.restaurant.core.domain.catalog.ComboBranchSetting
import com.bendey.restaurant.core.domain.catalog.ComboResolveResult
import com.bendey.restaurant.core.domain.catalog.ComboFixedItem
import com.bendey.restaurant.core.domain.catalog.ComboFormInput
import com.bendey.restaurant.core.domain.catalog.ComboItem
import com.bendey.restaurant.core.domain.catalog.ComboSlot
import com.bendey.restaurant.core.domain.catalog.ComboSlotOption
import com.bendey.restaurant.core.domain.catalog.ComboType
import com.bendey.restaurant.core.domain.catalog.buildComboSaveSlots
import com.bendey.restaurant.core.domain.catalog.normalizeComboDateInput
import com.bendey.restaurant.core.domain.catalog.showPromoDates
import com.bendey.restaurant.core.domain.catalog.usesFixed
import com.bendey.restaurant.core.domain.catalog.CombosRepository
import com.bendey.restaurant.core.domain.catalog.CompanyConfig
import com.bendey.restaurant.core.domain.catalog.CompanyConfigFormInput
import com.bendey.restaurant.core.domain.catalog.UbiItem
import com.bendey.restaurant.core.domain.catalog.DeliveryCompany
import com.bendey.restaurant.core.domain.catalog.DeliveryCompanyFormInput
import com.bendey.restaurant.core.domain.catalog.DeliveryDriver
import com.bendey.restaurant.core.domain.catalog.DeliveryDriverFormInput
import com.bendey.restaurant.core.domain.catalog.DeliveryRepository
import com.bendey.restaurant.core.domain.catalog.ModifierGroup
import com.bendey.restaurant.core.domain.catalog.ModifierGroupFormInput
import com.bendey.restaurant.core.domain.catalog.ModifierOption
import com.bendey.restaurant.core.domain.catalog.ModifierSelectionMode
import com.bendey.restaurant.core.domain.catalog.ModifiersRepository
import com.bendey.restaurant.core.domain.catalog.PreparationAreaFormInput
import com.bendey.restaurant.core.domain.catalog.PreparationAreaItem
import com.bendey.restaurant.core.domain.catalog.PreparationAreasRepository
import com.bendey.restaurant.core.domain.catalog.RestaurantSettings
import com.bendey.restaurant.core.domain.catalog.SettingsRepository
import com.bendey.restaurant.core.domain.catalog.SunatConfig
import com.bendey.restaurant.core.domain.catalog.SunatConfigFormInput
import com.bendey.restaurant.core.domain.delivery.DeliveryBoardData
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.network.dto.AssignDeliveryDriverRequestDto
import com.bendey.restaurant.core.network.dto.DeliveryCancelRequestDto
import com.bendey.restaurant.core.network.dto.DeliveryStatusRequestDto
import com.bendey.restaurant.core.network.dto.DeliverySettingsUpdateRequestDto
import com.bendey.restaurant.core.network.dto.SessionDeliveryFeeRequestDto
import com.bendey.restaurant.core.domain.delivery.DeliverySettings
import com.bendey.restaurant.core.domain.delivery.SessionPayment
import com.bendey.restaurant.core.network.dto.SessionPaymentRequestDto
import com.bendey.restaurant.core.domain.delivery.DeliverySettingsUpdate
import com.bendey.restaurant.core.network.api.CombosApi
import com.bendey.restaurant.core.network.api.DeliveryApi
import com.bendey.restaurant.core.network.api.ModifierGroupsApi
import com.bendey.restaurant.core.network.api.PreparationAreasApi
import com.bendey.restaurant.core.domain.catalog.RestaurantStaffManagementRow
import com.bendey.restaurant.core.domain.catalog.StaffCreateFormInput
import com.bendey.restaurant.core.domain.catalog.StaffEditFormInput
import com.bendey.restaurant.core.network.api.RestaurantApi
import com.bendey.restaurant.core.network.api.SettingsApi
import com.bendey.restaurant.core.network.dto.CreateStaffUserRequestDto
import com.bendey.restaurant.core.network.dto.SetUserStaffRequestDto
import com.bendey.restaurant.core.network.dto.StaffManagementDto
import com.bendey.restaurant.core.network.client.TenantRetrofitProvider
import com.bendey.restaurant.core.network.dto.ComboBranchSettingDto
import com.bendey.restaurant.core.network.dto.ComboDto
import com.bendey.restaurant.core.network.dto.ComboFixedItemDto
import com.bendey.restaurant.core.network.dto.ComboSlotDto
import com.bendey.restaurant.core.network.dto.ComboSlotOptionDto
import com.bendey.restaurant.core.network.dto.ComboUpsertRequestDto
import com.bendey.restaurant.core.network.dto.CompanyConfigDto
import com.bendey.restaurant.core.network.dto.DeliveryCompanyDto
import com.bendey.restaurant.core.network.dto.DeliveryCompanyUpsertRequestDto
import com.bendey.restaurant.core.network.dto.DeliveryDriverDto
import com.bendey.restaurant.core.network.dto.DeliveryDriverUpsertRequestDto
import com.bendey.restaurant.core.network.dto.PreparationAreaDto
import com.bendey.restaurant.core.network.dto.PreparationAreaStatusRequestDto
import com.bendey.restaurant.core.network.dto.PreparationAreaUpsertRequestDto
import com.bendey.restaurant.core.network.dto.ModifierGroupDto
import com.bendey.restaurant.core.network.dto.ModifierGroupUpsertRequestDto
import com.bendey.restaurant.core.network.dto.ModifierOptionDto
import com.bendey.restaurant.core.network.dto.RestaurantSettingsUpdateRequestDto
import com.bendey.restaurant.core.network.dto.DeliveryEarningSettingsUpdateRequestDto
import com.bendey.restaurant.core.network.error.apiCall
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ModifiersRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
) : ModifiersRepository {

    private val api: ModifierGroupsApi
        get() = tenantRetrofitProvider.create()

    override suspend fun listModifierGroups(): AppResult<List<ModifierGroup>> = apiCall {
        api.listModifierGroups().data.map { it.toDomain() }
    }

    override suspend fun createModifierGroup(input: ModifierGroupFormInput): AppResult<ModifierGroup> =
        apiCall {
            api.createModifierGroup(input.toDto()).group.toDomain()
        }

    override suspend fun updateModifierGroup(id: Int, input: ModifierGroupFormInput): AppResult<ModifierGroup> =
        apiCall {
            api.updateModifierGroup(id, input.toDto()).group.toDomain()
        }

    override suspend fun deleteModifierGroup(id: Int): AppResult<Unit> = apiCall {
        api.deleteModifierGroup(id)
    }
}

@Singleton
class PreparationAreasRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
) : PreparationAreasRepository {

    private val api: PreparationAreasApi
        get() = tenantRetrofitProvider.create()

    override suspend fun listPreparationAreas(activeOnly: Boolean): AppResult<List<PreparationAreaItem>> =
        apiCall {
            api.listPreparationAreas(activeOnly = if (activeOnly) "true" else "false")
                .data
                .map { it.toDomain() }
                .sortedWith(compareBy({ it.sortOrder }, { it.name.lowercase() }))
        }

    override suspend fun createPreparationArea(input: PreparationAreaFormInput): AppResult<PreparationAreaItem> =
        apiCall {
            api.createPreparationArea(input.toDto()).data.toDomain()
        }

    override suspend fun updatePreparationArea(id: Int, input: PreparationAreaFormInput): AppResult<Unit> =
        apiCall {
            api.updatePreparationArea(id, input.toDto())
        }

    override suspend fun setPreparationAreaStatus(id: Int, active: Boolean): AppResult<Unit> = apiCall {
        api.setPreparationAreaStatus(id, PreparationAreaStatusRequestDto(active = active))
    }
}

@Singleton
class CombosRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
) : CombosRepository {

    private val api: CombosApi
        get() = tenantRetrofitProvider.create()

    override suspend fun listCombos(includeInactive: Boolean): AppResult<List<ComboItem>> = apiCall {
        // OJO: el backend evalúa `active_only != "0"`, así que "false" NO incluye inactivos: debe ser "0".
        api.listCombos(activeOnly = if (includeInactive) "0" else "true").data.map { it.toListItem() }
    }

    override suspend fun listPosCombos(branchId: Int?): AppResult<List<com.bendey.restaurant.core.domain.pos.PosComboItem>> =
        apiCall {
            api.listCombos(branchId = branchId, activeOnly = "true").data.map { dto ->
                com.bendey.restaurant.core.domain.pos.PosComboItem(
                    id = dto.id,
                    name = dto.name,
                    description = dto.description,
                    comboType = ComboType.fromApi(dto.comboType),
                    basePrice = dto.basePrice,
                    imageUrl = dto.imageUrl,
                )
            }
        }

    override suspend fun getCombo(id: Int): AppResult<ComboFormInput> = apiCall {
        api.getCombo(id).data.toFormInput()
    }

    override suspend fun resolveCombo(id: Int, branchId: Int, comboConfigJson: String): AppResult<ComboResolveResult> =
        apiCall {
            val response = api.resolveCombo(
                id,
                com.bendey.restaurant.core.network.dto.ComboResolveRequestDto(
                    branchId = branchId,
                    comboConfigJson = comboConfigJson.ifBlank { "{}" },
                ),
            )
            val snapshot = response.data
            val unitPrice = response.unitPrice
                ?: snapshot?.unitPrice
                ?: 0.0
            val summaryLines = snapshot?.components.orEmpty().map { comp ->
                com.bendey.restaurant.core.domain.pos.ComboSnapshotComponentInput(
                    productName = comp.productName,
                    presentationName = comp.presentationName,
                    quantity = comp.quantity,
                    modifiersJson = comp.modifiersJson,
                )
            }.let { com.bendey.restaurant.core.domain.pos.formatSnapshotComponentLines(it) }
            ComboResolveResult(unitPrice = unitPrice, summaryLines = summaryLines)
        }

    override suspend fun createCombo(input: ComboFormInput): AppResult<ComboItem> = apiCall {
        api.createCombo(input.toDto()).data.toListItem()
    }

    override suspend fun updateCombo(id: Int, input: ComboFormInput): AppResult<ComboItem> = apiCall {
        api.updateCombo(id, input.toDto()).data.toListItem()
    }

    override suspend fun deleteCombo(id: Int): AppResult<Unit> = apiCall {
        api.deleteCombo(id)
    }
}

@Singleton
class DeliveryRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
    private val operationalDataCache: OperationalDataCache,
) : DeliveryRepository {

    private val api: DeliveryApi
        get() = tenantRetrofitProvider.create()

    override suspend fun listDrivers(): AppResult<List<DeliveryDriver>> = apiCall {
        api.listDeliveryDrivers().data.map { it.toDomain() }
    }

    override suspend fun createDriver(input: DeliveryDriverFormInput): AppResult<Unit> = apiCall {
        api.createDeliveryDriver(input.toDto())
    }

    override suspend fun updateDriver(id: Int, input: DeliveryDriverFormInput): AppResult<Unit> = apiCall {
        api.updateDeliveryDriver(id, input.toDto())
    }

    override suspend fun deleteDriver(id: Int): AppResult<Unit> = apiCall {
        api.deleteDeliveryDriver(id)
    }

    override suspend fun getDeliveryBoard(): AppResult<DeliveryBoardData> = apiCall {
        api.getDeliveryBoard().toDomain()
    }

    override suspend fun assignDriver(sessionId: Int, driverId: Int, deliveryFee: Double?): AppResult<Unit> = apiCall {
        api.assignDeliveryDriver(sessionId, AssignDeliveryDriverRequestDto(driverId, deliveryFee))
        Unit
    }

    override suspend fun getDeliverySettings(forceRefresh: Boolean): AppResult<DeliverySettings> {
        if (!forceRefresh) operationalDataCache.deliverySettings.fresh()?.let { return AppResult.Success(it) }
        return apiCall {
            api.getDeliverySettings().toDomain().also { operationalDataCache.deliverySettings.put(it) }
        }
    }

    override suspend fun updateDeliverySettings(update: DeliverySettingsUpdate): AppResult<DeliverySettings> = apiCall {
        val saved = api.updateDeliverySettings(
            DeliverySettingsUpdateRequestDto(update.feeEnabled, update.deliveryFee, update.feeIgvAffectation, update.codEnabled,
                update.manualPaymentEnabled, update.paymentReviewMinutes, update.minOrderAmount, update.etaMinutes, update.restrictToZones),
        ).toDomain()
        operationalDataCache.deliverySettings.put(saved)
        saved
    }

    override fun peekDeliverySettings(): DeliverySettings? = operationalDataCache.deliverySettings.value.value

    override suspend fun setSessionDeliveryFee(sessionId: Int, amount: Double): AppResult<Unit> = apiCall {
        api.setSessionDeliveryFee(sessionId, SessionDeliveryFeeRequestDto(amount))
        Unit
    }

    override suspend fun cancelDeliveryOrder(sessionId: Int, reason: String): AppResult<Unit> = apiCall {
        api.cancelDeliveryOrder(sessionId, DeliveryCancelRequestDto(reason.trim()))
        Unit
    }

    override suspend fun updateAssignmentStatus(
        assignmentId: Int,
        status: String,
        failedReason: String?,
        forceReason: String?,
    ): AppResult<Unit> = apiCall {
        api.updateDeliveryAssignmentStatus(
            assignmentId,
            DeliveryStatusRequestDto(
                status,
                failedReason?.trim()?.takeIf { it.isNotEmpty() },
                forceReason?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
        Unit
    }

    override suspend fun setSessionPayment(sessionId: Int, mode: String, cashTendered: Double?): AppResult<SessionPayment?> = apiCall {
        api.setSessionPayment(sessionId, SessionPaymentRequestDto(mode, cashTendered)).toPayment()
    }

    override suspend fun collectAssignment(assignmentId: Int): AppResult<SessionPayment?> = apiCall {
        api.collectDeliveryAssignment(assignmentId).toPayment()
    }

    override suspend fun listCompanies(): AppResult<List<DeliveryCompany>> = apiCall {
        api.listDeliveryCompanies().data.map { it.toDomain() }
    }

    override suspend fun createCompany(input: DeliveryCompanyFormInput): AppResult<Unit> = apiCall {
        api.createDeliveryCompany(DeliveryCompanyUpsertRequestDto(name = input.name.trim()))
    }

    override suspend fun updateCompany(id: Int, name: String, active: Boolean): AppResult<Unit> = apiCall {
        api.updateDeliveryCompany(id, DeliveryCompanyUpsertRequestDto(name = name.trim(), active = active))
    }

    override suspend fun deleteCompany(id: Int): AppResult<Unit> = apiCall {
        api.deleteDeliveryCompany(id)
    }
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
    private val operationalDataCache: OperationalDataCache,
) : SettingsRepository {

    /** R10.5: cualquier cambio de metodos de pago / cuentas / series / contactos descarta la cache de cobro. */
    private suspend inline fun <T> mutating(crossinline block: suspend () -> T): AppResult<T> {
        val result = apiCall { block() }
        if (result is AppResult.Success) operationalDataCache.clearCheckoutMeta()
        return result
    }


    private val api: SettingsApi
        get() = tenantRetrofitProvider.create()

    override fun invalidateTenantSettingsCache() {
        operationalDataCache.clearTenantSettings()
    }

    override fun peekTenantSettings(): TenantSettingsSnapshot? =
        operationalDataCache.getTenantSettings()?.toSnapshot()

    override suspend fun preloadTenantSettings() {
        if (operationalDataCache.getTenantSettings() != null) return
        coroutineScope {
            val configDeferred = async { runCatching { fetchCompanyConfig() }.getOrNull() }
            val sunatDeferred = async { runCatching { fetchSunatConfig() }.getOrNull() }
            val settingsDeferred = async { runCatching { fetchRestaurantSettings() }.getOrNull() }
            val branchesDeferred = async { runCatching { fetchBranches() }.getOrNull() }
            val config = configDeferred.await()
            val sunat = sunatDeferred.await()
            val settings = settingsDeferred.await()
            val branches = branchesDeferred.await()
            if (config != null && sunat != null && settings != null && branches != null) {
                operationalDataCache.setTenantSettings(
                    CachedTenantSettings(
                        config = config,
                        sunat = sunat,
                        settings = settings,
                        branches = branches,
                    ),
                )
            }
        }
    }

    override suspend fun getCompanyConfig(): AppResult<CompanyConfig> {
        operationalDataCache.getTenantSettings()?.config?.let { return AppResult.Success(it) }
        return apiCall {
            fetchCompanyConfig().also { config ->
                operationalDataCache.getTenantSettings()?.let { operationalDataCache.updateCompanyConfig(config) }
            }
        }
    }

    override suspend fun updateCompanyConfig(input: CompanyConfigFormInput): AppResult<CompanyConfig> =
        apiCall {
            val current = api.getCompanyConfig()
            api.updateCompanyConfig(
                current.copy(
                    tradeName = input.tradeName.trim().ifBlank { current.tradeName },
                    // Vacío = borrarlo: antes volvía el valor anterior y la app decía que había guardado.
                    address = input.address.trim(),
                    ubigeo = input.ubigeo.trim().ifBlank { current.ubigeo ?: "" },
                    phone = input.phone.trim(),
                    email = input.email.trim(),
                ),
            ).data.toDomain().also { operationalDataCache.updateCompanyConfig(it) }
        }

    override suspend fun getUbigeoRegiones(): AppResult<List<UbiItem>> =
        apiCall { api.getGeo("region").data.map { UbiItem(it.code, it.name) } }

    override suspend fun getUbigeoProvincias(regionId: String): AppResult<List<UbiItem>> =
        apiCall { api.getGeo("province", regionId).data.map { UbiItem(it.code, it.name) } }

    override suspend fun getUbigeoDistritos(provinciaId: String): AppResult<List<UbiItem>> =
        apiCall { api.getGeo("district", provinciaId).data.map { UbiItem(it.code, it.name) } }

    override suspend fun getSunatConfig(): AppResult<SunatConfig> {
        operationalDataCache.getTenantSettings()?.sunat?.let { return AppResult.Success(it) }
        return apiCall {
            fetchSunatConfig().also { sunat ->
                operationalDataCache.getTenantSettings()?.let { operationalDataCache.updateSunatConfig(sunat) }
            }
        }
    }

    override suspend fun updateSunatConfig(input: SunatConfigFormInput): AppResult<SunatConfig> = apiCall {
        val current = api.getSunatConfig()
        val taxRate = input.taxRate.replace(",", ".").toDoubleOrNull() ?: current.taxRate
        api.updateSunatConfig(
            current.copy(
                taxRate = taxRate,
                isNRUS = input.isNRUS,
                hasAmazonBenefit = input.hasAmazonBenefit,
            ),
        )
        api.getSunatConfig().toDomain().also { operationalDataCache.updateSunatConfig(it) }
    }

    override suspend fun listBranches(): AppResult<List<BranchItem>> {
        operationalDataCache.getTenantSettings()?.branches?.let { return AppResult.Success(it) }
        return apiCall {
            fetchBranches().also { branches ->
                operationalDataCache.getTenantSettings()?.let { operationalDataCache.updateBranches(branches) }
            }
        }
    }

    override suspend fun createBranch(input: BranchFormInput): AppResult<Unit> = apiCall {
        tenantRetrofitProvider.create<CompanyApi>().createBranch(input.toDto())
    }

    override suspend fun updateBranch(id: Int, input: BranchFormInput): AppResult<Unit> = apiCall {
        tenantRetrofitProvider.create<CompanyApi>().updateBranch(id, input.toDto())
    }

    override suspend fun deleteBranch(id: Int): AppResult<Unit> = apiCall {
        tenantRetrofitProvider.create<CompanyApi>().deleteBranch(id)
    }

    override suspend fun getSaleDetailConfig(branchId: Int): AppResult<SaleDetailConfig> = apiCall {
        val dto = tenantRetrofitProvider.create<CompanyApi>().getSaleDetailConfig(branchId).data
        SaleDetailConfig(
            branchId = dto?.branchId ?: branchId,
            enabled = dto?.enabled ?: false,
            defaultText = dto?.defaultText?.takeIf { it.isNotBlank() } ?: "Por consumo",
        )
    }

    override suspend fun updateSaleDetailConfig(branchId: Int, enabled: Boolean, defaultText: String): AppResult<SaleDetailConfig> =
        apiCall {
            val dto = tenantRetrofitProvider.create<CompanyApi>()
                .updateSaleDetailConfig(branchId, SaleDetailConfigUpdateRequestDto(enabled = enabled, defaultText = defaultText))
                .data
            SaleDetailConfig(
                branchId = dto?.branchId ?: branchId,
                enabled = dto?.enabled ?: enabled,
                defaultText = dto?.defaultText?.takeIf { it.isNotBlank() } ?: defaultText,
            )
        }

    override suspend fun getServiceChargeConfig(branchId: Int): AppResult<ServiceChargeConfig> = apiCall {
        val dto = tenantRetrofitProvider.create<CompanyApi>().getServiceCharge(branchId).data
        ServiceChargeConfig(
            branchId = dto?.branchId ?: branchId,
            enabled = dto?.enabled ?: false,
            rate = dto?.rate ?: 0.0,
        )
    }

    override suspend fun updateServiceChargeConfig(branchId: Int, enabled: Boolean, rate: Double): AppResult<ServiceChargeConfig> =
        apiCall {
            val dto = tenantRetrofitProvider.create<CompanyApi>()
                .updateServiceCharge(branchId, ServiceChargeUpdateRequestDto(enabled = enabled, rate = rate))
                .data
            ServiceChargeConfig(
                branchId = dto?.branchId ?: branchId,
                enabled = dto?.enabled ?: enabled,
                rate = dto?.rate ?: rate,
            )
        }

    override suspend fun listSeries(branchId: Int?): AppResult<List<DocumentSeries>> = apiCall {
        tenantRetrofitProvider.create<CompanyApi>()
            .listSeries(branchId = branchId)
            .data
            .map { it.toDocumentSeries() }
    }

    override suspend fun createSeries(input: SeriesFormInput): AppResult<Unit> = mutating {
        val branchId = input.branchId ?: error("Selecciona sucursal")
        tenantRetrofitProvider.create<CompanyApi>().createSeries(
            SeriesCreateRequestDto(
                branchId = branchId,
                docType = input.docType.trim(),
                series = input.series.trim(),
                category = input.category,
                sunatCode = input.sunatCode.ifBlank { "00" },
            ),
        )
    }

    override suspend fun updateSeries(id: Int, input: SeriesFormInput): AppResult<Unit> = mutating {
        tenantRetrofitProvider.create<CompanyApi>().updateSeries(
            id,
            SeriesUpdateRequestDto(
                series = input.series.trim(),
                active = input.active,
                docType = input.docType.trim(),
                sunatCode = input.sunatCode.ifBlank { "00" },
                category = input.category,
                correlative = input.currentNumber.takeIf { it >= 0 },
            ),
        )
    }

    override suspend fun deleteSeries(id: Int): AppResult<Unit> = mutating {
        tenantRetrofitProvider.create<CompanyApi>().deleteSeries(id)
    }

    override suspend fun getRestaurantSettings(): AppResult<RestaurantSettings> {
        operationalDataCache.getTenantSettings()?.settings?.let { return AppResult.Success(it) }
        return apiCall {
            fetchRestaurantSettings().also { settings ->
                operationalDataCache.getTenantSettings()?.let { operationalDataCache.updateRestaurantSettings(settings) }
            }
        }
    }

    override suspend fun updateDeletionPin(pin: String): AppResult<Unit> = apiCall {
        api.updateRestaurantSettings(RestaurantSettingsUpdateRequestDto(deletionPin = pin))
        fetchRestaurantSettings().also { operationalDataCache.updateRestaurantSettings(it) }
    }

    override suspend fun updateDeliveryEarningPerOrder(amount: Double): AppResult<Unit> = apiCall {
        api.updateDeliveryEarningSettings(DeliveryEarningSettingsUpdateRequestDto(earningPerOrder = amount))
        fetchRestaurantSettings().also { operationalDataCache.updateRestaurantSettings(it) }
    }

    override suspend fun listStaffManagement(): AppResult<List<RestaurantStaffManagementRow>> = apiCall {
        tenantRetrofitProvider.create<RestaurantApi>()
            .listStaffManagement()
            .data
            .map { it.toDomain() }
    }

    override suspend fun createStaffUser(input: StaffCreateFormInput): AppResult<Unit> = apiCall {
        tenantRetrofitProvider.create<RestaurantApi>().createStaffUser(
            CreateStaffUserRequestDto(
                name = input.name.trim(),
                email = input.email.trim(),
                phone = input.phone.trim().ifBlank { null },
                employeeType = input.employeeType,
                pin = input.pin.filter { it.isDigit() },
                branchIds = input.branchIds,
            ),
        )
    }

    override suspend fun updateStaffUser(input: StaffEditFormInput): AppResult<Unit> = apiCall {
        tenantRetrofitProvider.create<RestaurantApi>().setUserStaff(
            userId = input.userId,
            body = SetUserStaffRequestDto(
                employeeType = input.employeeType,
                pin = input.pin.filter { it.isDigit() }.takeIf { it.isNotBlank() },
                clearPin = input.clearPin.takeIf { it },
                branchIds = input.branchIds.takeIf { it.isNotEmpty() },
                canDiscount = input.canDiscount,
            ),
        )
    }

    private suspend fun fetchCompanyConfig(): CompanyConfig =
        api.getCompanyConfig().toDomain()

    private suspend fun fetchSunatConfig(): SunatConfig =
        api.getSunatConfig().toDomain()

    private suspend fun fetchRestaurantSettings(): RestaurantSettings =
        api.getRestaurantSettings().let {
            RestaurantSettings(hasDeletionPin = it.hasDeletionPin, deliveryEarningPerOrder = it.deliveryEarningPerOrder)
        }

    private suspend fun fetchBranches(): List<BranchItem> =
        api.listBranches().data.map {
            BranchItem(
                id = it.id,
                name = it.name,
                address = it.address,
                phone = it.phone,
                fiscalDomicileCode = it.fiscalDomicileCode.orEmpty(),
                isMain = it.isMain,
                active = it.active ?: true,
            )
        }
}

private fun CachedTenantSettings.toSnapshot() = TenantSettingsSnapshot(
    config = config,
    sunat = sunat,
    settings = settings,
    branches = branches,
)

private fun StaffManagementDto.toDomain() = RestaurantStaffManagementRow(
    userId = userId,
    name = name,
    email = email,
    active = active,
    staffId = staffId,
    employeeType = employeeType,
    displayName = displayName,
    staffCode = staffCode,
    hasPin = hasPin,
    staffActive = staffActive,
    profileComplete = profileComplete,
    branchIds = branchIds,
    branchNames = branchNames,
    canDiscount = canDiscount,
)


private fun BranchFormInput.toDto() = BranchUpsertRequestDto(
    name = name.trim(),
    address = address.trim(),
    phone = phone.trim(),
    fiscalDomicileCode = fiscalDomicileCode.trim().ifBlank { null },
    isMain = isMain,
    active = active,
)

private fun DocumentSeriesDto.toDocumentSeries(): DocumentSeries {
    val correlativeValue = correlative ?: currentNumber
    val sales = salesCount ?: 0
    val computedLocked = locked ?: (correlativeValue > 1 || sales > 0)
    val computedCanDelete = canDelete ?: !computedLocked
    return DocumentSeries(
        id = id,
        branchId = branchId,
        docType = docType,
        series = series,
        category = category,
        sunatCode = sunatCode,
        active = active,
        currentNumber = correlativeValue,
        locked = computedLocked,
        documentsCount = documentsCount ?: sales,
        lastCorrelativeUsed = lastCorrelativeUsed ?: 0,
        canDelete = computedCanDelete,
        regimeBlocked = regimeBlocked,
    )
}

private fun PreparationAreaDto.toDomain() = PreparationAreaItem(
    id = id,
    name = name,
    description = description,
    color = color,
    estimatedMinutes = estimatedMinutes,
    sortOrder = sortOrder,
    active = active,
)

private fun PreparationAreaFormInput.toDto(): PreparationAreaUpsertRequestDto {
    return PreparationAreaUpsertRequestDto(
        name = name.trim(),
        description = description.trim(),
        color = color.trim().ifBlank { "#3B82F6" },
        estimatedMinutes = estimatedMinutes.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        sortOrder = sortOrder.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        active = active,
    )
}

private fun ModifierGroupDto.toDomain() = ModifierGroup(
    id = id,
    name = name,
    required = required,
    selectionMode = ModifierSelectionMode.fromApi(
        selectionMode ?: if (multiSelect == true) "multiple" else "single",
    ),
    minSelect = minSelect ?: 0,
    maxSelect = maxSelect ?: 0,
    options = options.map {
        ModifierOption(id = it.id, name = it.name, extraPrice = it.extraPrice)
    },
)

private fun ModifierGroupFormInput.toDto(): ModifierGroupUpsertRequestDto {
    val min = minSelect.toIntOrNull() ?: 0
    val max = maxSelect.toIntOrNull() ?: 0
    return ModifierGroupUpsertRequestDto(
        name = name.trim(),
        required = required,
        multiSelect = selectionMode != ModifierSelectionMode.SINGLE,
        minSelect = min,
        maxSelect = max,
        selectionMode = selectionMode.apiValue,
        options = options
            .filter { it.name.trim().isNotEmpty() }
            .map { ModifierOptionDto(id = it.id, name = it.name.trim(), extraPrice = it.extraPrice) },
    )
}

private fun ComboDto.toListItem() = ComboItem(
    id = id,
    name = name,
    description = description,
    comboType = ComboType.fromApi(comboType),
    basePrice = basePrice,
    active = active,
    fixedItemsCount = fixedItems.size,
    slotsCount = slots.size,
    validFrom = validFrom,
    validTo = validTo,
    imageUrl = imageUrl,
)

private fun ComboDto.toFormInput() = ComboFormInput(
    name = name,
    description = description.orEmpty(),
    comboType = ComboType.fromApi(comboType),
    basePrice = NumberText.format(basePrice, 2),
    active = active,
    validFrom = toDateInput(validFrom),
    validTo = toDateInput(validTo),
    fixedItems = fixedItems.map {
        ComboFixedItem(
            id = it.id,
            productId = it.productId,
            presentationId = it.presentationId,
            quantity = it.quantity,
        )
    },
    slots = slots.map { slot ->
        ComboSlot(
            id = slot.id,
            name = slot.name,
            minPick = slot.minPick,
            maxPick = slot.maxPick,
            selectionMode = ModifierSelectionMode.fromComboSlotApi(slot.selectionMode),
            options = slot.options.map { option ->
                ComboSlotOption(
                    id = option.id,
                    productId = option.productId,
                    presentationId = option.presentationId,
                    quantity = option.quantity,
                    upgradePrice = option.upgradePrice,
                )
            },
        )
    },
    branchSettings = branchSettings.map {
        ComboBranchSetting(
            branchId = it.branchId,
            active = it.active,
            priceOverride = it.priceOverride?.let { price -> NumberText.format(price, 2) }.orEmpty(),
        )
    },
    imageUrl = imageUrl,
)

private fun ComboFormInput.toDto(): ComboUpsertRequestDto {
    val price = basePrice.replace(",", ".").toDoubleOrNull()
        ?: throw IllegalArgumentException("Precio base inválido")
    val fixedPayload = fixedItems
        .filter { it.productId > 0 }
        .mapIndexed { index, item ->
            ComboFixedItemDto(
                id = item.id,
                productId = item.productId,
                presentationId = item.presentationId,
                quantity = if (item.quantity > 0) item.quantity else 1.0,
                sortOrder = index,
            )
        }
    val slotsPayload = buildComboSaveSlots(comboType, slots)
        .filter { it.name.trim().isNotEmpty() }
        .mapIndexed { slotIndex, slot ->
            ComboSlotDto(
                id = slot.id,
                name = slot.name.trim(),
                minPick = slot.minPick.coerceAtLeast(1),
                maxPick = slot.maxPick.coerceAtLeast(1),
                selectionMode = slot.selectionMode.apiValue,
                sortOrder = slotIndex,
                options = slot.options
                    .filter { it.productId > 0 }
                    .mapIndexed { optionIndex, option ->
                        ComboSlotOptionDto(
                            id = option.id,
                            productId = option.productId,
                            presentationId = option.presentationId,
                            quantity = if (option.quantity > 0) option.quantity else 1.0,
                            upgradePrice = option.upgradePrice,
                            sortOrder = optionIndex,
                        )
                    },
            )
        }
    return ComboUpsertRequestDto(
        name = name.trim(),
        description = description.trim().ifBlank { null },
        comboType = comboType.apiValue,
        basePrice = price,
        active = active,
        validFrom = if (comboType.showPromoDates()) normalizeComboDateInput(validFrom) else null,
        validTo = if (comboType.showPromoDates()) normalizeComboDateInput(validTo) else null,
        fixedItems = if (usesFixed()) fixedPayload else emptyList(),
        slots = slotsPayload,
        branchSettings = branchSettings.map {
            ComboBranchSettingDto(
                branchId = it.branchId,
                active = it.active,
                priceOverride = it.priceOverride.replace(",", ".").toDoubleOrNull(),
            )
        },
    )
}

private fun toDateInput(value: String?): String {
    val raw = value?.trim().orEmpty()
    if (raw.length >= 10) return raw.take(10)
    return raw
}

private fun DeliveryDriverDto.toDomain() = DeliveryDriver(
    id = id,
    name = name,
    phone = phone.orEmpty(),
    vehicleType = vehicleType.orEmpty(),
    plate = plate.orEmpty(),
    active = active,
    notes = notes.orEmpty(),
    deliveryCompanyId = deliveryCompanyId,
    deliveryCompanyName = deliveryCompany?.name,
    staffId = staffId,
)

private fun DeliveryDriverFormInput.toDto() = DeliveryDriverUpsertRequestDto(
    name = name.trim(),
    phone = phone.trim().ifBlank { null },
    vehicleType = vehicleType.trim().ifBlank { null },
    plate = plate.trim().ifBlank { null },
    notes = notes.trim().ifBlank { null },
    active = active,
    deliveryCompanyId = deliveryCompanyId,
    staffId = staffId,
)

private fun DeliveryCompanyDto.toDomain() = DeliveryCompany(
    id = id,
    name = name,
    active = active,
)

private fun CompanyConfigDto.toDomain() = CompanyConfig(
    businessName = businessName,
    tradeName = tradeName,
    ruc = ruc,
    address = address,
    ubigeo = ubigeo ?: "",
    phone = phone,
    email = email,
    currency = currency,
    logoUrl = logoUrl,
)

private fun com.bendey.restaurant.core.network.dto.SunatConfigDto.toDomain() = SunatConfig(
    sunatEnabled = sunatEnabled,
    taxRate = taxRate,
    isNRUS = isNRUS,
    hasAmazonBenefit = hasAmazonBenefit,
)
