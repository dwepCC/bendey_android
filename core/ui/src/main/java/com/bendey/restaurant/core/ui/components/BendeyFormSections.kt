package com.bendey.restaurant.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.components.BendeyCard
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing

/**
 * Parte opcional de un formulario largo. Plegada muestra [summary] —cómo quedó—, así se revisa todo
 * de un vistazo y solo se abre lo que se quiere cambiar.
 */
@Composable
fun BendeyFormSection(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    BendeyCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (open) "Cerrar" else "Abrir",
                    onClick = { open = !open },
                )
                .heightIn(min = 56.dp)
                .padding(horizontal = BendeySpacing.s16, vertical = BendeySpacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s12),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (!open && summary.isNotBlank()) {
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
                }
            }
            Icon(
                if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = BendeyColors.OnSurfaceVariant,
            )
        }
        if (open) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = BendeySpacing.s16, end = BendeySpacing.s16, bottom = BendeySpacing.s16),
                verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12),
                content = content,
            )
        }
    }
}

/** Devuelve la acción de cerrar: si hay cambios sin guardar pregunta antes; si no, cierra directo. */
@Composable
fun rememberDiscardGuard(hasChanges: Boolean, onDiscard: () -> Unit): () -> Unit {
    var asking by remember { mutableStateOf(false) }
    if (asking) {
        BendeyAlertDialog(
            onDismissRequest = { asking = false },
            title = "¿Salir sin guardar?",
            message = "Se perderá lo que escribiste.",
            onConfirm = {
                asking = false
                onDiscard()
            },
            confirmText = "Salir",
            dismissText = "Seguir aquí",
        )
    }
    return { if (hasChanges) asking = true else onDiscard() }
}
