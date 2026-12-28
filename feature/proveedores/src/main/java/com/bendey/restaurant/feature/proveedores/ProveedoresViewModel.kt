package com.bendey.restaurant.feature.proveedores

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.domain.contacts.ContactDocType
import com.bendey.restaurant.core.domain.contacts.ContactFormInput
import com.bendey.restaurant.core.domain.contacts.ContactsRepository
import com.bendey.restaurant.core.domain.contacts.CustomerContact
import com.bendey.restaurant.core.domain.contacts.EcRucConfirm
import com.bendey.restaurant.core.domain.contacts.sanitizeDocNumber
import com.bendey.restaurant.core.domain.contacts.toFormInput
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.session.UserSessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** type fijo en 'supplier' — mismo modelo Contact que Clientes, ver ContactsRepository. */
private const val CONTACT_TYPE = "supplier"

data class ProveedoresUiState(
    val loading: Boolean = false,
    val actionLoading: Boolean = false,
    val consulting: Boolean = false,
    val contacts: List<CustomerContact> = emptyList(),
    val searchQuery: String = "",
    val showInactive: Boolean = false,
    val tenantRuc: String = "",
    val formOpen: Boolean = false,
    val editingContactId: Int? = null,
    val form: ContactFormInput = ContactFormInput(docType = ContactDocType.defaultForSupplier()),
    val deleteContactId: Int? = null,
    val error: String? = null,
    val snackMessage: String? = null,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class ProveedoresViewModel @Inject constructor(
    private val contactsRepository: ContactsRepository,
    private val sessionStore: UserSessionStore,
) : ViewModel() {

    private val ecRucConfirm = EcRucConfirm()
    private val _uiState = MutableStateFlow(ProveedoresUiState())
    val uiState: StateFlow<ProveedoresUiState> = _uiState.asStateFlow()

    private val searchFlow = MutableStateFlow("")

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

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            when (
                val result = contactsRepository.listCustomers(
                    query = _uiState.value.searchQuery,
                    includeInactive = _uiState.value.showInactive,
                    type = CONTACT_TYPE,
                )
            ) {
                is AppResult.Success -> _uiState.update {
                    it.copy(loading = false, contacts = result.data)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(loading = false, error = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openCreate() {
        _uiState.update {
            it.copy(
                formOpen = true,
                editingContactId = null,
                form = ContactFormInput(docType = ContactDocType.defaultForSupplier()),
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
            _uiState.update { it.copy(error = "${LabelKey.BUSINESS_NAME.text} y documento son obligatorios") }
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
                contactsRepository.createCustomer(normalized, type = CONTACT_TYPE)
            } else {
                contactsRepository.updateCustomer(state.editingContactId, normalized, type = CONTACT_TYPE)
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            actionLoading = false,
                            formOpen = false,
                            editingContactId = null,
                            snackMessage = if (state.editingContactId == null) {
                                "Proveedor creado"
                            } else {
                                "Proveedor actualizado"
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
                        it.copy(actionLoading = false, snackMessage = "Proveedor eliminado")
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
