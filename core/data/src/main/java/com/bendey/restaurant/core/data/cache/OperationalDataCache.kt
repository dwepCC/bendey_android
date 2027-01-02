package com.bendey.restaurant.core.data.cache

import com.bendey.restaurant.core.domain.billing.CheckoutMeta
import com.bendey.restaurant.core.domain.catalog.BranchItem
import com.bendey.restaurant.core.domain.catalog.CompanyConfig
import com.bendey.restaurant.core.domain.catalog.RestaurantSettings
import com.bendey.restaurant.core.domain.catalog.SunatConfig
import com.bendey.restaurant.core.domain.delivery.DeliverySettingsCache
import com.bendey.restaurant.core.domain.restaurant.ProductCategory
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class CachedTenantSettings(
    val config: CompanyConfig,
    val sunat: SunatConfig,
    val settings: RestaurantSettings,
    val branches: List<BranchItem>,
)

/**
 * Caché en memoria de datos operativos estables (series, contactos, métodos de pago, categorías).
 * Equivalente a refs/contextos de React (`BranchCheckoutSeriesContext`, `posCheckoutMetaLoadedRef`).
 */
@Singleton
class OperationalDataCache @Inject constructor() {
    private val checkoutMetaByBranch = ConcurrentHashMap<Int, CheckoutMeta>()
    /** Por sucursal: cada una muestra solo las categorías con algo vendible ahí. */
    private val categoriesByBranch = ConcurrentHashMap<Int, List<ProductCategory>>()
    @Volatile
    private var tenantSettings: CachedTenantSettings? = null

    /** Ajustes de delivery (D2.0), compartidos por Ajustes, la hoja de asignar y el POS. Se vacía con [clearAll]. */
    val deliverySettings = DeliverySettingsCache()

    /** Control de descuentos del usuario actual (POS, Mesa y Ajustes). Se vacía con [clearAll]. */
    val opsControls = kotlinx.coroutines.flow.MutableStateFlow<com.bendey.restaurant.core.domain.ops.OpsControls?>(null)

    fun getCheckoutMeta(branchId: Int): CheckoutMeta? = checkoutMetaByBranch[branchId]

    fun setCheckoutMeta(branchId: Int, meta: CheckoutMeta) {
        checkoutMetaByBranch[branchId] = meta
    }

    fun getCategories(branchId: Int): List<ProductCategory>? = categoriesByBranch[branchId]

    fun setCategories(branchId: Int, value: List<ProductCategory>) {
        categoriesByBranch[branchId] = value
    }

    /**
     * Cliente recién creado: se agrega a los datos de cobro ya cargados en vez de vaciarlos. Antes
     * cada «+ Nuevo cliente» del cobro obligaba a bajar de nuevo todos los clientes, series y métodos
     * (609 clientes en El Braserito) justo cuando el cajero está cobrando.
     */
    fun addContactToCheckoutMeta(contact: com.bendey.restaurant.core.domain.billing.ContactBrief) {
        for ((branchId, meta) in checkoutMetaByBranch.entries.toList()) {
            checkoutMetaByBranch[branchId] = meta.copy(
                contacts = meta.contacts.filterNot { it.id == contact.id } + contact,
            )
        }
    }

    fun clearCheckoutMeta(branchId: Int? = null) {
        if (branchId == null) checkoutMetaByBranch.clear()
        else checkoutMetaByBranch.remove(branchId)
    }

    fun clearCategories() {
        categoriesByBranch.clear()
    }

    fun getTenantSettings(): CachedTenantSettings? = tenantSettings

    fun setTenantSettings(value: CachedTenantSettings) {
        tenantSettings = value
    }

    fun updateCompanyConfig(config: CompanyConfig) {
        tenantSettings = tenantSettings?.copy(config = config)
    }

    fun updateSunatConfig(sunat: SunatConfig) {
        tenantSettings = tenantSettings?.copy(sunat = sunat)
    }

    fun updateRestaurantSettings(settings: RestaurantSettings) {
        tenantSettings = tenantSettings?.copy(settings = settings)
    }

    fun updateBranches(branches: List<BranchItem>) {
        tenantSettings = tenantSettings?.copy(branches = branches)
    }

    fun clearTenantSettings() {
        tenantSettings = null
    }

    fun clearAll() {
        checkoutMetaByBranch.clear()
        categoriesByBranch.clear()
        tenantSettings = null
        deliverySettings.invalidate()
        opsControls.value = null
    }
}
