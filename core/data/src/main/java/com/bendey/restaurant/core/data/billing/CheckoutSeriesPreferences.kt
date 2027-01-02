package com.bendey.restaurant.core.data.billing

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bendey.restaurant.core.domain.billing.CheckoutMeta
import com.bendey.restaurant.core.domain.billing.preferSeries
import com.bendey.restaurant.core.domain.billing.seriesForDocType
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.session.UserSessionStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.checkoutDataStore: DataStore<Preferences> by preferencesDataStore(name = "bendey_checkout_prefs")

/**
 * Con qué serie cobra ESTE equipo cuando la sucursal tiene dos del mismo comprobante (p. ej. dos
 * cajas). Así no hay que elegirla en cada venta. Se guarda por restaurante.
 */
@Singleton
class CheckoutSeriesPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: UserSessionStore,
) {
    private val dataStore = context.checkoutDataStore

    private suspend fun key(): Preferences.Key<Set<String>> =
        stringSetPreferencesKey("series_${sessionStore.tenantFlow.first()?.slug.orEmpty()}")

    suspend fun applyTo(result: AppResult<CheckoutMeta>): AppResult<CheckoutMeta> {
        if (result !is AppResult.Success) return result
        val ids = dataStore.data.first()[key()].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        return AppResult.Success(result.data.copy(series = preferSeries(result.data.series, ids)))
    }

    /** Solo guarda cuando había para elegir; con una serie por comprobante no hay nada que recordar. */
    suspend fun remember(meta: CheckoutMeta?, seriesId: Int, docType: String) {
        val sameType = seriesForDocType(meta?.series.orEmpty(), docType).map { it.id.toString() }
        if (sameType.size < 2) return
        val k = key()
        dataStore.edit { it[k] = it[k].orEmpty() - sameType.toSet() + seriesId.toString() }
    }
}
