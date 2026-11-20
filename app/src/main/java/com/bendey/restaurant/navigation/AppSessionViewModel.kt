package com.bendey.restaurant.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.data.auth.RegistrationCoordinator
import com.bendey.restaurant.core.data.cache.CatalogVersionWatcher
import com.bendey.restaurant.core.data.cache.OperationalDataPreloader
import com.bendey.restaurant.core.realtime.connection.AppForeground
import com.bendey.restaurant.core.realtime.StaffOrderAlertsCoordinator
import com.bendey.restaurant.core.domain.auth.AuthRepository
import com.bendey.restaurant.core.domain.session.UserSessionStore
import com.bendey.restaurant.core.ui.permission.PermissionContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppSessionViewModel @Inject constructor(
    private val sessionStore: UserSessionStore,
    private val authRepository: AuthRepository,
    operationalDataPreloader: OperationalDataPreloader,
    private val staffOrderAlertsCoordinator: StaffOrderAlertsCoordinator,
    registrationCoordinator: RegistrationCoordinator,
    catalogVersionWatcher: CatalogVersionWatcher,
    appForeground: AppForeground,
) : ViewModel() {

    /** Creando el restaurante: la raíz de navegación no debe cambiar a mitad de camino. */
    val registrationInFlight: StateFlow<Boolean> = registrationCoordinator.state
        .map { it.inFlight }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** null = hidratando DataStore (evita flash de pantalla RUC). */
    val isTenantBound: StateFlow<Boolean?> = sessionStore.isTenantBoundFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val isAuthenticated: StateFlow<Boolean?> = sessionStore.isAuthenticatedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val permissionContext: StateFlow<PermissionContext?> = sessionStore.userSessionFlow
        .map { session ->
            session?.let {
                PermissionContext(
                    permissions = it.restaurantPermissions,
                    employeeType = it.user.employeeType,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Cambia en cada login — fuerza ruta inicial correcta al entrar al shell principal. */
    val sessionKey: StateFlow<String?> = sessionStore.userSessionFlow
        .map { it?.token }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            operationalDataPreloader.preloadActiveBranch()
        }
        staffOrderAlertsCoordinator.start(viewModelScope)
        // R10.5: invalida la cache de cobro si el catalogo cambia en otro equipo o la app estuvo mucho tiempo fuera.
        catalogVersionWatcher.start(viewModelScope, appForeground.enPantalla, sessionStore.isAuthenticatedFlow)
        viewModelScope.launch {
            sessionStore.userSessionFlow
                .distinctUntilChanged { old, new -> old?.token == new?.token }
                .collect { session ->
                    if (session != null) {
                        runCatching { authRepository.refreshRestaurantPermissions() }
                    }
                }
        }
    }

    /** Entró con la clave temporal del panel de vendedores: se bloquea la app hasta cambiarla. */
    val mustChangePassword: StateFlow<Boolean> =
        combine(sessionStore.isAuthenticatedFlow, sessionStore.mustChangePasswordFlow) { auth, must -> auth && must }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    data class PasswordChangeUi(val saving: Boolean = false, val error: String? = null)

    private val _passwordChange = MutableStateFlow(PasswordChangeUi())
    val passwordChange: StateFlow<PasswordChangeUi> = _passwordChange.asStateFlow()

    fun submitPasswordChange(current: String, newPassword: String, confirm: String) {
        val error = when {
            current.isBlank() || newPassword.isBlank() -> "Ingresa la clave temporal y la nueva"
            newPassword.trim().length < 8 -> "La nueva clave debe tener mínimo 8 caracteres"
            newPassword.trim() != confirm.trim() -> "La confirmación no coincide"
            newPassword.trim() == current.trim() -> "La nueva clave debe ser distinta de la temporal"
            else -> null
        }
        if (error != null) {
            _passwordChange.value = PasswordChangeUi(error = error)
            return
        }
        _passwordChange.value = PasswordChangeUi(saving = true)
        viewModelScope.launch {
            authRepository.changeTempPassword(current, newPassword)
                .onSuccess { _passwordChange.value = PasswordChangeUi() }
                .onFailure {
                    _passwordChange.value = PasswordChangeUi(error = it.message ?: "No se pudo cambiar la clave")
                }
        }
    }

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onComplete()
        }
    }
}
