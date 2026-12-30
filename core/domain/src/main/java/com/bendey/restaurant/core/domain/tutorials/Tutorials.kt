package com.bendey.restaurant.core.domain.tutorials

import com.bendey.restaurant.core.domain.model.AppResult
import java.text.Normalizer
import kotlinx.coroutines.flow.Flow

/** Tutorial en video. La lista la da el servidor: un video nuevo aparece sin publicar otra versión. */
data class Tutorial(
    val youtubeId: String,
    val title: String,
    val description: String,
    val group: String,
    val seconds: Int,
) {
    val watchUrl get() = "https://www.youtube.com/watch?v=$youtubeId"
    val thumbUrl get() = "https://i.ytimg.com/vi/$youtubeId/mqdefault.jpg"
    val embedUrl get() = "https://www.youtube-nocookie.com/embed/$youtubeId?autoplay=1&rel=0&playsinline=1&enablejsapi=1"
    val duration get() = "%d:%02d".format(seconds / 60, seconds % 60)
}

interface TutorialsRepository {
    suspend fun list(): AppResult<List<Tutorial>>

    /** Clases ya vistas en este equipo (códigos de YouTube). */
    val seen: Flow<Set<String>>
    suspend fun setSeen(youtubeId: String, value: Boolean)
}

/** Curso: un grupo de clases en el orden del servidor. */
data class TutorialCourse(val title: String, val lessons: List<Tutorial>) {
    val minutes: Int get() = maxOf(1, (lessons.sumOf { it.seconds } + 59) / 60)
    fun seenCount(seen: Set<String>): Int = lessons.count { it.youtubeId in seen }
}

fun coursesOf(list: List<Tutorial>): List<TutorialCourse> = groupTutorials(list, "").map { TutorialCourse(it.key, it.value) }

/** Por dónde seguir: la primera clase sin ver; si ya las vio todas, la primera. */
fun nextLesson(lessons: List<Tutorial>, seen: Set<String>): Tutorial? =
    lessons.firstOrNull { it.youtubeId !in seen } ?: lessons.firstOrNull()

private fun plain(s: String) =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

/** Filtra por palabras (sin importar tildes) y agrupa respetando el orden del servidor. */
fun groupTutorials(list: List<Tutorial>, query: String): Map<String, List<Tutorial>> {
    val words = plain(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
    return list.filter { v ->
        val text = plain("${v.title} ${v.description} ${v.group}")
        words.all { it in text }
    }.groupBy { it.group }
}
