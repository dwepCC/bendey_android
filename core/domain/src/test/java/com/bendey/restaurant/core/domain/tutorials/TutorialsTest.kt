package com.bendey.restaurant.core.domain.tutorials

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialsTest {
    private fun v(title: String, group: String) = Tutorial(title, title, "", group, 65)
    private val list = listOf(v("Cierra tu caja", "Caja"), v("Pedidos para llevar", "Pedidos"), v("Anula una venta", "Caja"))

    @Test
    fun `agrupa en el orden recibido`() {
        assertEquals(listOf("Caja" to 2, "Pedidos" to 1), groupTutorials(list, "").map { it.key to it.value.size })
    }

    @Test
    fun `busca sin importar tildes ni mayusculas`() {
        assertEquals(listOf("Cierra tu caja"), groupTutorials(list, "CIÉRRA caja").values.flatten().map { it.title })
        assertTrue(groupTutorials(list, "zzz").isEmpty())
        assertEquals("1:05", list[0].duration)
    }

    @Test
    fun `sigue por la primera clase sin ver y cuenta el avance`() {
        assertEquals("Pedidos para llevar", nextLesson(list, setOf("Cierra tu caja"))?.title)
        assertEquals("Cierra tu caja", nextLesson(list, list.map { it.youtubeId }.toSet())?.title)
        val caja = coursesOf(list).first()
        assertEquals(1, caja.seenCount(setOf("Anula una venta", "otro")))
        assertEquals(3, caja.minutes)
    }
}
