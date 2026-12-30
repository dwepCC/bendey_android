package com.bendey.restaurant.core.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.tutorials.Tutorial
import com.bendey.restaurant.core.domain.tutorials.TutorialsRepository
import com.bendey.restaurant.core.network.api.TutorialsApi
import com.bendey.restaurant.core.network.client.TenantRetrofitProvider
import com.bendey.restaurant.core.network.error.apiCall
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.tutorialsDataStore: DataStore<Preferences> by preferencesDataStore(name = "bendey_tutorials_prefs")
private val SEEN = stringSetPreferencesKey("seen")

@Singleton
class TutorialsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tenantRetrofitProvider: TenantRetrofitProvider,
) : TutorialsRepository {

    private val api: TutorialsApi
        get() = tenantRetrofitProvider.create()

    override val seen: Flow<Set<String>> = context.tutorialsDataStore.data.map { it[SEEN].orEmpty() }

    override suspend fun setSeen(youtubeId: String, value: Boolean) {
        context.tutorialsDataStore.edit { p ->
            val now = p[SEEN].orEmpty()
            p[SEEN] = if (value) now + youtubeId else now - youtubeId
        }
    }

    override suspend fun list(): AppResult<List<Tutorial>> = apiCall {
        api.list().data.map { Tutorial(it.youtubeId, it.title, it.description, it.group, it.seconds) }
    }
}
