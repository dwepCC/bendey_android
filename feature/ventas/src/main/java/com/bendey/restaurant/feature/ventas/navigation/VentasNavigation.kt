package com.bendey.restaurant.feature.ventas.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.bendey.restaurant.core.navigation.BendeyRoutes
import com.bendey.restaurant.feature.ventas.VentasScreen

fun NavGraphBuilder.ventasGraph(
    onBack: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit = {},
    onNavigateToSubscription: () -> Unit = {},
    onGoToSell: () -> Unit = {},
    onOpenSession: (Int) -> Unit = {},
    onConfigurePrinter: () -> Unit = {},
) {
    composable(BendeyRoutes.VENTAS) {
        VentasScreen(onBack = onBack, onShowMessage = onShowMessage, onNavigateToSubscription = onNavigateToSubscription, onGoToSell = onGoToSell, onOpenSession = onOpenSession, onConfigurePrinter = onConfigurePrinter)
    }
}
