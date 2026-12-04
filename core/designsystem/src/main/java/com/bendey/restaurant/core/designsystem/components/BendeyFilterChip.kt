package com.bendey.restaurant.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.previews.BendeyPhonePreview
import com.bendey.restaurant.core.designsystem.previews.BendeyPreviewSurface
import com.bendey.restaurant.core.designsystem.previews.BendeyTabletPreview
import com.bendey.restaurant.core.designsystem.theme.BendeyChipDefaults
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens

enum class BendeyFilterChipVariant {
    Admin,
    Pos,
}

@Composable
fun BendeyFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    variant: BendeyFilterChipVariant = BendeyFilterChipVariant.Admin,
) {
    val colors = when (variant) {
        BendeyFilterChipVariant.Admin -> BendeyChipDefaults.filterChipColors()
        BendeyFilterChipVariant.Pos -> BendeyChipDefaults.posFilterChipColors()
    }
    val isAdmin = variant == BendeyFilterChipVariant.Admin
    // En ajustes el elegido lleva un check: se distingue aun sin ver bien el color.
    val leading = leadingIcon ?: if (isAdmin && selected) {
        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
    } else {
        null
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leading,
        trailingIcon = trailingIcon,
        colors = colors,
        shape = BendeyShapeTokens.pill,
        // El no elegido es blanco: el borde lo separa del fondo de la tarjeta.
        border = if (isAdmin && !selected) BorderStroke(1.dp, BendeyColors.OnSurfaceVariant.copy(alpha = 0.4f)) else null,
    )
}

@Composable
fun BendeyFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: BendeyFilterChipVariant = BendeyFilterChipVariant.Admin,
) {
    BendeyFilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        variant = variant,
        label = {
            Text(text, style = MaterialTheme.typography.labelLarge)
        },
    )
}

@BendeyPhonePreview
@Composable
private fun BendeyFilterChipPhonePreview() {
    BendeyPreviewSurface {
        BendeyFilterChip(selected = true, onClick = {}, text = "Hoy")
    }
}

@BendeyTabletPreview
@Composable
private fun BendeyFilterChipTabletPreview() {
    BendeyPreviewSurface {
        BendeyFilterChip(selected = false, onClick = {}, text = "Semana")
    }
}
