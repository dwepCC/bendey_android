package com.bendey.restaurant.core.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.navOptions

/** Vuelve al dashboard limpiando pantallas de gestión apiladas encima. */
fun NavController.navigateToDashboard() {
    val reached = popBackStack(BendeyRoutes.DASHBOARD, inclusive = false)
    if (!reached) {
        navigate(BendeyRoutes.DASHBOARD, homeNavOptions())
    }
}

/**
 * Destinos de la barra inferior (Hoy, Mesas, Vender, Cocina, Caja, Entregas).
 *
 * Primero se cierran, SIN guardarlas, las pantallas abiertas encima de la pestaña actual (Mi negocio,
 * Productos, Ayuda…). Si no, el cambio de pestaña las guardaba junto con la
 * pestaña y las volvía a abrir: tocar «Mesas» desde «Mi negocio» devolvía a «Mi negocio» y la barra
 * parecía no hacer caso.
 */
fun NavController.navigateToBottomBarDestination(route: String) {
    popScreensAboveBottomBarTab()
    if (currentDestination?.route == route) return
    navigate(route, bottomBarNavOptions(this))
}

private fun NavController.popScreensAboveBottomBarTab() {
    while (true) {
        val top = currentBackStackEntry ?: return
        if (BendeyRoutes.isBottomBarRoute(top.destination.route)) return
        // El detalle de una mesa sí se conserva: puede tener un pedido a medio cargar, y al volver a
        // «Mesas» el mozo lo encuentra como lo dejó (comportamiento de antes en tablet).
        if (BendeyRoutes.isMesaDetail(top.destination.route)) return
        if (previousBackStackEntry == null) return
        if (!popBackStack()) return
    }
}

/** Gestión desde el menú lateral — mantiene el dashboard como raíz del back stack. */
fun NavController.navigateToDrawerDestination(route: String) {
    navigate(route, drawerNavOptions(this))
}

private fun homeNavOptions() = navOptions {
    popUpTo(BendeyRoutes.DASHBOARD) {
        inclusive = false
        saveState = true
    }
    launchSingleTop = true
    restoreState = true
}

private fun bottomBarNavOptions(navController: NavController) = navOptions {
    popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
    }
    launchSingleTop = true
    restoreState = true
}

private fun drawerNavOptions(navController: NavController) = navOptions {
    popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
    }
    launchSingleTop = true
}
