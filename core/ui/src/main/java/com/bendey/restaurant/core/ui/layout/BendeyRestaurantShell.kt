package com.bendey.restaurant.core.ui.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens

/** Altura visible de la barra inferior (sin clearance del FAB). */
val BendeyBottomBarHeight = 56.dp

/** Espacio superior reservado para el FAB central y su etiqueta. */
val BendeyBottomBarFabOverlap = 24.dp

/** Espacio total reservado en el contenedor (barra + FAB flotante). */
val BendeyBottomBarInset = BendeyBottomBarHeight + BendeyBottomBarFabOverlap

/**
 * Shell operativo: safe areas superiores e inferiores del sistema en tomate (Rest900);
 * contenido blanco a ancho completo con esquinas superiores redondeadas.
 */
@Composable
fun BendeyRestaurantShell(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    showBottomBar: Boolean = true,
    /**
     * Reserva abajo la barra de navegación de Android (3 botones o gestos). Va en true con la navegación
     * de tablet en horizontal (sin barra inferior de la app): sin esto, los botones del pie
     * ("Enviar a cocina", "Cobrar") quedaban debajo del botón Inicio del sistema y el toque
     * mandaba al escritorio (reclamo de tablet, 20-dic). Consume el inset: los
     * `navigationBarsPadding()` de las pantallas ya no suman otra vez.
     */
    reserveNavigationBar: Boolean = false,
    content: @Composable (Modifier) -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BendeyColors.Rest900)
            .bendeyTopSystemInsetsPadding()
            .then(
                if (reserveNavigationBar) {
                    Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                } else {
                    Modifier
                },
            ),
    ) {
        topBar()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .clip(BendeyShapeTokens.sheet)
                .background(BendeyColors.Surface),
        ) {
            content(
                Modifier
                    .fillMaxSize()
                    .bendeyHorizontalSafeDrawingPadding(),
            )
            if (showBottomBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    bottomBar()
                }
            }
        }
    }
}
