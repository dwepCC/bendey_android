package com.bendey.restaurant.feature.ayuda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.domain.announcements.Announcement
import com.bendey.restaurant.core.domain.announcements.AnnouncementsRepository
import com.bendey.restaurant.core.domain.announcements.nextPopup
import com.bendey.restaurant.core.domain.model.AppResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AvisosUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val items: List<Announcement> = emptyList(),
    val open: Announcement? = null,
)

/** Sirve a la pantalla «Avisos» y al aviso que se abre solo; cada una tiene su propia copia. */
@HiltViewModel
class AvisosViewModel @Inject constructor(private val repository: AnnouncementsRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(AvisosUiState())
    val uiState: StateFlow<AvisosUiState> = _uiState.asStateFlow()

    // Respaldo por si no se pudo guardar en el servidor: no lo repite mientras la app siga abierta.
    private val closed = mutableSetOf<Long>()
    private var loadedAt = 0L

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, failed = false) }
            fetch()
        }
    }

    private suspend fun fetch() {
        when (val r = repository.list()) {
            is AppResult.Success -> {
                loadedAt = System.currentTimeMillis()
                _uiState.update { it.copy(loading = false, failed = false, items = r.data) }
            }
            is AppResult.Error -> _uiState.update { it.copy(loading = false, failed = true) }
            AppResult.Loading -> Unit
        }
    }

    /** Se llama al llegar a una pantalla tranquila: abre el aviso más nuevo sin ver, si lo hay. */
    suspend fun showPending() {
        if (loadedAt == 0L || System.currentTimeMillis() - loadedAt > REFRESH_MS) fetch()
        _uiState.update { s -> if (s.open == null) s.copy(open = nextPopup(s.items, closed)) else s }
    }

    fun open(item: Announcement) = _uiState.update { it.copy(open = item) }

    fun close() {
        val item = _uiState.value.open ?: return
        closed += item.id
        _uiState.update { s ->
            s.copy(open = null, items = s.items.map { if (it.id == item.id) it.copy(read = true, popup = false) else it })
        }
        if (!item.read) viewModelScope.launch { repository.markRead(item.id) }
    }

    private companion object {
        const val REFRESH_MS = 30 * 60_000L
    }
}
