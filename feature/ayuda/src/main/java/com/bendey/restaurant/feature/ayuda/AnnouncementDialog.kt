package com.bendey.restaurant.feature.ayuda

import android.animation.ValueAnimator
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.announcements.Announcement
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import kotlinx.coroutines.delay
import kotlin.random.Random

/** Deja que la pantalla termine de cargar y que salgan antes los avisos del plan o de la clave. */
private const val SETTLE_MS = 1_500L

/** Alto mínimo de la página del aviso (dp), el mismo que le pone el servidor. */
private const val MIN_PAGE_HEIGHT = 320

/**
 * Abre solo el aviso más nuevo que este usuario no ha visto. Únicamente decide al llegar a una pantalla
 * ([route]) y con [quiet] en verdadero, para no aparecer mientras alguien atiende, cobra o cocina.
 */
@Composable
fun AnnouncementPopup(route: String?, quiet: Boolean, viewModel: AvisosViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(route, quiet) {
        if (!quiet) return@LaunchedEffect
        delay(SETTLE_MS)
        viewModel.showPending()
    }
    state.open?.let { AnnouncementDialog(it, viewModel::close) }
}

@Composable
fun AnnouncementDialog(item: Announcement, onClose: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(BendeySpacing.md), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .semantics { paneTitle = "Aviso de Bendey" },
            ) {
                // Se encoge si el aviso es largo (se desliza por dentro): el botón queda siempre a la vista.
                AnnouncementPage(item, Modifier.fillMaxWidth().weight(1f, fill = false))
                BendeyPrimaryButton(
                    text = item.buttonLabel.ifBlank { "Entendido" },
                    onClick = {
                        if (item.buttonUrl.isNotBlank()) context.openLink(item.buttonUrl)
                        onClose()
                    },
                    modifier = Modifier.padding(BendeySpacing.md),
                )
            }
        }
        if (item.isParty) Confetti()
    }
}

/** Sin JavaScript, sin archivos locales y sin navegar dentro: el contenido no puede tocar la aplicación. */
@Composable
private fun AnnouncementPage(item: Announcement, modifier: Modifier) {
    // Alto fijo, medido al cargar: con «según el contenido» el visor reserva el espacio pero no pinta nada.
    var height by remember(item.id) { mutableStateOf(MIN_PAGE_HEIGHT) }
    AndroidView(
        modifier = modifier.height(height.dp).semantics { contentDescription = "${item.title}. ${item.summary}" },
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        view.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
                            override fun onComplete(requestId: Long) {
                                height = maxOf(MIN_PAGE_HEIGHT, view.contentHeight)
                            }
                        })
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        ctx.openLink(request.url.toString())
                        return true
                    }
                }
                loadDataWithBaseURL(null, item.document, "text/html", "utf-8", null)
            }
        },
        onRelease = { it.destroy() },
    )
}

private class Piece(val x: Float, val start: Float, val turns: Int, val width: Float, val color: Color)

private val CONFETTI_COLORS = listOf(0xFFFBBF24, 0xFFF472B6, 0xFF34D399, 0xFF60A5FA, 0xFFF87171, 0xFFFFFFFF).map(::Color)

/** Papelitos cayendo. No reciben toques y no aparecen si el equipo tiene las animaciones apagadas. */
@Composable
private fun Confetti() {
    if (!ValueAnimator.areAnimatorsEnabled()) return
    val pieces = remember {
        List(70) { i ->
            Piece(Random.nextFloat(), Random.nextFloat(), Random.nextInt(1, 4), 6f + Random.nextFloat() * 6f, CONFETTI_COLORS[i % CONFETTI_COLORS.size])
        }
    }
    val time by rememberInfiniteTransition(label = "confetti").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6_000, easing = LinearEasing), RepeatMode.Restart),
        label = "confetti",
    )
    Canvas(Modifier.fillMaxSize()) {
        val h = 14.dp.toPx()
        pieces.forEach { p ->
            val t = (time + p.start) % 1f
            val w = p.width.dp.toPx()
            val pos = Offset(p.x * size.width, t * (size.height + 2 * h) - h)
            rotate(360f * p.turns * t, pivot = Offset(pos.x + w / 2, pos.y + h / 2)) { drawRect(p.color, pos, Size(w, h)) }
        }
    }
}
