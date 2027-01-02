package com.bendey.restaurant.core.ui.checkout

import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.billing.ReceiptPdfFormat
import com.bendey.restaurant.core.ui.layout.BendeyNavigationBarScrim
import com.bendey.restaurant.core.ui.layout.bendeyHorizontalSafeInsetsPadding
import com.bendey.restaurant.core.ui.layout.bendeyTopSystemInsetsPadding
import java.io.File
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface PdfPages {
    data object Loading : PdfPages
    data object Failed : PdfPages
    data class Ready(val pages: List<ImageBitmap>) : PdfPages
}

/** El PDF del comprobante dentro de la app, el mismo que se envía. Se acerca con dos dedos. */
@Composable
internal fun ReceiptPdfViewer(
    saleNumber: String,
    format: ReceiptPdfFormat,
    onFormatChange: (ReceiptPdfFormat) -> Unit,
    loadPdf: suspend (ReceiptPdfFormat) -> File?,
    onDismiss: () -> Unit,
) {
    var pages by remember { mutableStateOf<PdfPages>(PdfPages.Loading) }
    LaunchedEffect(format) {
        pages = PdfPages.Loading
        pages = loadPdf(format)?.let { renderPdf(it) } ?: PdfPages.Failed
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let {
                WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = true
            }
        }
        Surface(modifier = Modifier.fillMaxSize(), color = BendeyColors.Surface) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bendeyTopSystemInsetsPadding()
                        .bendeyHorizontalSafeInsetsPadding()
                        .padding(start = BendeySpacing.s16, end = BendeySpacing.s4),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s8),
                ) {
                    Text(
                        saleNumber,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    ReceiptFormatChips(format, onFormatChange)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Cerrar") }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(BendeyColors.Background),
                    contentAlignment = Alignment.Center,
                ) {
                    when (val current = pages) {
                        PdfPages.Loading -> CircularProgressIndicator()
                        PdfPages.Failed -> Text(
                            "No se pudo preparar el comprobante. Cierra e inténtalo otra vez.",
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(BendeySpacing.s24),
                        )
                        is PdfPages.Ready -> PdfPageList(current.pages, ticket = format == ReceiptPdfFormat.TICKET)
                    }
                }
                BendeyNavigationBarScrim()
            }
        }
    }
}

@Composable
private fun PdfPageList(pages: List<ImageBitmap>, ticket: Boolean) {
    var zoom by remember(pages) { mutableFloatStateOf(1f) }
    val pinch = rememberTransformableState { change, _, _ -> zoom = (zoom * change).coerceIn(1f, 4f) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // El ticket no se estira en una tableta: se ve cerca de su tamaño real.
        val base = min(maxWidth - BendeySpacing.s24, if (ticket) 420.dp else 900.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .transformable(pinch, canPan = { false })
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = this@BoxWithConstraints.maxWidth)
                    .padding(vertical = BendeySpacing.s12),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12),
            ) {
                pages.forEachIndexed { index, page ->
                    Image(
                        bitmap = page,
                        contentDescription = "Página ${index + 1} del comprobante",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.width(base * zoom).background(Color.White),
                    )
                }
            }
        }
    }
}

private const val PAGE_WIDTH_PX = 1400
private const val PAGE_MAX_HEIGHT_PX = 7000

private suspend fun renderPdf(file: File): PdfPages = withContext(Dispatchers.IO) {
    runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { pdf ->
                PdfPages.Ready(
                    (0 until pdf.pageCount).map { index ->
                        pdf.openPage(index).use { page ->
                            // Un ticket muy largo se dibuja más angosto para no agotar la memoria.
                            val scale = min(PAGE_WIDTH_PX / page.width.toFloat(), PAGE_MAX_HEIGHT_PX / page.height.toFloat())
                            val bitmap = Bitmap.createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(1),
                                (page.height * scale).toInt().coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888,
                            )
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap.asImageBitmap()
                        }
                    },
                )
            }
        }
    }.getOrDefault(PdfPages.Failed)
}
