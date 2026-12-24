package com.bendey.restaurant.core.data.repository

import com.bendey.restaurant.core.data.cache.OperationalDataCache
import com.bendey.restaurant.core.domain.billing.ContactBrief
import com.bendey.restaurant.core.domain.contacts.ConsultaDniResult
import com.bendey.restaurant.core.domain.contacts.ConsultaRucResult
import com.bendey.restaurant.core.domain.contacts.ContactFormInput
import com.bendey.restaurant.core.domain.contacts.ContactsRepository
import com.bendey.restaurant.core.domain.contacts.CustomerContact
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.network.api.ConsultaApi
import com.bendey.restaurant.core.network.api.ContactsApi
import com.bendey.restaurant.core.network.client.TenantRetrofitProvider
import com.bendey.restaurant.core.network.dto.ContactDto
import com.bendey.restaurant.core.network.dto.ConsultaDniRequestDto
import com.bendey.restaurant.core.network.dto.ConsultaRucRequestDto
import com.bendey.restaurant.core.network.dto.CreateContactRequestDto
import com.bendey.restaurant.core.network.dto.UpdateContactRequestDto
import com.bendey.restaurant.core.network.error.apiCall
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactsRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
    private val operationalDataCache: OperationalDataCache,
) : ContactsRepository {

    /** R10.5: cualquier cambio de metodos de pago / cuentas / series / contactos descarta la cache de cobro. */
    private suspend inline fun <T> mutating(crossinline block: suspend () -> T): AppResult<T> {
        val result = apiCall { block() }
        if (result is AppResult.Success) operationalDataCache.clearCheckoutMeta()
        return result
    }


    private val contactsApi: ContactsApi
        get() = tenantRetrofitProvider.create()

    private val consultaApi: ConsultaApi
        get() = tenantRetrofitProvider.create()

    override suspend fun purchaseHistory(
        id: Int,
        page: Int,
        limit: Int,
    ): AppResult<com.bendey.restaurant.core.domain.contacts.PurchaseHistoryPage> = apiCall {
        val d = contactsApi.purchaseHistory(id, page, limit).data
        val s = d?.summary
        com.bendey.restaurant.core.domain.contacts.PurchaseHistoryPage(
            summary = com.bendey.restaurant.core.domain.contacts.PurchaseHistorySummary(
                orders = s?.orders ?: 0,
                totalSpent = s?.totalSpent ?: 0.0,
                avgTicket = s?.avgTicket ?: 0.0,
                firstVisit = s?.firstVisit?.takeIf { it.isNotBlank() },
                lastVisit = s?.lastVisit?.takeIf { it.isNotBlank() },
            ),
            topProducts = d?.topProducts.orEmpty().map {
                com.bendey.restaurant.core.domain.contacts.PurchaseTopProduct(
                    it.productId ?: 0, it.description.orEmpty(), it.quantity ?: 0.0, it.total ?: 0.0,
                )
            },
            sales = d?.sales.orEmpty().map {
                com.bendey.restaurant.core.domain.contacts.PurchaseSale(
                    id = it.id ?: 0,
                    number = it.number.orEmpty(),
                    docType = it.docType.orEmpty(),
                    issueDate = it.issueDate.orEmpty(),
                    total = it.total ?: 0.0,
                    status = it.status.orEmpty(),
                    sessionId = it.sessionId,
                )
            },
            total = d?.total ?: 0,
            page = d?.page ?: page,
            limit = d?.limit ?: limit,
        )
    }

    override suspend fun listCustomers(
        query: String,
        includeInactive: Boolean,
        type: String,
    ): AppResult<List<CustomerContact>> = apiCall {
        contactsApi.listContacts(
            query = query,
            type = type,
            status = if (includeInactive) "all" else "active",
        ).data.map { it.toCustomer() }
    }

    override suspend fun listCustomersPage(
        query: String,
        includeInactive: Boolean,
        page: Int,
        perPage: Int,
        type: String,
    ): AppResult<Pair<List<CustomerContact>, Int>> = apiCall {
        val response = contactsApi.listContacts(
            query = query,
            type = type,
            status = if (includeInactive) "all" else "active",
            page = page,
            perPage = perPage,
        )
        val items = response.data.map { it.toCustomer() }
        items to (response.total ?: items.size)
    }

    override suspend fun getCustomer(id: Int): AppResult<CustomerContact> = apiCall {
        contactsApi.getContact(id).data.toCustomer()
    }

    override suspend fun createCustomer(input: ContactFormInput, type: String): AppResult<CustomerContact> {
        val dto = when (val result = apiCall { contactsApi.createContact(input.toCreateDto(type)).data }) {
            is AppResult.Success -> result.data
            is AppResult.Error -> return result
            AppResult.Loading -> return AppResult.Loading
        }
        // Un cliente nuevo no cambia series ni métodos: se suma a la caché del cobro en vez de vaciarla.
        // Los proveedores no van al cobro.
        if (type == "customer" || type == "both") {
            operationalDataCache.addContactToCheckoutMeta(
                ContactBrief(
                    id = dto.id,
                    docType = dto.docType,
                    docNumber = dto.docNumber,
                    businessName = dto.businessName.ifBlank { dto.tradeName },
                    active = dto.active,
                ),
            )
        }
        return AppResult.Success(dto.toCustomer())
    }

    override suspend fun updateCustomer(id: Int, input: ContactFormInput, type: String): AppResult<CustomerContact> = mutating {
        contactsApi.updateContact(id, input.toUpdateDto(type)).data.toCustomer()
    }

    override suspend fun deleteCustomer(id: Int): AppResult<Unit> = mutating {
        contactsApi.deleteContact(id)
    }

    override suspend fun toggleCustomer(id: Int): AppResult<Unit> = mutating {
        contactsApi.toggleContact(id)
    }

    override suspend fun consultDni(tenantRuc: String, dni: String): AppResult<ConsultaDniResult> = apiCall {
        val response = consultaApi.consultDni(
            ConsultaDniRequestDto(dni = dni.trim(), tenantRuc = tenantRuc.trim()),
        )
        ConsultaDniResult(
            success = response.success,
            nombreCompleto = response.nombreCompleto,
            direccion = response.direccion,
        )
    }

    override suspend fun consultRuc(tenantRuc: String, ruc: String): AppResult<ConsultaRucResult> = apiCall {
        val response = consultaApi.consultRuc(
            ConsultaRucRequestDto(ruc = ruc.trim(), tenantRuc = tenantRuc.trim()),
        )
        ConsultaRucResult(
            success = response.success,
            razonSocial = response.razonSocial,
            direccion = response.direccion,
            ubigeo = response.ubigeo,
            estado = response.estado,
        )
    }
}


private fun ContactDto.toCustomer() = CustomerContact(
    id = id,
    docType = docType,
    docNumber = docNumber,
    businessName = businessName,
    tradeName = tradeName.takeIf { it.isNotBlank() },
    address = address?.takeIf { it.isNotBlank() },
    ubigeo = ubigeo?.takeIf { it.isNotBlank() },
    phone = phone?.takeIf { it.isNotBlank() },
    email = email?.takeIf { it.isNotBlank() },
    active = active,
)

private fun ContactFormInput.toCreateDto(type: String) = CreateContactRequestDto(
    type = type,
    docType = docType.code,
    docNumber = docNumber.trim(),
    businessName = businessName.trim(),
    tradeName = tradeName.trim(),
    address = address.trim(),
    ubigeo = ubigeo.trim().takeIf { it.length >= 6 },
    phone = phone.trim(),
    email = email.trim(),
)

private fun ContactFormInput.toUpdateDto(type: String) = UpdateContactRequestDto(
    type = type,
    docType = docType.code,
    docNumber = docNumber.trim(),
    businessName = businessName.trim(),
    tradeName = tradeName.trim(),
    address = address.trim(),
    ubigeo = ubigeo.trim().takeIf { it.isNotBlank() },
    phone = phone.trim(),
    email = email.trim(),
)
