package com.bendey.restaurant.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.bendey.restaurant.core.designsystem.theme.BendeyColors

/** Manda el pedido a cocina. Ámbar en toda la app, como en Windows, para no confundirlo con cobrar. */
@Composable
fun BendeyKitchenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    BendeyPrimaryButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = BendeyColors.WarningTone.solid,
        contentColor = BendeyColors.WarningTone.onSolid,
    )
}
