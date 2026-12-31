package com.bendey.restaurant.core.domain.announcements

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class AnnouncementsTest {
    private fun a(id: Long, popup: Boolean) = Announcement(id, "news", "", "", "", "", "", "", !popup, popup)

    @Test
    fun `abre el mas nuevo sin ver y no repite el que ya se cerro`() {
        val list = listOf(a(3, false), a(2, true), a(1, true))
        assertEquals(2L, nextPopup(list, emptySet())?.id)
        assertEquals(1L, nextPopup(list, setOf(2))?.id)
        assertNull(nextPopup(list, setOf(1, 2)))
    }
}
