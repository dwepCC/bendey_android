package com.bendey.restaurant.feature.ayuda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.tutorials.Tutorial
import com.bendey.restaurant.core.domain.tutorials.TutorialCourse
import com.bendey.restaurant.core.domain.tutorials.TutorialsRepository
import com.bendey.restaurant.core.domain.tutorials.coursesOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TutorialesUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val courses: List<TutorialCourse> = emptyList(),
    val seen: Set<String> = emptySet(),
    val query: String = "",
    val playing: Tutorial? = null,
) {
    /** Orden de estudio: curso por curso. */
    val lessons: List<Tutorial> get() = courses.flatMap { it.lessons }
    val next: Tutorial?
        get() = lessons.let { l -> l.indexOf(playing).takeIf { it >= 0 }?.let { l.getOrNull(it + 1) } }
}

@HiltViewModel
class TutorialesViewModel @Inject constructor(private val repository: TutorialsRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(TutorialesUiState())
    val uiState: StateFlow<TutorialesUiState> = _uiState.asStateFlow()

    init {
        load()
        viewModelScope.launch { repository.seen.collect { s -> _uiState.update { it.copy(seen = s) } } }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            when (val r = repository.list()) {
                is AppResult.Success -> _uiState.update { it.copy(loading = false, courses = coursesOf(r.data)) }
                is AppResult.Error -> _uiState.update { it.copy(loading = false, error = r.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun setQuery(q: String) = _uiState.update { it.copy(query = q) }
    fun play(v: Tutorial?) = _uiState.update { it.copy(playing = v) }
    fun setSeen(v: Tutorial, value: Boolean) {
        viewModelScope.launch { repository.setSeen(v.youtubeId, value) }
    }
}
