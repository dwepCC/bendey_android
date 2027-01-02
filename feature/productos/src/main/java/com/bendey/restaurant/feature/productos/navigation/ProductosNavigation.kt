package com.bendey.restaurant.feature.productos.navigation

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.bendey.restaurant.core.navigation.BendeyRoutes
import com.bendey.restaurant.feature.productos.ProductosScreen

private const val OPEN_CATEGORIAS = "abrir_categorias"

/** «Categorías» vive en la pantalla de Productos: al llegar desde otra sección se abre ya en ellas. */
fun NavBackStackEntry.openCategorias() {
    savedStateHandle[OPEN_CATEGORIAS] = true
}

fun NavGraphBuilder.productosGraph(
    onBack: (() -> Unit)? = null,
    onOpenModificadores: () -> Unit = {},
    onOpenAreasPreparacion: () -> Unit = {},
    onOpenCombos: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
) {
    composable(BendeyRoutes.PRODUCTOS) { entry ->
        val openCategorias by entry.savedStateHandle.getStateFlow(OPEN_CATEGORIAS, false).collectAsStateWithLifecycle()
        ProductosScreen(
            onBack = onBack,
            onOpenModificadores = onOpenModificadores,
            onOpenAreasPreparacion = onOpenAreasPreparacion,
            onOpenCombos = onOpenCombos,
            onShowMessage = onShowMessage,
            openCategorias = openCategorias,
            onCategoriasOpened = { entry.savedStateHandle[OPEN_CATEGORIAS] = false },
        )
    }
}
