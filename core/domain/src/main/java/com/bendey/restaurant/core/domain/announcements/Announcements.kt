package com.bendey.restaurant.core.domain.announcements

import com.bendey.restaurant.core.domain.model.AppResult

data class Announcement(
    val id: Long,
    val kind: String,
    val title: String,
    val summary: String,
    /** Página completa ya armada por el servidor: se muestra sin JavaScript. */
    val document: String,
    val buttonLabel: String,
    val buttonUrl: String,
    val date: String,
    val read: Boolean,
    /** Vigente y sin ver: se abre solo. */
    val popup: Boolean,
) {
    val isParty: Boolean get() = kind == "party"
}

interface AnnouncementsRepository {
    suspend fun list(): AppResult<List<Announcement>>
    suspend fun markRead(id: Long)
}

/** El aviso que toca abrir solo: el más nuevo sin ver. [closed] son los que ya cerró en este equipo. */
fun nextPopup(list: List<Announcement>, closed: Set<Long>): Announcement? =
    list.firstOrNull { it.popup && it.id !in closed }
