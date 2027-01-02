package com.bendey.restaurant.feature.configuracion

import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsSwitchRow
import com.bendey.restaurant.core.ui.components.BendeySettingsOptionRow
import com.bendey.restaurant.core.ui.components.BendeySegmentedChoice
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeyOutlinedButton
import com.bendey.restaurant.core.domain.locale.Money

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.digitalmenu.MenuStyleVariant
import com.bendey.restaurant.core.domain.digitalmenu.MenuThemeMode
import com.bendey.restaurant.core.ui.components.BendeyHexColorPicker
import com.bendey.restaurant.core.ui.components.BendeyMenuQrPreview
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.components.copyMenuUrl
import com.bendey.restaurant.core.ui.components.parseHexColorOrNull
import com.bendey.restaurant.core.ui.components.shareMenuUrl
import java.io.ByteArrayOutputStream

private const val MAX_BACKGROUND_IMAGE_BYTES = 1_500_000

private fun readBytes(context: android.content.Context, uri: Uri): ByteArray? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
        ByteArrayOutputStream().apply { input.copyTo(this) }.toByteArray()
    }
}.getOrNull()

private fun toDataUrl(bytes: ByteArray, mime: String): String {
    val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    return "data:$mime;base64,$b64"
}

private fun dataUrlToBitmap(dataUrl: String): android.graphics.Bitmap? {
    val comma = dataUrl.indexOf(',')
    if (comma == -1) return null
    return runCatching {
        val bytes = android.util.Base64.decode(dataUrl.substring(comma + 1), android.util.Base64.DEFAULT)
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

@Composable
fun MenuDigitalTab(
    modifier: Modifier = Modifier,
    viewModel: MenuDigitalViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.snackMessage) {
        state.snackMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearSnack()
        }
    }

    if (state.loading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val backgroundImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val bytes = readBytes(context, it) ?: return@let
            if (bytes.size > MAX_BACKGROUND_IMAGE_BYTES) {
                Toast.makeText(context, "La imagen supera el tamaño máximo (1.5 MB)", Toast.LENGTH_SHORT).show()
                return@let
            }
            val mime = context.contentResolver.getType(it) ?: "image/jpeg"
            viewModel.setBackgroundImageBase64(toDataUrl(bytes, mime))
        }
    }

    val heroImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val bytes = readBytes(context, it) ?: return@let
            if (bytes.size > MAX_BACKGROUND_IMAGE_BYTES) {
                Toast.makeText(context, "La imagen supera el tamaño máximo (1.5 MB)", Toast.LENGTH_SHORT).show()
                return@let
            }
            val mime = context.contentResolver.getType(it) ?: "image/jpeg"
            viewModel.setHeroImage(toDataUrl(bytes, mime))
        }
    }

    val canEdit = state.canManage
    ConfigSettingsList(modifier) {
        state.error?.let { error -> item(key = "error") { Text(error, color = BendeyColors.ErrorText) } }
        item(key = "carta") {
            BendeySettingsGroup(title = "Tu carta en la web") {
                BendeySettingsSwitchRow(
                    title = "Menú digital activo",
                    subtitle = "Tus clientes ven la carta con el enlace o el QR.",
                    checked = state.menuEnabled,
                    onCheckedChange = viewModel::setMenuEnabled,
                    enabled = canEdit,
                )
                BendeySettingsDivider()
                BendeySettingsSwitchRow(
                    title = "Mostrar precios",
                    checked = state.showPrices,
                    onCheckedChange = viewModel::setShowPrices,
                    enabled = canEdit,
                )
                BendeySettingsDivider()
                BendeySettingsSwitchRow(
                    title = "Mostrar «Agotado»",
                    subtitle = "En los productos que se quedaron sin stock.",
                    checked = state.showStockBadges,
                    onCheckedChange = viewModel::setShowStockBadges,
                    enabled = canEdit,
                )
            }
        }
        if (state.menuUrl.isNotBlank()) {
            item(key = "qr") {
                BendeyMenuQrPreview(
                    menuUrl = state.menuUrl,
                    title = "principal",
                    qrPngBase64 = state.menuQrBase64,
                    onCopy = { copyMenuUrl(context, state.menuUrl) },
                    onShare = { shareMenuUrl(context, state.menuUrl, "principal") },
                    onRegenerate = viewModel::regenerateToken,
                    regenerating = state.regenerating,
                    canManage = canEdit,
                )
            }
        }
        item(key = "pedidos") {
            BendeySettingsGroup(title = "Pedidos desde la carta") {
                BendeySettingsSwitchRow(
                    title = "Para recoger",
                    subtitle = "El cliente pide sin mesa y pasa por su pedido.",
                    checked = state.publicTakeawayEnabled,
                    onCheckedChange = viewModel::setPublicTakeawayEnabled,
                    enabled = canEdit,
                )
                BendeySettingsDivider()
                BendeySettingsSwitchRow(
                    title = "Delivery",
                    subtitle = "El cliente pide sin mesa y se lo llevas.",
                    checked = state.publicDeliveryEnabled,
                    onCheckedChange = viewModel::setPublicDeliveryEnabled,
                    enabled = canEdit,
                )
                BendeySettingsDivider()
                // R10.1: respaldado por la cola de pedidos por revisar (campana de la barra superior).
                BendeySettingsSwitchRow(
                    title = "Revisar antes de enviar a cocina",
                    subtitle = "El personal aprueba cada pedido desde la campana.",
                    checked = state.requireOrderApproval,
                    onCheckedChange = viewModel::setRequireOrderApproval,
                    enabled = canEdit,
                )
            }
        }
        item(key = "textos") {
            BendeySettingsGroup(title = "Bienvenida y contacto") {
                Column(Modifier.padding(BendeySpacing.s16), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
                    BendeyTextField(state.welcomeTitle, viewModel::setWelcomeTitle, "Título de bienvenida", enabled = canEdit)
                    BendeyTextField(state.welcomeDescription, viewModel::setWelcomeDescription, "Descripción", enabled = canEdit)
                    BendeyTextField(state.whatsapp, viewModel::setWhatsapp, "WhatsApp (número o enlace)", enabled = canEdit)
                }
            }
        }
        item(key = "colores") {
            BendeySettingsGroup(title = "Colores y fondo") {
                BendeySettingsOptionRow(
                    title = "Diseño de Bendey",
                    subtitle = "Listo para usar.",
                    selected = !state.isCustomTheme,
                    onSelect = { viewModel.setThemeMode(MenuThemeMode.BENDEY_DEFAULT) },
                    enabled = canEdit,
                )
                BendeySettingsDivider()
                BendeySettingsOptionRow(
                    title = "Diseño propio",
                    subtitle = "Elige tu color y una imagen de fondo.",
                    selected = state.isCustomTheme,
                    onSelect = { viewModel.setThemeMode(MenuThemeMode.CUSTOM) },
                    enabled = canEdit,
                )
                if (state.isCustomTheme) {
                    BendeySettingsDivider()
                    Column(Modifier.padding(BendeySpacing.s16)) {
                        BendeyHexColorPicker(
                            label = "Color principal",
                            value = state.primaryColorHex,
                            onValueChange = viewModel::setPrimaryColorHex,
                            enabled = canEdit,
                        )
                    }
                    BendeySettingsDivider()
                    ImageRow(
                        title = "Imagen de fondo",
                        dataUrl = state.backgroundImageBase64,
                        enabled = canEdit,
                        onPick = { backgroundImageLauncher.launch("image/*") },
                        onClear = viewModel::clearBackgroundImage,
                    )
                    BendeySettingsDivider()
                    BendeySegmentedChoice(
                        label = "Estilo de las tarjetas",
                        options = listOf(MenuStyleVariant.GLASS to "Transparente", MenuStyleVariant.SOLID to "Sólido"),
                        selected = state.styleVariant,
                        onSelect = { if (canEdit) viewModel.setStyleVariant(it) },
                    )
                }
                BendeySettingsDivider()
                ImageRow(
                    title = "Portada del inicio",
                    dataUrl = state.heroImageBase64,
                    enabled = canEdit,
                    onPick = { heroImageLauncher.launch("image/*") },
                    onClear = viewModel::clearHeroImage,
                )
            }
        }
        item(key = "forma") {
            BendeySettingsGroup(title = "Letra y forma") {
                Column(Modifier.padding(BendeySpacing.s16), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
                    BendeySimpleSelect(
                        options = FONT_OPTIONS.map { BendeyOption(it.first, it.second) },
                        selectedValue = state.fontFamily,
                        onSelect = viewModel::setFontFamily,
                        label = "Tipo de letra",
                        enabled = canEdit,
                    )
                    BendeySimpleSelect(
                        options = CARD_VARIANT_OPTIONS.map { BendeyOption(it.first, it.second) },
                        selectedValue = state.cardVariant,
                        onSelect = viewModel::setCardVariant,
                        label = "Cómo se ven los productos",
                        enabled = canEdit,
                    )
                    BendeySimpleSelect(
                        options = CORNER_OPTIONS.map { BendeyOption(it.first, it.second) },
                        selectedValue = state.cornerStyle,
                        onSelect = viewModel::setCornerStyle,
                        label = "Esquinas",
                        enabled = canEdit,
                    )
                    ThemePreview(
                        colorHex = state.previewColorHex,
                        backgroundDataUrl = if (state.isCustomTheme) state.backgroundImageBase64.ifBlank { null } else null,
                        isGlass = state.isGlassStyle,
                    )
                    BendeyOutlinedButton(text = "Ver cómo queda", onClick = viewModel::openPreview, fillWidth = true)
                }
            }
        }
        if (canEdit) {
            item(key = "guardar") {
                Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.s8)) {
                    BendeyPrimaryButton(
                        text = if (state.saving) "Guardando…" else "Guardar cambios",
                        onClick = viewModel::save,
                        enabled = state.dirty && !state.saving,
                    )
                    if (!state.dirty) ConfigNote("No hay cambios por guardar.")
                }
            }
        }
    }

    if (state.previewOpen) {
        Dialog(onDismissRequest = viewModel::closePreview) {
            MenuMockPreview(state = state, onClose = viewModel::closePreview)
        }
    }
}

/** Opciones de diseño (valor guardado → etiqueta visible). "" = por defecto del tema Bendey. */
private val FONT_OPTIONS = listOf(
    "" to "Por defecto", "sans" to "Moderna", "serif" to "Clásica", "rounded" to "Redondeada",
    "slab" to "Robusta", "display" to "Titular", "mono" to "Mono",
)
private val CARD_VARIANT_OPTIONS = listOf(
    "" to "Clásico", "grid" to "Cuadrícula", "list" to "Lista", "featured" to "Destacado",
)
private val CORNER_OPTIONS = listOf(
    "" to "Redondeadas", "soft" to "Suaves", "sharp" to "Rectas",
)

/** Imagen elegida (o no), con «Quitar» siempre en el mismo sitio. */
@Composable
private fun ImageRow(title: String, dataUrl: String, enabled: Boolean, onPick: () -> Unit, onClear: () -> Unit) {
    val bitmap = remember(dataUrl) { dataUrl.takeIf { it.isNotBlank() }?.let(::dataUrlToBitmap) }
    BendeySettingsRow(
        title = title,
        subtitle = if (dataUrl.isBlank()) "Opcional. Toca para elegir una imagen." else "Toca para cambiarla.",
        onClick = onPick,
        enabled = enabled,
        trailing = {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                )
            }
            if (dataUrl.isNotBlank()) {
                BendeyTextButton(text = "Quitar", onClick = onClear, enabled = enabled, textColor = BendeyColors.ErrorText)
            }
        },
    )
}

@Composable
private fun ThemePreview(colorHex: String, backgroundDataUrl: String?, isGlass: Boolean) {
    val accent = parseHexColorOrNull(colorHex) ?: BendeyColors.Primary

    Column {
        Text("Vista previa", style = MaterialTheme.typography.labelMedium, color = BendeyColors.OnSurfaceVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, BendeyColors.Outline, RoundedCornerShape(16.dp)),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (backgroundDataUrl == null) accent.copy(alpha = 0.08f) else Color(0xFF1A1A1A),
                        ),
                ) {
                    val previewBitmap = remember(backgroundDataUrl) { backgroundDataUrl?.let(::dataUrlToBitmap) }
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(72.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(BendeySpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("M", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Tu Restaurante",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (backgroundDataUrl != null) Color.White else BendeyColors.OnSurface,
                            )
                            Text(
                                "Menú digital",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (backgroundDataUrl != null) Color.White.copy(alpha = 0.8f) else BendeyColors.OnSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(50))
                                .background(accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(accent.copy(alpha = 0.04f))
                        .padding(BendeySpacing.sm),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isGlass && backgroundDataUrl != null) Color.White.copy(alpha = 0.7f) else Color.White,
                            )
                            .border(1.dp, BendeyColors.Outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(BendeySpacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.18f)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(width = 96.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(BendeyColors.OnSurfaceVariant.copy(alpha = 0.25f)))
                            Box(modifier = Modifier.size(width = 48.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(accent))
                        }
                    }
                }
            }
        }
    }
}

/** Previsualización con datos ficticios de cómo se verá la carta con el diseño actual. */
@Composable
private fun MenuMockPreview(state: MenuDigitalUiState, onClose: () -> Unit) {
    val accent = parseHexColorOrNull(state.previewColorHex) ?: Color(0xFFC9393B)
    val hasBg = state.isCustomTheme && state.backgroundImageBase64.isNotBlank()
    val solid = state.styleVariant == MenuStyleVariant.SOLID
    val cardRadius = when (state.cornerStyle) {
        "sharp" -> 6.dp
        "soft" -> 10.dp
        else -> 18.dp
    }
    val fam = when (state.fontFamily) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.Default
    }
    val vertical = state.cardVariant == "grid" || state.cardVariant == "featured"
    val heroBmp = state.heroImageBase64.takeIf { it.isNotBlank() }?.let { dataUrlToBitmap(it) }
    val bgBmp = if (hasBg) dataUrlToBitmap(state.backgroundImageBase64) else null
    val cardBg = if (solid) Color.White else Color.White.copy(alpha = 0.88f)
    val dummies = listOf(
        Triple("Lomo saltado", 28.5, true),
        Triple("Ceviche clásico", 32.0, true),
        Triple("Ají de gallina", 24.0, false),
        Triple("Limonada", 15.0, true),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(BendeySpacing.md)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF1A1A1A)),
    ) {
        if (bgBmp != null) {
            Image(
                bitmap = bgBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)))
        } else {
            Box(Modifier.matchParentSize().background(accent.copy(alpha = 0.06f)))
        }

        ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = fam)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(BendeySpacing.md),
                verticalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
            ) {
                Text(
                    "Vista previa (datos de ejemplo)",
                    color = if (bgBmp != null) Color.White else BendeyColors.OnSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
                if (heroBmp != null) {
                    Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(16.dp))) {
                        Image(
                            bitmap = heroBmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)))
                        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                            Text(state.welcomeTitle.ifBlank { "Bienvenido" }, color = Color.White, fontWeight = FontWeight.Bold)
                            if (state.welcomeDescription.isNotBlank()) {
                                Text(state.welcomeDescription, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                } else if (state.welcomeTitle.isNotBlank() || state.welcomeDescription.isNotBlank()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(cardRadius)).background(cardBg).padding(12.dp),
                    ) {
                        if (state.welcomeTitle.isNotBlank()) Text(state.welcomeTitle, fontWeight = FontWeight.Bold)
                        if (state.welcomeDescription.isNotBlank()) {
                            Text(state.welcomeDescription, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
                        }
                    }
                }

                if (vertical) {
                    dummies.chunked(2).forEach { rowItems ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {
                            rowItems.forEach { (name, price, avail) ->
                                MockCard(Modifier.weight(1f), true, name, price, avail, accent, cardBg, cardRadius, state.showPrices, state.showStockBadges)
                            }
                            if (rowItems.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                } else {
                    dummies.forEach { (name, price, avail) ->
                        MockCard(Modifier.fillMaxWidth(), false, name, price, avail, accent, cardBg, cardRadius, state.showPrices, state.showStockBadges)
                    }
                }

                BendeyTextButton(text = "Cerrar", onClick = onClose, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun MockCard(
    modifier: Modifier,
    vertical: Boolean,
    name: String,
    price: Double,
    available: Boolean,
    accent: Color,
    cardBg: Color,
    radius: androidx.compose.ui.unit.Dp,
    showPrices: Boolean,
    showStock: Boolean,
) {
    val outOfStock = showStock && !available
    val priceText = "${Money.prefix()}${"%.2f".format(price)}"
    val badge: @Composable () -> Unit = {
        if (outOfStock) {
            Text(
                "Agotado",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(4.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
    if (vertical) {
        Column(modifier.clip(RoundedCornerShape(radius)).background(cardBg)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Text(name.take(1), color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Box(Modifier.align(Alignment.TopStart)) { badge() }
            }
            Column(Modifier.padding(8.dp)) {
                Text(name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                if (showPrices) Text(priceText, color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            }
        }
    } else {
        Row(modifier.clip(RoundedCornerShape(radius)).background(cardBg).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(radius)).background(accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Text(name.take(1), color = accent, fontWeight = FontWeight.Bold)
                Box(Modifier.align(Alignment.TopStart)) { badge() }
            }
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                if (showPrices) Text(priceText, color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
