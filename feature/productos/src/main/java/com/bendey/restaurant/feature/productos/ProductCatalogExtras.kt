package com.bendey.restaurant.feature.productos

import com.bendey.restaurant.core.ui.components.BendeySwitchRow
import com.bendey.restaurant.core.ui.components.BendeyCompactIconButton
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.key
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.UploadFile
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.ModifierGroup
import com.bendey.restaurant.core.domain.catalog.ProductPresentation
import com.bendey.restaurant.core.domain.catalog.resolvePublicAssetUrl
import com.bendey.restaurant.core.domain.products.ProductFormInput
import com.bendey.restaurant.core.ui.components.BendeyNumberField
import com.bendey.restaurant.core.ui.components.BendeyTextField
import java.io.ByteArrayOutputStream

@Composable
fun ProductImageSection(
    form: ProductFormInput,
    tenantBaseUrl: String?,
    onImagePicked: (ByteArray, String) -> Unit,
) {
    val context = LocalContext.current
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val bytes = readBytes(context, it) ?: return@let
            val mime = context.contentResolver.getType(it) ?: "image/jpeg"
            onImagePicked(bytes, mime)
        }
    }
    val displayUrl = when {
        form.pendingImageBytes != null -> null
        !form.imageUrl.isNullOrBlank() -> resolvePublicAssetUrl(tenantBaseUrl, form.imageUrl)
        else -> null
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
    ) {
        if (form.pendingImageBytes != null) {
            Text("Foto lista", style = MaterialTheme.typography.bodySmall, color = BendeyColors.Primary)
        } else if (displayUrl != null) {
            AsyncImage(
                model = displayUrl,
                contentDescription = null,
                modifier = Modifier.size(72.dp).clip(BendeyShapeTokens.xs),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(Icons.Default.Image, contentDescription = null, tint = BendeyColors.OnSurfaceVariant, modifier = Modifier.size(48.dp))
        }
        BendeyTextButton(
            text = if (form.pendingImageBytes != null || displayUrl != null) "Cambiar foto" else "Agregar foto",
            onClick = { imageLauncher.launch("image/*") },
        )
    }
}

@Composable
fun ProductPresentationsSection(
    presentations: List<ProductPresentation>,
    onChange: (List<ProductPresentation>) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        Text(
            "Si se vende en varios tamaños, cada uno con su precio.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
        presentations.forEachIndexed { index, presentation ->
            // Sin clave, al quitar una fila el precio escrito se quedaría pegado en la de abajo.
            key(presentations.size, index) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BendeyTextField(
                        presentation.name,
                        { value -> onChange(presentations.mapIndexed { i, p -> if (i == index) p.copy(name = value) else p }) },
                        "Tamaño",
                        modifier = Modifier.weight(1f),
                    )
                    BendeyNumberField(
                        presentation.salePrice,
                        { value -> onChange(presentations.mapIndexed { i, p -> if (i == index) p.copy(salePrice = value) else p }) },
                        "Precio",
                        minDecimals = 2,
                        blankWhenZero = true,
                        placeholder = "0.00",
                        modifier = Modifier.weight(0.7f),
                    )
                    BendeyCompactIconButton(
                        onClick = { onChange(presentations.filterIndexed { i, _ -> i != index }) },
                        icon = Icons.Default.Delete,
                        contentDescription = "Quitar tamaño",
                        tint = BendeyColors.Error,
                    )
                }
            }
        }
        BendeyTextButton(
            text = "Agregar tamaño",
            onClick = { onChange(presentations + ProductPresentation(name = "", salePrice = 0.0)) },
        )
    }
}

@Composable
fun ProductModifiersSection(
    groups: List<ModifierGroup>,
    selectedIds: List<Int>,
    onToggle: (Int) -> Unit,
) {
    if (groups.isEmpty()) {
        Text(
            "Todavía no tienes grupos. Créalos en «Modificadores» y vuelve para marcarlos aquí.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        groups.forEach { group ->
            val count = group.options.size
            BendeySwitchRow(
                label = "${group.name} · $count opcion${if (count == 1) "" else "es"}${if (group.required) " · obligatorio" else ""}",
                checked = group.id in selectedIds,
                onCheckedChange = { onToggle(group.id) },
            )
        }
    }
}

private fun readBytes(context: Context, uri: Uri): ByteArray? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
        ByteArrayOutputStream().apply { input.copyTo(this) }.toByteArray()
    }
}.getOrNull()

private const val EXCEL_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
