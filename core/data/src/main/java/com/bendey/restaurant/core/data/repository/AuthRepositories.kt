package com.bendey.restaurant.core.data.repository

import com.bendey.restaurant.core.data.mapper.toDomain
import com.bendey.restaurant.core.data.cache.OperationalDataCache
import com.bendey.restaurant.core.data.session.SessionManager
import com.bendey.restaurant.core.domain.auth.AuthRepository
import com.bendey.restaurant.core.domain.auth.InitialAdminPinHolder
import com.bendey.restaurant.core.domain.auth.RestaurantRegistrationInput
import com.bendey.restaurant.core.domain.auth.RestaurantRegistrationResult
import com.bendey.restaurant.core.domain.auth.RucValidation
import com.bendey.restaurant.core.domain.auth.registrationRucLength
import com.bendey.restaurant.core.domain.auth.TenantRepository
import com.bendey.restaurant.core.network.dto.PublicRegisterRequestDto
import com.bendey.restaurant.core.network.dto.ValidateRucRequestDto
import com.bendey.restaurant.core.domain.model.PinStation
import com.bendey.restaurant.core.domain.model.TenantBinding
import com.bendey.restaurant.core.domain.model.UserSession
import com.bendey.restaurant.core.network.api.AuthApi
import com.bendey.restaurant.core.network.api.PublicApi
import com.bendey.restaurant.core.network.client.TenantRetrofitProvider
import com.bendey.restaurant.core.network.dto.EmailLoginRequestDto
import com.bendey.restaurant.core.network.dto.PinLoginRequestDto
import com.bendey.restaurant.core.network.error.ErrorFlow
import com.bendey.restaurant.core.network.error.NetworkErrorMapper
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TenantRepositoryImpl @Inject constructor(
    private val publicApi: PublicApi,
    private val sessionManager: SessionManager,
    private val tenantRetrofitProvider: TenantRetrofitProvider,
    private val operationalDataCache: OperationalDataCache,
) : TenantRepository {

    override suspend fun resolveTenantByRuc(ruc: String): Result<TenantBinding> = runCatching {
        val normalized = ruc.replace(Regex("\\D"), "").trim()
        require(normalized.length >= 8) { "Ingresa un RUC válido" }
        val dto = publicApi.getTenantByRuc(normalized)
        val binding = dto.toDomain(normalized)
        require(binding.slug.isNotBlank()) { "Tenant no encontrado" }
        require(binding.apiUrl.isNotBlank()) { "URL de API no disponible para este tenant" }
        binding.copy(apiUrl = normalizeApiUrl(binding.apiUrl))
    }.recoverCatching { error ->
        throw NetworkErrorMapper.map(error)
    }

    override suspend fun bindTenant(binding: TenantBinding) {
        sessionManager.bindTenant(binding)
        tenantRetrofitProvider.invalidate()
    }

    override suspend fun supportContact(): Result<com.bendey.restaurant.core.domain.subscription.SupportContact> = runCatching {
        val dto = publicApi.getSupport()
        com.bendey.restaurant.core.domain.subscription.SupportContact(dto.whatsapp, dto.email, dto.phone)
    }

    override suspend fun validateRuc(ruc: String, country: String): Result<RucValidation> = runCatching {
        val normalized = ruc.replace(Regex("\\D"), "").trim()
        val length = registrationRucLength(country)
        require(normalized.length == length) { "El RUC debe tener $length dígitos" }
        val dto = publicApi.validateRuc(ValidateRucRequestDto(ruc = normalized, country = country))
        // Ecuador no tiene consulta externa: la razón social viene vacía y la escribe quien se registra.
        if (country != "EC") {
            require(dto.success) { "RUC no encontrado en SUNAT" }
            require(dto.razonSocial.isNotBlank()) { "No se obtuvo la razón social del RUC" }
        }
        RucValidation(
            ruc = dto.ruc.ifBlank { normalized },
            razonSocial = dto.razonSocial,
            direccion = dto.direccion,
            ubigeo = dto.ubigeo,
            warning = dto.warning,
        )
    }.recoverCatching { error ->
        throw NetworkErrorMapper.map(error)
    }

    override suspend fun registerRestaurant(
        input: RestaurantRegistrationInput,
    ): Result<RestaurantRegistrationResult> = runCatching {
        val normalizedRuc = input.ruc.replace(Regex("\\D"), "").trim()
        val rucLength = registrationRucLength(input.country)
        require(normalizedRuc.length == rucLength) { "El RUC debe tener $rucLength dígitos" }
        val response = publicApi.registerTenant(
            PublicRegisterRequestDto(
                name = input.name.trim(),
                razonSocial = input.razonSocial.trim(),
                ruc = normalizedRuc,
                email = input.email.trim(),
                phone = input.phone.trim(),
                address = input.address.trim(),
                ubigeo = input.ubigeo.trim(),
                password = input.password,
                rubro = RESTAURANT_RUBRO,
                country = input.country,
            ),
        )
        // El PIN inicial solo se guarda en memoria (holder de vida corta) para la pantalla de éxito.
        InitialAdminPinHolder.stash(response.initialPin)
        val binding = resolveTenantByRuc(normalizedRuc).getOrThrow()
        operationalDataCache.clearAll()
        sessionManager.clearUserSession()
        tenantRetrofitProvider.invalidate()
        bindTenant(binding)
        RestaurantRegistrationResult(name = response.name.ifBlank { binding.name })
    }.recoverCatching { error ->
        throw NetworkErrorMapper.map(error)
    }

    override suspend fun clearTenant() {
        operationalDataCache.clearAll()
        sessionManager.clearTenant()
        tenantRetrofitProvider.invalidate()
    }

    private fun normalizeApiUrl(url: String): String {
        var base = url.trim().trimEnd('/')
        if (base.endsWith("/api")) base = base.removeSuffix("/api")
        return base
    }

    private companion object {
        const val RESTAURANT_RUBRO = "gastronomico"
    }
}

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
    private val sessionManager: SessionManager,
    private val operationalDataCache: OperationalDataCache,
) : AuthRepository {

    override suspend fun loginWithEmail(email: String, password: String): Result<UserSession> = runCatching {
        operationalDataCache.clearAll()
        tenantRetrofitProvider.invalidate()
        sessionManager.clearUserSession()
        val tenant = sessionManager.getTenant()
            ?: error("Vincule el RUC antes de iniciar sesión")
        val api = tenantRetrofitProvider.create<AuthApi>()
        val response = api.login(
            EmailLoginRequestDto(
                email = email.trim(),
                password = password,
                slug = tenant.slug,
            ),
        )
        val session = response.toDomain()
        sessionManager.applyUserSession(session)
        sessionManager.setMustChangePassword(response.mustChangePassword == true)
        val enriched = enrichSession(session)
        if (enriched != session) {
            sessionManager.updateCurrentUserSession(enriched)
        }
        enriched
    }.recoverCatching { throw NetworkErrorMapper.map(it, ErrorFlow.LOGIN_EMAIL) }

    override suspend fun changeTempPassword(current: String, newPassword: String): Result<Unit> = runCatching {
        // Mismo endpoint que Perfil (ProfileApi): /api/profile/me/password.
        val api = tenantRetrofitProvider.create<com.bendey.restaurant.core.network.api.ProfileApi>()
        api.changeMyPassword(
            com.bendey.restaurant.core.network.dto.ChangePasswordRequestDto(
                currentPassword = current.trim(),
                newPassword = newPassword.trim(),
            ),
        )
        sessionManager.setMustChangePassword(false)
        Unit
    }.recoverCatching { throw NetworkErrorMapper.map(it) }

    override suspend fun loginWithPin(pin: String, station: PinStation): Result<UserSession> = runCatching {
        operationalDataCache.clearAll()
        tenantRetrofitProvider.invalidate()
        sessionManager.clearUserSession()
        require(pin.length >= 4) { "Ingresa al menos 4 dígitos" }
        val api = tenantRetrofitProvider.create<AuthApi>()
        val response = api.pinLogin(
            PinLoginRequestDto(pin = pin, station = station.routeKey),
        )
        val session = response.toDomain()
        sessionManager.applyUserSession(session)
        val enriched = enrichSession(session)
        if (enriched != session) {
            sessionManager.updateCurrentUserSession(enriched)
        }
        enriched
    }.recoverCatching { throw NetworkErrorMapper.map(it, ErrorFlow.LOGIN_PIN) }

    override suspend fun refreshRestaurantPermissions(): Result<UserSession> = runCatching {
        val session = sessionManager.getUserSession() ?: error("Sin sesión activa")
        // Si el servidor rechaza el refresco (p. ej. 401 con el token vencido) el error sube y NO se
        // escribe nada: antes se tragaba, se volvía a guardar la sesión con applyUserSession y eso
        // resucitaba la sesión que la red acababa de cerrar, en bucle (ver SessionRefreshPolicy).
        val enriched = fetchEnrichedSession(session)
        sessionManager.updateCurrentUserSession(enriched)
        enriched
    }.recoverCatching { throw NetworkErrorMapper.map(it) }

    /** Tras un login: si el refresco de permisos falla, se sigue con lo que trajo el login. */
    private suspend fun enrichSession(session: UserSession): UserSession =
        try {
            fetchEnrichedSession(session)
        } catch (_: Exception) {
            session
        }

    /** Refresca permisos restaurante (paridad Capacitor `getSessionPermissions`). Lanza si falla. */
    private suspend fun fetchEnrichedSession(session: UserSession): UserSession {
        val api = tenantRetrofitProvider.create<AuthApi>()
        val dto = api.getSessionPermissions()
        val perms = dto.permissions.orEmpty()
        return session.copy(
            restaurantPermissions = perms.ifEmpty { session.restaurantPermissions },
            user = session.user.copy(
                employeeType = dto.employeeType?.takeIf { it.isNotBlank() } ?: session.user.employeeType,
                staffId = dto.staffId ?: session.user.staffId,
                // claims.AuthMethod viene del JWT vivo: "" en login completo, "pin" en PIN.
                authMethod = dto.authMethod ?: session.user.authMethod,
            ),
        )
    }

    override suspend fun logout() {
        operationalDataCache.clearAll()
        sessionManager.clearUserSession()
        tenantRetrofitProvider.invalidate()
    }
}
