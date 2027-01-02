package com.bendey.restaurant.core.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

@Serializable
data class ReceiptLinkDto(val url: String, @SerialName("expires_at") val expiresAt: String? = null)

/** Enlace público al PDF de una venta. El servidor lo conserva 90 días. */
interface ReceiptLinkApi {
    @Multipart
    @POST("/api/sales/{saleId}/share-link")
    suspend fun create(
        @Path("saleId") saleId: Int,
        @Part file: MultipartBody.Part,
        @Part("format") format: RequestBody,
    ): ReceiptLinkDto
}
