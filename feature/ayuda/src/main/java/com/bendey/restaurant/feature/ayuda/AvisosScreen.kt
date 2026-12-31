package com.bendey.restaurant.feature.ayuda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.announcements.Announcement
import com.bendey.restaurant.core.ui.components.BendeyEmptyState
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar
import com.bendey.restaurant.core.ui.components.BendeySpinner
import com.bendey.restaurant.core.ui.components.BendeySpinnerSize
import com.bendey.restaurant.core.ui.layout.rememberBendeyLazyListContentPadding
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private class KindStyle(val label: String, val icon: ImageVector, val color: Color)

private fun styleOf(kind: String) = when (kind) {
    "party" -> KindStyle("Saludo", Icons.Default.Celebration, Color(0xFFBE185D))
    "feature" -> KindStyle("Novedad", Icons.Default.AutoAwesome, Color(0xFF047857))
    "important" -> KindStyle("Importante", Icons.Default.Warning, Color(0xFFB91C1C))
    "maintenance" -> KindStyle("Mantenimiento", Icons.Default.Build, Color(0xFFB45309))
    else -> KindStyle("Noticia", Icons.Default.Campaign, Color(0xFF0369A1))
}

private val DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-PE"))

internal fun formatAnnouncementDate(iso: String): String =
    runCatching { OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).format(DATE) }.getOrDefault("")

/** Historial de avisos del equipo Bendey. */
@Composable
fun AvisosScreen(onBack: () -> Unit = {}, viewModel: AvisosViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    Column(Modifier.fillMaxSize()) {
        BendeyScreenToolbar(title = "Avisos", subtitle = "Noticias y novedades del equipo Bendey", onBack = onBack)
        when {
            state.loading && state.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BendeySpinner(size = BendeySpinnerSize.Large)
            }
            state.failed && state.items.isEmpty() -> BendeyEmptyState(
                title = "No se pudieron cargar los avisos",
                description = "Revisa tu conexión a internet.",
                action = { BendeyPrimaryButton(text = "Reintentar", onClick = viewModel::load, fillWidth = false) },
            )
            state.items.isEmpty() -> BendeyEmptyState(
                title = "Todavía no hay avisos",
                description = "Cuando tengamos una novedad para ti, la verás aquí.",
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = rememberBendeyLazyListContentPadding()) {
                items(state.items, key = { it.id }) { a ->
                    AvisoRow(a) { viewModel.open(a) }
                    HorizontalDivider(color = BendeyColors.Outline.copy(alpha = 0.3f))
                }
            }
        }
    }
    state.open?.let { AnnouncementDialog(it, viewModel::close) }
}

@Composable
private fun AvisoRow(a: Announcement, onClick: () -> Unit) {
    val style = styleOf(a.kind)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Ver aviso", onClick = onClick)
            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
    ) {
        Box(Modifier.size(44.dp).background(style.color.copy(alpha = 0.12f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(style.icon, contentDescription = null, tint = style.color)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
                Text(
                    a.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (a.read) FontWeight.Medium else FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!a.read) {
                    Text(
                        "Nuevo",
                        style = MaterialTheme.typography.labelSmall,
                        color = BendeyColors.OnPrimary,
                        modifier = Modifier.background(BendeyColors.Rest900, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                a.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${style.label} · ${formatAnnouncementDate(a.date)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = BendeyColors.Outline)
    }
}
