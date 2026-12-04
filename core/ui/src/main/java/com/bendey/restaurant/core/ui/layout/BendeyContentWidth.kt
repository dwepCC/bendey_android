package com.bendey.restaurant.core.ui.layout

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Anchos máximos de lectura en tablet. En una tablet horizontal (~1280 dp) las listas y los
 * formularios a todo el ancho dejaban las acciones de cada fila a 2000 px del nombre y los botones
 * como barras rojas de media pantalla (auditoría tablet, 4-dic). En el celular no cambia nada:
 * la pantalla es más angosta que estos máximos.
 */
object BendeyContentWidth {
    /** Listas de gestión: Catálogo, Clientes, Compras, Proveedores, Combos, Modificadores, Áreas. */
    val List: Dp = 960.dp

    /** Formularios y pantallas de ajustes: Configuración, Mi plan, Mi perfil. */
    val Form: Dp = 720.dp
}

/** Contenido con ancho máximo [max], centrado en el espacio disponible. */
fun Modifier.bendeyCenteredMaxWidth(max: Dp): Modifier = this
    .fillMaxWidth()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = max)
    .fillMaxWidth()
