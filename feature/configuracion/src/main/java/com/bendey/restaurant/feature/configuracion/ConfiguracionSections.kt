package com.bendey.restaurant.feature.configuracion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.ui.components.BendeyLazyColumn
import com.bendey.restaurant.core.ui.layout.rememberBendeyLazyListContentPadding

/** Nombre de la sección en la lista y en la cabecera. */
internal val ConfigTab.title: String
    get() = if (this == ConfigTab.GENERAL) "Empresa e ${LabelKey.TAX_NAME.text}" else label

/** Lista de una sección: se desplaza completa y deja libre la barra inferior. */
@Composable
internal fun ConfigSettingsList(modifier: Modifier, content: LazyListScope.() -> Unit) {
    BendeyLazyColumn(
        state = rememberLazyListState(),
        contentPadding = rememberBendeyLazyListContentPadding(horizontal = BendeySpacing.s16, top = BendeySpacing.s8),
        verticalArrangement = Arrangement.spacedBy(BendeySpacing.s24),
        modifier = modifier.fillMaxSize(),
        content = content,
    )
}

@Composable
internal fun ConfigNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = BendeyColors.OnSurfaceVariant,
        modifier = Modifier.padding(horizontal = BendeySpacing.s4),
    )
}

/** Error dentro de un grupo, con el mismo margen que sus filas. */
@Composable
internal fun ConfigGroupError(text: String?) {
    if (text == null) return
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = BendeyColors.ErrorText,
        modifier = Modifier.padding(horizontal = BendeySpacing.s16, vertical = BendeySpacing.s8),
    )
}
