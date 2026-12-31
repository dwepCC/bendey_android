package com.bendey.restaurant.core.data.repository

import com.bendey.restaurant.core.domain.announcements.Announcement
import com.bendey.restaurant.core.domain.announcements.AnnouncementsRepository
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.network.api.AnnouncementsApi
import com.bendey.restaurant.core.network.client.TenantRetrofitProvider
import com.bendey.restaurant.core.network.error.apiCall
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnnouncementsRepositoryImpl @Inject constructor(
    private val tenantRetrofitProvider: TenantRetrofitProvider,
) : AnnouncementsRepository {

    private val api: AnnouncementsApi
        get() = tenantRetrofitProvider.create()

    override suspend fun list(): AppResult<List<Announcement>> = apiCall {
        api.list().data.orEmpty().map {
            Announcement(it.id, it.kind, it.title, it.summary, it.document, it.buttonLabel, it.buttonUrl, it.date, it.read, it.popup)
        }
    }

    /** Si falla no se avisa: el aviso queda «sin ver» en el servidor y volverá a salir otro día. */
    override suspend fun markRead(id: Long) {
        apiCall { api.markRead(id) }
    }
}
