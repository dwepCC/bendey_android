package com.bendey.restaurant.core.ui.components

import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Icono de un botón según lo que dice: la misma acción lleva siempre el mismo dibujo en toda la app.
 * Los botones base lo usan si no se les pasa otro; un texto que no está aquí queda sin icono.
 */
internal fun buttonIconFor(text: String): ImageVector? {
    val label = text.trim().lowercase()
    return BUTTON_ICONS.firstOrNull { (starts, _) -> starts.any(label::startsWith) }?.second
}

// Gana la primera que coincide: las frases van antes que su verbo («cerrar mesa» antes que «cerrar»).
private val BUTTON_ICONS: List<Pair<List<String>, ImageVector>> = listOf(
    listOf("guard", "borrador") to Icons.Default.Save,
    listOf("cobr", "pagar", "recibir efectivo") to Icons.Default.Payments,
    listOf("envi", "reenvi", "emitir", "emitiendo") to Icons.AutoMirrored.Filled.Send,
    listOf("imprimi", "reimprimi", "precuenta") to Icons.Default.Print,
    listOf("cargar más") to Icons.Default.ExpandMore,
    listOf("cerrar mesa", "aceptar", "listo", "entendido", "confirmar", "validar", "terminar", "aplicar", "sí,") to
        Icons.Default.Check,
    listOf("cerrar caja") to Icons.Default.Lock,
    listOf("registrar devolución") to Icons.AutoMirrored.Filled.Undo,
    listOf("cancelar", "omitir", "cerrar", "rechazar") to Icons.Default.Close,
    listOf("eliminar", "quitar", "anular") to Icons.Default.Delete,
    listOf("editar", "cambiar") to Icons.Default.Edit,
    listOf("nuev", "agregar", "crear", "registrar", "producto manual", "manual") to Icons.Default.Add,
    listOf("buscar", "consultar") to Icons.Default.Search,
    listOf("export", "descarg", "pdf", "excel") to Icons.Default.Download,
    listOf("importar") to Icons.Default.Upload,
    listOf("reintentar", "actualizar", "reabrir", "corregir") to Icons.Default.Refresh,
    listOf("ver ") to Icons.Default.Visibility,
    listOf("continuar", "empezar", "siguiente", "ingresar", "iniciar", "ir a") to Icons.AutoMirrored.Filled.ArrowForward,
    listOf("abrir") to Icons.Default.LockOpen,
    listOf("contar", "calcular") to Icons.Default.Calculate,
    listOf("movimientos") to Icons.Default.SwapVert,
)
