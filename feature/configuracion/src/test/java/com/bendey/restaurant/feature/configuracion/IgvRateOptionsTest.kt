package com.bendey.restaurant.feature.configuracion

import org.junit.Assert.assertEquals
import org.junit.Test

class IgvRateOptionsTest {
    @Test
    fun `ofrece 18 y 15 y conserva la tasa que ya tiene el negocio`() {
        assertEquals(listOf("18", "15"), igvRateOptions(18.0))
        assertEquals(listOf("18", "15"), igvRateOptions(15.0))
        assertEquals(listOf("18", "15", "10.5"), igvRateOptions(10.5))
        assertEquals(listOf("18", "15"), igvRateOptions(null))
        assertEquals("15", normalizeIgvRateOption(15.0))
        assertEquals("18", normalizeIgvRateOption(0.0))
    }
}
