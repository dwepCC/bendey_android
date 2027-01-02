package com.bendey.restaurant.feature.modificadores.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.bendey.restaurant.core.navigation.BendeyRoutes
import com.bendey.restaurant.feature.modificadores.ModificadoresScreen

fun NavGraphBuilder.modificadoresGraph(
    onBack: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onOpenProductos: () -> Unit = {},
    onOpenCategorias: () -> Unit = {},
    onOpenAreasPreparacion: () -> Unit = {},
    onOpenCombos: () -> Unit = {},
) {
    composable(BendeyRoutes.MODIFICADORES) {
        ModificadoresScreen(
            onBack = onBack,
            onShowMessage = onShowMessage,
            onOpenProductos = onOpenProductos,
            onOpenCategorias = onOpenCategorias,
            onOpenAreasPreparacion = onOpenAreasPreparacion,
            onOpenCombos = onOpenCombos,
        )
    }
}
