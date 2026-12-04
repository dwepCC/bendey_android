package com.bendey.restaurant.core.ui.components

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
@Composable
fun CatalogSectionNav(
    current: CatalogSection,
    onOpenProductos: () -> Unit,
    onOpenModificadores: () -> Unit,
    onOpenAreasPreparacion: () -> Unit = {},
    onOpenCombos: () -> Unit,
) {
    val targets = listOf(
        CatalogSection.PRODUCTOS to onOpenProductos,
        CatalogSection.MODIFICADORES to onOpenModificadores,
        CatalogSection.AREAS_PREPARACION to onOpenAreasPreparacion,
        CatalogSection.COMBOS to onOpenCombos,
    )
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
            )
        }
    }
}
