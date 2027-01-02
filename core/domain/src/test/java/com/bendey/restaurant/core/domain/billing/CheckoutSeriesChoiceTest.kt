package com.bendey.restaurant.core.domain.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CheckoutSeriesChoiceTest {

    private fun serie(id: Int, docType: String, series: String) = DocumentSeries(
        id = id, branchId = 1, docType = docType, series = series, category = "venta", sunatCode = null, active = true,
    )

    private val note = serie(1, "NOTA DE VENTA", "NV001")
    private val receipt = serie(2, "BOLETA", "B001")
    private val receipt2 = serie(3, "BOLETA", "B002")
    private val all = listOf(note, receipt, receipt2)

    @Test
    fun `al reabrir, el tipo sale de la serie que ya estaba elegida`() {
        assertEquals("BOLETA", openingSeries(all, currentId = 2, default = note)?.docType)
    }

    @Test
    fun `sin serie elegida, o si ya no existe, usa la de siempre`() {
        assertEquals(note, openingSeries(all, currentId = null, default = note))
        assertEquals(note, openingSeries(all, currentId = 99, default = note))
        assertNull(openingSeries(emptyList(), currentId = 2, default = null))
    }

    @Test
    fun `la ultima serie usada va primero dentro de su tipo`() {
        val sorted = preferSeries(all, setOf(3))
        assertEquals(listOf(1, 3, 2), sorted.map { it.id })
        assertEquals(3, firstSeriesForDocTypeKey(sorted, "boleta")?.id)
        assertEquals(all, preferSeries(all, emptySet()))
    }
}
