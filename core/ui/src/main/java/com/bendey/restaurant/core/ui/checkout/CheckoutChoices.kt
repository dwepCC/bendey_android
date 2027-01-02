package com.bendey.restaurant.core.ui.checkout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing

internal data class CheckoutChoice(
    val label: String,
    val selected: Boolean,
    val locked: Boolean = false,
    /** Método de pago: se pinta con su logo y su color en vez del rojo de la app. */
    val look: PaymentMethodLook? = null,
    val onClick: () -> Unit,
)

/** Opciones que se eligen con un toque: comprobante, método de pago, serie. */
@Composable
internal fun CheckoutChoiceGrid(
    choices: List<CheckoutChoice>,
    modifier: Modifier = Modifier,
    columns: Int = if (choices.size == 2 || choices.size == 4) 2 else 3,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        choices.chunked(columns).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
            ) {
                row.forEach { ChoiceButton(it, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ChoiceButton(choice: CheckoutChoice, modifier: Modifier) {
    val accent = choice.look?.color ?: BendeyColors.Primary
    val background = when {
        !choice.selected -> BendeyColors.Surface
        // El logo se perdería sobre su propio color: el método elegido va en tono claro con borde grueso.
        choice.look != null -> accent.copy(alpha = 0.12f)
        else -> accent
    }
    val content = when {
        choice.selected -> if (choice.look != null) accent else BendeyColors.OnPrimary
        choice.locked -> BendeyColors.OnSurfaceVariant
        else -> BendeyColors.OnSurface
    }
    Column(
        modifier = modifier
            .clip(BendeyShapeTokens.md)
            .background(background)
            .border(if (choice.selected) 2.dp else 1.dp, if (choice.selected) accent else BendeyColors.Outline, BendeyShapeTokens.md)
            .selectable(selected = choice.selected, role = Role.RadioButton, onClick = choice.onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 2.dp, vertical = if (choice.look != null) 6.dp else BendeySpacing.xs),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        choice.look?.Badge()
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (choice.locked) {
                Icon(Icons.Default.Lock, contentDescription = "Bloqueado", tint = content, modifier = Modifier.size(14.dp))
            }
            Text(
                choice.label,
                style = if (choice.look != null) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                fontWeight = if (choice.selected) FontWeight.SemiBold else FontWeight.Medium,
                color = content,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Lo que casi nunca se usa va en una línea que dice cómo quedó; se abre solo al tocarla. */
@Composable
internal fun CheckoutOptionRow(title: String, value: String, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        OptionLine(title, if (open) "" else value, if (open) "Cerrar" else "Abrir", open) { open = !open }
        if (open) Box(Modifier.padding(bottom = BendeySpacing.sm)) { content() }
    }
}

@Composable
internal fun OptionLine(title: String, value: String, clickLabel: String, open: Boolean?, onClick: () -> Unit) {
    HorizontalDivider(color = BendeyColors.Outline)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = BendeyColors.OnSurfaceVariant)
        if (open != null) {
            Icon(
                if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = BendeyColors.OnSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun CheckoutLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, color = BendeyColors.OnSurfaceVariant)
}
