package com.bendey.restaurant.feature.ayuda

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.tutorials.Tutorial
import com.bendey.restaurant.core.domain.tutorials.TutorialCourse
import com.bendey.restaurant.core.domain.tutorials.groupTutorials
import com.bendey.restaurant.core.domain.tutorials.nextLesson
import com.bendey.restaurant.core.ui.components.BendeyEmptyState
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar
import com.bendey.restaurant.core.ui.components.BendeySearchField
import com.bendey.restaurant.core.ui.components.BendeySecondaryButton
import com.bendey.restaurant.core.ui.components.BendeySpinner
import com.bendey.restaurant.core.ui.components.BendeySpinnerSize
import com.bendey.restaurant.core.ui.layout.rememberBendeyLazyListContentPadding

/** Tutoriales en video, organizados como una academia: cursos → clases, con avance. */
@Composable
fun TutorialesScreen(onBack: () -> Unit = {}, viewModel: TutorialesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playing = state.playing
    BackHandler(enabled = playing != null) { viewModel.play(null) }

    Column(Modifier.fillMaxSize()) {
        BendeyScreenToolbar(
            title = playing?.group ?: "Aprende a usar Bendey Resto",
            subtitle = if (playing == null) "Cursos cortos, clases de uno o dos minutos" else null,
            onBack = if (playing != null) ({ viewModel.play(null) }) else onBack,
        )
        when {
            playing != null -> Classroom(state, playing, viewModel::play, viewModel::setSeen)
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BendeySpinner(size = BendeySpinnerSize.Large)
            }
            state.error != null -> BendeyEmptyState(
                title = "No se pudieron cargar los tutoriales",
                description = "Revisa tu conexión a internet.",
                action = { BendeyPrimaryButton(text = "Reintentar", onClick = viewModel::load, fillWidth = false) },
            )
            else -> CourseCatalog(state, viewModel::setQuery, viewModel::play)
        }
    }
}

private fun lessonsLabel(n: Int) = if (n == 1) "1 clase" else "$n clases"

private fun actionLabel(done: Int, total: Int) = when (done) {
    0 -> "Empezar"
    total -> "Repasar"
    else -> "Continuar"
}

@Composable
private fun Progress(done: Int, total: Int, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { if (total == 0) 0f else done / total.toFloat() },
        color = BendeyColors.Success,
        trackColor = BendeyColors.SurfaceVariant,
        drawStopIndicator = {},
        modifier = modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
    )
}

/** Portada: los cursos con su avance. Las clases se ven al entrar a cada uno. */
@Composable
private fun CourseCatalog(state: TutorialesUiState, onQuery: (String) -> Unit, onPlay: (Tutorial) -> Unit) {
    val lessons = state.lessons
    val searching = state.query.isNotBlank()
    BendeySearchField(
        value = state.query,
        onValueChange = onQuery,
        placeholder = "Busca una clase: mesa, caja…",
        modifier = Modifier.padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.xs),
    )
    if (searching) {
        val results = remember(lessons, state.query) { groupTutorials(lessons, state.query).values.flatten() }
        if (results.isEmpty()) {
            BendeyEmptyState(title = "Sin resultados", description = "No hay clases con «${state.query}».")
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = listBottom())) {
                rowItems(results, key = { it.youtubeId }) { v ->
                    LessonRow(v, v.title, v.group, seen = v.youtubeId in state.seen, active = false) { onPlay(v) }
                }
            }
        }
        return
    }
    val done = lessons.count { it.youtubeId in state.seen }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(300.dp),
        contentPadding = PaddingValues(BendeySpacing.md, BendeySpacing.md, BendeySpacing.md, listBottom()),
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
        verticalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "resumen", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
                Text(
                    when (done) {
                        0 -> "Empieza por lo básico y avanza a tu ritmo"
                        lessons.size -> "¡Terminaste todos los cursos!"
                        else -> "Llevas $done de ${lessonsLabel(lessons.size)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Progress(done, lessons.size)
                nextLesson(lessons, state.seen)?.let { v ->
                    BendeyPrimaryButton(
                        text = "${actionLabel(done, lessons.size)}: ${v.title}",
                        onClick = { onPlay(v) },
                        icon = Icons.Default.PlayArrow,
                    )
                }
            }
        }
        gridItemsIndexed(state.courses, key = { _, c -> c.title }) { i, course ->
            CourseCard(i + 1, course, state.seen) { nextLesson(course.lessons, state.seen)?.let(onPlay) }
        }
    }
}

@Composable
private fun CourseCard(number: Int, course: TutorialCourse, seen: Set<String>, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val done = course.seenCount(seen)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, BendeyColors.Outline.copy(alpha = 0.4f), shape)
            .clickable(role = Role.Button, onClickLabel = actionLabel(done, course.lessons.size), onClick = onClick),
    ) {
        Row(
            Modifier.fillMaxWidth().background(BendeyColors.Rest900).padding(BendeySpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
        ) {
            Box(
                Modifier.size(44.dp).background(BendeyColors.OnPrimary, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BendeyColors.Rest900)
            }
            Column(Modifier.weight(1f)) {
                Text(course.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = BendeyColors.OnPrimary)
                Text(
                    "${lessonsLabel(course.lessons.size)} · ${course.minutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnPrimary.copy(alpha = 0.85f),
                )
            }
            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = BendeyColors.OnPrimary, modifier = Modifier.size(28.dp))
        }
        Column(Modifier.padding(BendeySpacing.md), verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            Text(
                course.lessons.joinToString(" · ") { it.title },
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Progress(done, course.lessons.size)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("$done de ${course.lessons.size} vistas", style = MaterialTheme.typography.labelMedium, color = BendeyColors.OnSurfaceVariant)
                Text(
                    actionLabel(done, course.lessons.size),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = BendeyColors.Primary,
                )
            }
        }
    }
}

@Composable
private fun LessonRow(video: Tutorial, title: String, subtitle: String?, seen: Boolean, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(if (active) BendeyColors.PrimaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClickLabel = "Ver clase", onClick = onClick)
            .semantics { selected = active }
            .heightIn(min = BendeySpacing.touchTarget)
            .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
    ) {
        Icon(
            when {
                seen -> Icons.Default.CheckCircle
                active -> Icons.Default.PlayCircle
                else -> Icons.Default.RadioButtonUnchecked
            },
            contentDescription = if (seen) "Vista" else null,
            tint = when {
                seen -> BendeyColors.Success
                active -> BendeyColors.Primary
                else -> BendeyColors.Outline
            },
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
        }
        Text(video.duration, style = MaterialTheme.typography.labelSmall, color = BendeyColors.OnSurfaceVariant)
    }
}

/** Aula: el video y el temario. En pantalla ancha van lado a lado; en celular, el temario queda debajo. */
@Composable
private fun Classroom(state: TutorialesUiState, video: Tutorial, onPlay: (Tutorial) -> Unit, onSeen: (Tutorial, Boolean) -> Unit) {
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    // Se despliega un curso a la vez; al pasar de curso se abre el nuevo.
    var openCourse by remember(video.group) { mutableStateOf<String?>(video.group) }
    val toggle: (String) -> Unit = { openCourse = if (openCourse == it) null else it }

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(bottom = listBottom())) {
                item(key = "video") { LessonDetail(state, video, onPlay, onSeen) }
            }
            LazyColumn(Modifier.width(320.dp).fillMaxHeight(), contentPadding = PaddingValues(bottom = listBottom())) { syllabus(state, video, openCourse, toggle, onPlay) }
        }
    } else {
        // El video queda fijo arriba: al bajar por el temario no se corta la reproducción.
        Column(Modifier.fillMaxSize()) {
            LessonVideo(video, onSeen)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = listBottom())) {
                item(key = "detalle") { LessonInfo(state, video, onPlay, onSeen) }
                syllabus(state, video, openCourse, toggle, onPlay)
            }
        }
    }
}

private fun LazyListScope.syllabus(
    state: TutorialesUiState,
    video: Tutorial,
    openCourse: String?,
    onToggle: (String) -> Unit,
    onPlay: (Tutorial) -> Unit,
) {
    state.courses.forEachIndexed { i, course ->
        val open = course.title == openCourse
        item(key = "c-${course.title}") {
            Row(
                Modifier.fillMaxWidth().background(BendeyColors.SurfaceVariant)
                    .clickable(role = Role.Button, onClickLabel = if (open) "Cerrar curso" else "Ver clases") { onToggle(course.title) }
                    .padding(horizontal = BendeySpacing.md, vertical = BendeySpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${i + 1}. ${course.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${course.seenCount(state.seen)} de ${course.lessons.size} vistas · ${course.minutes} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = BendeyColors.OnSurfaceVariant,
                    )
                }
                Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = BendeyColors.OnSurfaceVariant)
            }
        }
        if (open) {
            itemsIndexed(course.lessons, key = { _, v -> v.youtubeId }) { n, v ->
                LessonRow(v, "${n + 1}. ${v.title}", null, seen = v.youtubeId in state.seen, active = v == video) { onPlay(v) }
            }
        }
    }
}

@Composable
private fun LessonDetail(state: TutorialesUiState, video: Tutorial, onPlay: (Tutorial) -> Unit, onSeen: (Tutorial, Boolean) -> Unit) {
    Column {
        LessonVideo(video, onSeen)
        LessonInfo(state, video, onPlay, onSeen)
    }
}

@Composable
private fun LessonVideo(video: Tutorial, onSeen: (Tutorial, Boolean) -> Unit) {
    // En horizontal el video no debe pasar del alto visible.
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
    Box(Modifier.fillMaxWidth().padding(horizontal = BendeySpacing.md), contentAlignment = Alignment.Center) {
        key(video.youtubeId) {
            YoutubePlayer(video, Modifier.heightIn(max = maxHeight).aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))) { onSeen(video, true) }
        }
    }
}

@Composable
private fun LessonInfo(state: TutorialesUiState, video: Tutorial, onPlay: (Tutorial) -> Unit, onSeen: (Tutorial, Boolean) -> Unit) {
    val context = LocalContext.current
    val seen = video.youtubeId in state.seen
    Column(Modifier.padding(BendeySpacing.md), verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        Text(video.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(video.description, style = MaterialTheme.typography.bodyMedium, color = BendeyColors.OnSurfaceVariant)
        state.next?.let { n ->
            BendeyPrimaryButton(
                text = "Siguiente: ${n.title}",
                onClick = { onSeen(video, true); onPlay(n) },
                icon = Icons.Default.PlayArrow,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            BendeySecondaryButton(
                text = if (seen) "Vista" else "Marcar vista",
                onClick = { onSeen(video, !seen) },
                icon = if (seen) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                modifier = Modifier.weight(1f),
            )
            BendeySecondaryButton(
                text = "YouTube",
                onClick = { context.openLink(video.watchUrl) },
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private const val ENDED_TITLE = "bendey-clase-terminada"

/** La barra inferior y su botón «+» van por encima de la lista: sin este espacio tapan la última clase. */
@Composable
private fun listBottom(): Dp = rememberBendeyLazyListContentPadding(includeBottomBar = true).calculateBottomPadding()

/** Reproductor de YouTube incrustado. YouTube exige saber qué sitio lo muestra: por eso la página base es bendey.cloud. */
@Composable
private fun YoutubePlayer(video: Tutorial, modifier: Modifier, onEnded: () -> Unit) {
    val ended by rememberUpdatedState(onEnded)
    val activity = LocalContext.current.findActivity()
    var exitFullscreen by remember { mutableStateOf<(() -> Unit)?>(null) }
    BackHandler(enabled = exitFullscreen != null) { exitFullscreen?.invoke() }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = object : WebViewClient() {
                    // Los enlaces del reproductor (título, «Ver en YouTube») se abren fuera, no dentro del recuadro.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        ctx.openLink(request.url.toString())
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    private var full: View? = null

                    // La página de abajo cambia su título cuando el reproductor avisa que terminó.
                    override fun onReceivedTitle(view: WebView, title: String?) {
                        if (title == ENDED_TITLE) ended()
                    }

                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        val decor = activity?.window?.decorView as? ViewGroup ?: return callback.onCustomViewHidden()
                        view.setBackgroundColor(android.graphics.Color.BLACK)
                        decor.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                        full = view
                        exitFullscreen = { callback.onCustomViewHidden() }
                    }

                    override fun onHideCustomView() {
                        full?.let { (it.parent as? ViewGroup)?.removeView(it) }
                        full = null
                        exitFullscreen = null
                    }
                }
                loadDataWithBaseURL(
                    "https://bendey.cloud/",
                    """<html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head>
                    <body style="margin:0;background:#000"><iframe src="${video.embedUrl}" width="100%" height="100%"
                    style="position:fixed;inset:0;border:0" allow="autoplay; encrypted-media; fullscreen" allowfullscreen
                    referrerpolicy="strict-origin-when-cross-origin"></iframe>
                    <script>
                    var yt="https://www.youtube-nocookie.com",f=document.querySelector("iframe");
                    f.onload=function(){f.contentWindow.postMessage('{"event":"listening"}',yt)};
                    addEventListener("message",function(e){if(e.origin!==yt)return;try{var m=JSON.parse(e.data);
                    if((m.event==="onStateChange"&&m.info===0)||(m.info&&m.info.playerState===0))document.title="$ENDED_TITLE"}catch(x){}});
                    </script></body></html>""",
                    "text/html",
                    "utf-8",
                    null,
                )
            }
        },
        // Sin esto el audio sigue sonando al salir del video.
        onRelease = {
            exitFullscreen?.invoke()
            it.stopLoading()
            it.loadUrl("about:blank")
            it.destroy()
        },
    )
}

internal fun Context.openLink(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
