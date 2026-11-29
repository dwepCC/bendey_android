package com.bendey.restaurant.core.data.repository

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoidedComandaMapperTest {

    private fun parse(s: String) = Json.parseToJsonElement(s).jsonObject.toVoidedComanda()

    @Test
    fun `lee la linea anulada del backend y guarda el json para la PC`() {
        val v = parse(
            """{"id":3,"order_id":2,"session_id":1,"product_name":"Lomo saltado","preparation_area":"cocina",
               "quantity":1,"notes":"sin cebolla","modifiers_json":"","combo_snapshot_json":"","printed":true,
               "cancel_reason":"Cliente cancelo"}""",
        )!!
        assertEquals(3, v.id)
        assertEquals(2, v.orderId)
        assertEquals(1, v.sessionId)
        assertEquals(1.0, v.quantity, 0.0)
        assertEquals("cocina", v.preparationArea)
        assertEquals("sin cebolla", v.notes)
        assertNull(v.modifiersJson)
        assertTrue(v.printed)
        assertTrue(v.rawJson.contains("\"product_name\":\"Lomo saltado\""))
    }

    @Test
    fun `sin id no hay linea anulada`() {
        assertNull(parse("""{"product_name":"x"}"""))
    }
}
