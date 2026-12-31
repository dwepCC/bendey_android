package com.bendey.restaurant.feature.ayuda.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.bendey.restaurant.core.navigation.BendeyRoutes
import com.bendey.restaurant.feature.ayuda.AvisosScreen
import com.bendey.restaurant.feature.ayuda.AyudaScreen
import com.bendey.restaurant.feature.ayuda.TutorialesScreen

fun NavGraphBuilder.ayudaGraph(onBack: () -> Unit = {}, onOpenTutorials: () -> Unit = {}) {
    composable(BendeyRoutes.AYUDA) {
        AyudaScreen(onBack = onBack, onOpenTutorials = onOpenTutorials)
    }
    composable(BendeyRoutes.TUTORIALES) {
        TutorialesScreen(onBack = onBack)
    }
    composable(BendeyRoutes.AVISOS) {
        AvisosScreen(onBack = onBack)
    }
}
