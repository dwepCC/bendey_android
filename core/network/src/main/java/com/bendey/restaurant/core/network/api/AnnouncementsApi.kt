package com.bendey.restaurant.core.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface AnnouncementsApi {
    @GET("/api/announcements")
    suspend fun list(@Query("app") app: String = "resto"): AnnouncementsResponseDto

    @POST("/api/announcements/{id}/read")
    suspend fun markRead(@Path("id") id: Long, @Query("app") app: String = "resto"): AnnouncementReadDto
}

@Serializable
data class AnnouncementsResponseDto(val data: List<AnnouncementDto>? = null)

@Serializable
data class AnnouncementDto(
    val id: Long,
    val kind: String = "",
    val title: String = "",
    val summary: String = "",
    val document: String = "",
    @SerialName("button_label") val buttonLabel: String = "",
    @SerialName("button_url") val buttonUrl: String = "",
    val date: String = "",
    val read: Boolean = false,
    val popup: Boolean = false,
)

@Serializable
data class AnnouncementReadDto(val success: Boolean = false)
