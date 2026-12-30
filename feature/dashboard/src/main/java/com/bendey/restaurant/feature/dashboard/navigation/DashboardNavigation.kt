package com.bendey.restaurant.feature.dashboard.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.bendey.restaurant.core.designsystem.theme.BendeyExpressiveScope
import com.bendey.restaurant.core.domain.onboarding.OnboardingDestination
import com.bendey.restaurant.core.navigation.BendeyRoutes
import com.bendey.restaurant.feature.dashboard.DashboardScreen

fun NavGraphBuilder.dashboardGraph(
    onOpenTutorials: () -> Unit = {},
    onOpenMesas: () -> Unit = {},
    onOpenVentas: () -> Unit = {},
    onNavigateToSubscription: () -> Unit = {},
    onOnboardingNavigate: (OnboardingDestination) -> Unit = {},
) {
    composable(BendeyRoutes.DASHBOARD) {
        BendeyExpressiveScope {
            DashboardScreen(
                onOpenTutorials = onOpenTutorials,
                onOpenMesas = onOpenMesas,
                onOpenVentas = onOpenVentas,
                onNavigateToSubscription = onNavigateToSubscription,
                onOnboardingNavigate = onOnboardingNavigate,
            )
        }
    }
}
