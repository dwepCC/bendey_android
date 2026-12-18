package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.domain.catalog.RestaurantStaffManagementRow

/*
 * Orden de Ajustes > Personal. Un negocio puede tener muchos usuarios del ERP sin rol en el
 * restaurante («Sin acceso restaurante») o inactivos; mezclados con el equipo, había que buscar al
 * mozo entre ellos. Primero quien trabaja en el restaurante, al final el resto; por nombre dentro.
 */

/** Tiene un rol en el restaurante (mozo, cajero, cocina…). Misma regla que el escritorio. */
internal fun RestaurantStaffManagementRow.hasRestaurantAccess(): Boolean = employeeType.isNotBlank()

internal fun sortStaffForSettings(rows: List<RestaurantStaffManagementRow>): List<RestaurantStaffManagementRow> =
    rows.sortedWith(
        compareBy<RestaurantStaffManagementRow>(
            { !(it.hasRestaurantAccess() && it.active) },
            { !it.hasRestaurantAccess() },
            { it.name.ifBlank { it.email }.lowercase() },
        ),
    )

/** «17 usuarios · 4 con acceso al restaurante». */
internal fun staffCountLabel(rows: List<RestaurantStaffManagementRow>): String {
    val total = rows.size
    val withAccess = rows.count { it.hasRestaurantAccess() }
    val usuarios = if (total == 1) "1 usuario" else "$total usuarios"
    return "$usuarios · $withAccess con acceso al restaurante"
}
