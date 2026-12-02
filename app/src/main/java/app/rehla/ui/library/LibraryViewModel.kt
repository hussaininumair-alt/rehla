package app.rehla.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rehla.data.local.HistoryEntity
import app.rehla.data.local.PlaylistEntity
import app.rehla.data.local.PlaylistItemEntity
import app.rehla.data.model.Track
import app.rehla.data.repo.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(private val library: LibraryRepository) : ViewModel() {
    val playlistCounts: StateFlow<Map<Long, Int>> = library.playlistCounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    val recent: StateFlow<List<Track>> = library.recentTracks(10).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val history: StateFlow<List<HistoryEntity>> = library.history(300).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun clearHistory() = viewModelScope.launch { library.clearHistory() }
}

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    private val library: LibraryRepository,
    savedState: SavedStateHandle,
) : ViewModel() {
    val id: Long = savedState.get<Long>("id") ?: 0L
    val playlist: StateFlow<PlaylistEntity?> = library.playlist(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val items: StateFlow<List<PlaylistItemEntity>> = library.playlistItems(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun rename(name: String) = viewModelScope.launch { library.renamePlaylist(id, name) }
    fun delete() = viewModelScope.launch { library.deletePlaylist(id) }
    fun remove(itemId: Long) = viewModelScope.launch { library.removeFromPlaylist(itemId) }
    fun move(from: Int, to: Int) = viewModelScope.launch { library.movePlaylistItem(id, from, to) }
}
