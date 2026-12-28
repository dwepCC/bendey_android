package com.bendey.restaurant.feature.clientes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.domain.contacts.ContactDocType
import com.bendey.restaurant.core.domain.contacts.ContactFormInput
import com.bendey.restaurant.core.domain.contacts.ContactsRepository
import com.bendey.restaurant.core.domain.contacts.PurchaseHistoryRules
import com.bendey.restaurant.core.domain.contacts.CustomerContact
import com.bendey.restaurant.core.domain.contacts.EcRucConfirm
import com.bendey.restaurant.core.domain.contacts.sanitizeDocNumber
import com.bendey.restaurant.core.domain.contacts.toFormInput
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.session.UserSessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClientesUiState(
    val loading: Boolean = false,
    val actionLoading: Boolean = false,
    val consulting: Boolean = false,
    val contacts: List<CustomerContact> = emptyList(),
    /** Total del servidor para la búsqueda actual (la lista carga de a [CLIENTES_PAGE_SIZE]). */
    val total: Int = 0,
    val page: Int = 1,
    /** Búsqueda con la que se cargó la lista actual (searchQuery puede ir adelantada mientras escribe). */
    val listQuery: String = "",
    val loadingMore: Boolean = false,
    val searchQuery: String = "",
    val showInactive: Boolean = false,
    val tenantRuc: String = "",
    val formOpen: Boolean = false,
    val editingContactId: Int? = null,
    val form: ContactFormInput = ContactFormInput(),
    val deleteContactId: Int? = null,
    val error: String? = null,
    val snackMessage: String? = null,
    /** Panel «Historial» del cliente abierto (null = cerrado). */
    val history: HistorialUiState? = null,
) {
    val hasMore: Boolean get() = contacts.size < total
}

/** Antes la pantalla bajaba todos los clientes de una vez (609 en El Braserito). */
const val CLIENTES_PAGE_SIZE = 50

@OptIn(FlowPreview::class)
@HiltViewModel
class ClientesViewModel @Inject constructor(
    private val contactsRepository: ContactsRepository,
    private val sessionStore: UserSessionStore,
) : ViewModel() {

    private val ecRucConfirm = EcRucConfirm()
    private val _uiState = MutableStateFlow(ClientesUiState())
    val uiState: StateFlow<ClientesUiState> = _uiState.asStateFlow()

    private val searchFlow = MutableStateFlow("")
    private var listJob: Job? = null

    init {
        viewModelScope.launch {
            sessionStore.tenantFlow.collect { tenant ->
                _uiState.update { it.copy(tenantRuc = tenant?.ruc.orEmpty()) }
            }
        }
        refresh()
        viewModelScope.launch {
            searchFlow
                .debounce(900)
                .distinctUntilChanged()
                .collect { query ->
                    val normalized = query.trim()
                    if (normalized.length >= 2 || normalized.isEmpty()) {
                        _uiState.update { it.copy(searchQuery = normalized) }
                        refresh()
                    }
                }
        }
    }

    fun setSearchQuery(value: String) {
        _uiState.update { it.copy(searchQuery = value) }
        searchFlow.value = value
    }

    fun setShowInactive(show: Boolean) {
        _uiState.update { it.copy(showInactive = show) }
        refresh()
    }

    /** Primera página de la búsqueda actual; cancela la carga anterior (búsqueda vieja o «más»). */
    fun refresh() {
        listJob?.cancel()
        listJob = viewModelScope.launch {
            val query = _uiState.value.searchQuery
            _uiState.update { it.copy(loading = true, loadingMore = false, error = null) }
            when (val result = contactsRepository.listCustomersPage(
                query = query,
                includeInactive = _uiState.value.showInactive,
                page = 1,
                perPage = CLIENTES_PAGE_SIZE,
            )) {
                is AppResult.Success -> _uiState.update {
                    it.copy(loading = false, contacts = result.data.first, total = result.data.second, page = 1, listQuery = query)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(loading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    /** Siguiente página al llegar al final de la lista. */
    fun loadMore() {
        val state = _uiState.value
        if (state.loading || state.loadingMore || !state.hasMore) return
        val next = state.page + 1
        listJob = viewModelScope.launch {
            _uiState.update { it.copy(loadingMore = true) }
            when (val result = contactsRepository.listCustomersPage(
                query = state.listQuery,
                includeInactive = state.showInactive,
                page = next,
                perPage = CLIENTES_PAGE_SIZE,
            )) {
                is AppResult.Success -> _uiState.update { current ->
                    // Si mientras tanto cambió la búsqueda, refresh() ya canceló esto; por si acaso, no mezclar.
                    if (current.listQuery != state.listQuery || current.showInactive != state.showInactive) {
                        current.copy(loadingMore = false)
                    } else {
                        val seen = current.contacts.mapTo(HashSet()) { c -> c.id }
                        current.copy(
                            loadingMore = false,
                            contacts = current.contacts + result.data.first.filterNot { c -> c.id in seen },
                            total = result.data.second,
                            page = next,
                        )
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(loadingMore = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openCreate() {
        _uiState.update {
            it.copy(
                formOpen = true,
                editingContactId = null,
                form = ContactFormInput(),
                error = null,
            )
        }
    }

    fun openEdit(contactId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            when (val result = contactsRepository.getCustomer(contactId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        actionLoading = false,
                        formOpen = true,
                        editingContactId = contactId,
                        form = result.data.toFormInput(),
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(actionLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    /** Abre el panel «Historial» (no aplica al cliente genérico «clientes varios»). */
    fun openHistory(contactId: Int) {
        val contact = _uiState.value.contacts.firstOrNull { it.id == contactId } ?: return
        if (PurchaseHistoryRules.isGenericClient(contact.docNumber, contact.businessName)) return
        _uiState.update { it.copy(history = HistorialUiState(contactId, contact.displayName)) }
        loadHistory(contactId, page = 1)
    }

    fun retryHistory() {
        val h = _uiState.value.history ?: return
        _uiState.update { it.copy(history = h.copy(loading = true, error = null)) }
        loadHistory(h.contactId, page = 1)
    }

    fun loadMoreHistory() {
        val h = _uiState.value.history ?: return
        val page = h.page ?: return
        if (h.loadingMore || !page.hasMore) return
        _uiState.update { it.copy(history = h.copy(loadingMore = true, error = null)) }
        loadHistory(h.contactId, page = page.page + 1)
    }

    fun dismissHistory() {
        _uiState.update { it.copy(history = null) }
    }

    private fun loadHistory(contactId: Int, page: Int) {
        viewModelScope.launch {
            val result = contactsRepository.purchaseHistory(contactId, page, PurchaseHistoryRules.PAGE_SIZE)
            _uiState.update { state ->
                val h = state.history
                if (h == null || h.contactId != contactId) return@update state // se cerró o cambió de cliente
                when (result) {
                    is AppResult.Success -> state.copy(
                        history = h.copy(
                            loading = false,
                            loadingMore = false,
                            error = null,
                            page = h.page?.takeIf { page > 1 }?.let { PurchaseHistoryRules.append(it, result.data) } ?: result.data,
                        ),
                    )
                    is AppResult.Error -> state.copy(history = h.copy(loading = false, loadingMore = false, error = result.message))
                    AppResult.Loading -> state
                }
            }
        }
    }

    fun dismissForm() {
        _uiState.update { it.copy(formOpen = false, editingContactId = null) }
    }

    fun updateForm(transform: (ContactFormInput) -> ContactFormInput) {
        _uiState.update { it.copy(form = transform(it.form)) }
    }

    fun consultDocument() {
        val state = _uiState.value
        val form = state.form
        if (!ContactDocType.supportsConsulta(form.docType.code)) {
            _uiState.update { it.copy(error = "Consulta disponible solo para ${LabelKey.NATIONAL_ID.text} o ${LabelKey.TAX_ID.text}") }
            return
        }
        val num = sanitizeDocNumber(form.docType, form.docNumber)
        val tenantRuc = state.tenantRuc.filter { it.isDigit() }
        ContactDocType.consultaError(form.docType, num, tenantRuc)?.let { msg ->
            _uiState.update { it.copy(error = msg) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(consulting = true, error = null) }
            when (form.docType) {
                ContactDocType.RUC, ContactDocType.EC_RUC -> when (
                    val result = contactsRepository.consultRuc(tenantRuc, num)
                ) {
                    is AppResult.Success -> {
                        val data = result.data
                        val razonSocial = data.razonSocial
                        if (!data.success || razonSocial.isNullOrBlank()) {
                            _uiState.update {
                                it.copy(consulting = false, error = "No se encontró el ${LabelKey.TAX_ID.text}")
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    consulting = false,
                                    form = it.form.copy(
                                        docNumber = num,
                                        businessName = razonSocial,
                                        address = data.direccion.orEmpty(),
                                        ubigeo = data.ubigeo?.takeIf { u -> u.length >= 6 }.orEmpty(),
                                    ),
                                    snackMessage = data.estadoWarning ?: "Datos obtenidos correctamente",
                                )
                            }
                        }
                    }
                    is AppResult.Error -> _uiState.update {
                        it.copy(consulting = false, error = result.message)
                    }
                    AppResult.Loading -> Unit
                }
                ContactDocType.DNI, ContactDocType.EC_CEDULA -> when (
                    val result = contactsRepository.consultDni(tenantRuc, num)
                ) {
                    is AppResult.Success -> {
                        val data = result.data
                        val nombreCompleto = data.nombreCompleto
                        if (!data.success || nombreCompleto.isNullOrBlank()) {
                            _uiState.update {
                                it.copy(consulting = false, error = if (form.docType == ContactDocType.EC_CEDULA) "No se encontró la cédula: escribe el nombre a mano" else "No se encontró el ${LabelKey.NATIONAL_ID.text}")
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    consulting = false,
                                    form = it.form.copy(
                                        docNumber = num,
                                        businessName = nombreCompleto,
                                        address = data.direccion?.takeIf { d -> d.isNotBlank() } ?: it.form.address,
                                    ),
                                    snackMessage = "Datos obtenidos correctamente",
                                )
                            }
                        }
                    }
                    is AppResult.Error -> _uiState.update {
                        it.copy(consulting = false, error = result.message)
                    }
                    AppResult.Loading -> Unit
                }
                else -> _uiState.update { it.copy(consulting = false) }
            }
        }
    }

    fun saveContact() {
        val state = _uiState.value
        val form = state.form
        if (form.businessName.trim().isEmpty() || form.docNumber.trim().isEmpty()) {
            _uiState.update { it.copy(error = "Nombre y documento son obligatorios") }
            return
        }
        ecRucConfirm.warningFor(form)?.let { warning ->
            _uiState.update { it.copy(error = warning) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, error = null) }
            val normalized = form.copy(
                docNumber = sanitizeDocNumber(form.docType, form.docNumber),
            )
            val result = if (state.editingContactId == null) {
                contactsRepository.createCustomer(normalized)
            } else {
                contactsRepository.updateCustomer(state.editingContactId, normalized)
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            actionLoading = false,
                            formOpen = false,
                            editingContactId = null,
                            snackMessage = if (state.editingContactId == null) {
                                "Cliente creado"
                            } else {
                                "Cliente actualizado"
                            },
                        )
                    }
                    refresh()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(actionLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun requestDelete(contactId: Int) {
        _uiState.update { it.copy(deleteContactId = contactId) }
    }

    fun dismissDelete() {
        _uiState.update { it.copy(deleteContactId = null) }
    }

    fun confirmDelete() {
        val contactId = _uiState.value.deleteContactId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true, deleteContactId = null) }
            when (val result = contactsRepository.deleteCustomer(contactId)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(actionLoading = false, snackMessage = "Cliente eliminado")
                    }
                    refresh()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(actionLoading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun toggleActive(contactId: Int) {
        viewModelScope.launch {
            when (val result = contactsRepository.toggleCustomer(contactId)) {
                is AppResult.Success -> refresh()
                is AppResult.Error -> _uiState.update { it.copy(error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun consumeSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }
}
