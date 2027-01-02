package com.bendey.restaurant.feature.combos.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.bendey.restaurant.core.navigation.BendeyRoutes
import com.bendey.restaurant.feature.combos.CombosScreen

fun NavGraphBuilder.combosGraph(
    onBack: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onOpenProductos: () -> Unit = {},
    onOpenCategorias: () -> Unit = {},
    onOpenModificadores: () -> Unit = {},
    onOpenAreasPreparacion: () -> Unit = {},
) {
    composable(BendeyRoutes.COMBOS) {
        CombosScreen(
            onBack = onBack,
            onShowMessage = onShowMessage,
            onOpenProductos = onOpenProductos,
            onOpenCategorias = onOpenCategorias,
            onOpenModificadores = onOpenModificadores,
            onOpenAreasPreparacion = onOpenAreasPreparacion,
        )
    }
}
