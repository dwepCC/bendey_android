package com.bendey.restaurant.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.components.BendeyCard
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing

/**
 * Piezas de las pantallas de ajustes (Configuración e Impresoras): un grupo con su título y filas dentro.
 * Regla única: lo que abre otra pantalla lleva flecha, lo que se prende y apaga lleva interruptor y lo
 * que se elige entre varios lleva círculo. Así no hay que adivinar qué hace cada control.
 */
enum class BendeySettingsTone { Neutral, Ok, Problem }

@Composable
private fun BendeySettingsTone.color(): Color = when (this) {
    BendeySettingsTone.Neutral -> BendeyColors.OnSurfaceVariant
    BendeySettingsTone.Ok -> BendeyColors.SuccessText
    BendeySettingsTone.Problem -> BendeyColors.ErrorText
}

/** Título gris y una tarjeta con las filas. [note] es una aclaración corta debajo de la tarjeta. */
@Composable
fun BendeySettingsGroup(
    title: String?,
    modifier: Modifier = Modifier,
    note: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s8)) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = BendeyColors.OnSurfaceVariant,
                modifier = Modifier.padding(start = BendeySpacing.s4),
            )
        }
        BendeyCard(content = content)
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
                modifier = Modifier.padding(horizontal = BendeySpacing.s4),
            )
        }
    }
}

@Composable
fun BendeySettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = BendeySpacing.s16),
        color = BendeyColors.Outline,
    )
}

/** Fila de ajuste. Con [onClick] lleva flecha; con [trailing] muestra lo que se le pase a la derecha. */
@Composable
fun BendeySettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tone: BendeySettingsTone = BendeySettingsTone.Neutral,
    titleColor: Color = BendeyColors.OnSurface,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = BendeySpacing.s16, vertical = BendeySpacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s12),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = BendeyColors.Primary, modifier = Modifier.size(24.dp))
        }
        SettingsTexts(title, subtitle, tone.color(), titleColor, Modifier.weight(1f))
        trailing?.invoke()
        if (onClick != null && enabled) SettingsChevron()
    }
}

/** Fila con interruptor. Con [onClick] el texto abre el detalle y el interruptor queda aparte. */
@Composable
fun BendeySettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tone: BendeySettingsTone = BendeySettingsTone.Neutral,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    if (onClick == null) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                .heightIn(min = 56.dp)
                .padding(horizontal = BendeySpacing.s16, vertical = BendeySpacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s12),
        ) {
            SettingsTexts(title, subtitle, tone.color(), BendeyColors.OnSurface, Modifier.weight(1f))
            BendeySwitch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
        return
    }
    Row(modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(start = BendeySpacing.s16, top = BendeySpacing.s12, bottom = BendeySpacing.s12, end = BendeySpacing.s8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s4),
        ) {
            SettingsTexts(title, subtitle, tone.color(), BendeyColors.OnSurface, Modifier.weight(1f))
            SettingsChevron()
        }
        VerticalDivider(
            modifier = Modifier.fillMaxHeight().padding(vertical = BendeySpacing.s12),
            color = BendeyColors.Outline,
        )
        BendeySwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.padding(horizontal = BendeySpacing.s16),
        )
    }
}

/** Una opción entre varias, con su explicación debajo. */
@Composable
fun BendeySettingsOptionRow(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 56.dp)
            .padding(horizontal = BendeySpacing.s16, vertical = BendeySpacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s12),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(selectedColor = BendeyColors.Primary),
        )
        SettingsTexts(title, subtitle, BendeyColors.OnSurfaceVariant, BendeyColors.OnSurface, Modifier.weight(1f))
    }
}

/** Elección corta entre 2 o 3 opciones, a todo el ancho y en partes iguales: el texto nunca se corta. */
@Composable
fun <T> BendeySegmentedChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = BendeySpacing.s16, vertical = BendeySpacing.s12),
        verticalArrangement = Arrangement.spacedBy(BendeySpacing.s8),
    ) {
        if (label != null) Text(label, style = MaterialTheme.typography.bodyMedium)
        Surface(
            shape = BendeyShapeTokens.md,
            color = BendeyColors.Surface,
            border = BorderStroke(1.dp, BendeyColors.Outline),
        ) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                options.forEachIndexed { index, (value, text) ->
                    val isSelected = value == selected
                    if (index > 0) VerticalDivider(color = BendeyColors.Outline)
                    Surface(
                        color = if (isSelected) BendeyColors.PrimaryContainer else BendeyColors.Surface,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(value) }),
                    ) {
                        Row(
                            modifier = Modifier.heightIn(min = BendeySpacing.touchMin).padding(horizontal = BendeySpacing.s4),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) BendeyColors.Brand800 else BendeyColors.OnSurface,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTexts(title: String, subtitle: String?, subtitleColor: Color, titleColor: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = titleColor)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subtitleColor)
        }
    }
}

@Composable
private fun SettingsChevron() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = BendeyColors.OnSurfaceVariant,
    )
}
