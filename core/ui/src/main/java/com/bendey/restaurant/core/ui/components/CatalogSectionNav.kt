package com.bendey.restaurant.core.ui.components

import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.domain.products.CatalogSection

/**
 * Secciones del catálogo (Productos · Modificadores · Áreas · Combos) con el chip común de la app:
 * la sección actual en rojo con check. Antes era un FilterChip deshabilitado en la sección actual,
 * que se pintaba gris apagado y parecía una opción bloqueada (tablet, 4-dic).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CatalogSectionNav(
    current: CatalogSection,
    onOpenProductos: () -> Unit,
    onOpenCategorias: () -> Unit,
    onOpenModificadores: () -> Unit,
    onOpenAreasPreparacion: () -> Unit = {},
    onOpenCombos: () -> Unit,
) {
    val targets = listOf(
        CatalogSection.PRODUCTOS to onOpenProductos,
        CatalogSection.CATEGORIAS to onOpenCategorias,
        CatalogSection.MODIFICADORES to onOpenModificadores,
        CatalogSection.COMBOS to onOpenCombos,
        CatalogSection.AREAS_PREPARACION to onOpenAreasPreparacion,
    )
    // En el celular la fila no entra completa: sin esto, en Combos o Áreas no se vería dónde estás.
    val currentInView = remember { BringIntoViewRequester() }
    LaunchedEffect(current) { currentInView.bringIntoView() }
    BendeyHorizontalScrollRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        targets.forEach { (section, open) ->
            BendeyFilterChip(
                selected = current == section,
                onClick = { if (current != section) open() },
                text = section.label,
                modifier = if (current == section) Modifier.bringIntoViewRequester(currentInView) else Modifier,
            )
        }
    }
}
