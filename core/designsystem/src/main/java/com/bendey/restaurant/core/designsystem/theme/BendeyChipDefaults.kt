package com.bendey.restaurant.core.designsystem.theme

import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.Composable

object BendeyChipDefaults {
    @Composable
    /**
     * Chips de ajustes y filtros. Elegido = relleno del color de marca con texto blanco y un check;
     * no elegido = fondo blanco con borde. Antes eran rosado claro contra gris claro y no se notaba
     * cuál estaba activo.
     */
    fun filterChipColors() = FilterChipDefaults.filterChipColors(
        selectedContainerColor = BendeyColors.Primary,
        selectedLabelColor = BendeyColors.OnPrimary,
        selectedLeadingIconColor = BendeyColors.OnPrimary,
        containerColor = BendeyColors.Surface,
        labelColor = BendeyColors.OnSurface,
    )

    /** Chips operativos POS — selección con primario de marca. */
    @Composable
    fun posFilterChipColors() = FilterChipDefaults.filterChipColors(
        selectedContainerColor = BendeyColors.Primary,
        selectedLabelColor = BendeyColors.OnPrimary,
        containerColor = BendeyColors.SurfaceVariant,
        labelColor = BendeyColors.OnSurfaceVariant,
    )
}
