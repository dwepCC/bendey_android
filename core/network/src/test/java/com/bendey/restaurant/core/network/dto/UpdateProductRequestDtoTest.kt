package com.bendey.restaurant.core.network.dto

import com.bendey.restaurant.core.network.serialization.ApiJson
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** El servidor conserva lo que no viaja: quitar la categoría exige enviar un null explícito. */
class UpdateProductRequestDtoTest {
    private fun json(dto: UpdateProductRequestDto) = ApiJson.encodeToString(UpdateProductRequestDto.serializer(), dto)

    @Test
    fun clearingSendsAnExplicitNull() {
        val body = json(UpdateProductRequestDto(categoryId = idOrCleared(null), preparationAreaId = idOrCleared(7)))
        assertTrue(body, body.contains("\"category_id\":null"))
        assertTrue(body, body.contains("\"preparation_area_id\":7"))
        assertEquals(JsonNull, idOrCleared(null))
    }

    @Test
    fun whatIsNotSetDoesNotTravel() = assertFalse(json(UpdateProductRequestDto(name = "X")).contains("category_id"))
}
