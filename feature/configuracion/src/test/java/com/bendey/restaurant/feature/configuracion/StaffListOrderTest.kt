package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.domain.catalog.RestaurantStaffManagementRow
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ajustes > Personal: el equipo del restaurante primero, los demás usuarios al final. */
class StaffListOrderTest {

    private fun row(id: Int, name: String, type: String, active: Boolean = true) = RestaurantStaffManagementRow(
        userId = id, name = name, email = "$id@x.test", active = active, staffId = null, employeeType = type,
        displayName = name, staffCode = "", hasPin = false, staffActive = active, profileComplete = true,
        branchIds = emptyList(), branchNames = emptyList(),
    )

    @Test fun equipoActivoPrimeroLuegoInactivosYAlFinalSinAcceso() {
        val rows = listOf(
            row(1, "E2E Vendedor", "", active = false),
            row(2, "Rolando", "mozo"),
            row(3, "Ana", "cajero", active = false),
            row(4, "Fidel", "mozo"),
            row(5, "Contador", ""),
        )
        assertEquals(listOf(4, 2, 3, 5, 1), sortStaffForSettings(rows).map { it.userId })
    }

    @Test fun conteo() {
        val rows = listOf(row(1, "a", "mozo"), row(2, "b", ""), row(3, "c", "cocina"))
        assertEquals("3 usuarios · 2 con acceso al restaurante", staffCountLabel(rows))
        assertEquals("1 usuario · 1 con acceso al restaurante", staffCountLabel(rows.take(1)))
    }
}
