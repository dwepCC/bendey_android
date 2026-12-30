package com.bendey.restaurant.core.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

interface TutorialsApi {
    @GET("/api/tutorials")
    suspend fun list(@Query("app") app: String = "resto"): TutorialsResponseDto
}

@Serializable
data class TutorialsResponseDto(val data: List<TutorialDto> = emptyList())

@Serializable
data class TutorialDto(
    @SerialName("youtube_id") val youtubeId: String,
    val title: String = "",
    val description: String = "",
    val group: String = "",
    val seconds: Int = 0,
)
