package app.rehla.data.repo

import app.rehla.data.local.FavoriteReciterEntity
import app.rehla.data.local.FavoriteSurahEntity
import app.rehla.data.local.FavoriteTrackEntity
import app.rehla.data.local.HistoryEntity
import app.rehla.data.local.LibraryDao
import app.rehla.data.local.PlaylistEntity
import app.rehla.data.local.PlaylistItemEntity
import app.rehla.data.local.ProgressEntity
import app.rehla.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepository @Inject constructor(private val dao: LibraryDao) {
    private fun now() = System.currentTimeMillis()

    val favoriteReciterIds: Flow<List<String>> = dao.favoriteReciters().map { l -> l.map { it.reciterId } }
    val favoriteSurahIds: Flow<List<Int>> = dao.favoriteSurahs().map { l -> l.map { it.surahId } }
    val favoriteTracks: Flow<List<Track>> = dao.favoriteTracks().map { l -> l.map { Track(it.recordingId, it.surahId) } }

    suspend fun setFavoriteReciter(id: String, fav: Boolean) =
        if (fav) dao.addFavoriteReciter(FavoriteReciterEntity(id, now())) else dao.removeFavoriteReciter(id)

    suspend fun setFavoriteSurah(id: Int, fav: Boolean) =
        if (fav) dao.addFavoriteSurah(FavoriteSurahEntity(id, now())) else dao.removeFavoriteSurah(id)

    suspend fun setFavoriteTrack(t: Track, fav: Boolean) =
        if (fav) dao.addFavoriteTrack(FavoriteTrackEntity(t.recordingId, t.surahId, now()))
        else dao.removeFavoriteTrack(t.recordingId, t.surahId)

    // Playlists
    val playlists: Flow<List<PlaylistEntity>> = dao.playlists()
    val playlistCounts: Flow<Map<Long, Int>> = dao.allPlaylistItems().map { items ->
        items.groupingBy { it.playlistId }.eachCount()
    }
    fun playlist(id: Long) = dao.playlist(id)
    fun playlistItems(id: Long) = dao.playlistItems(id)

    suspend fun createPlaylist(name: String): Long =
        dao.insertPlaylist(PlaylistEntity(name = name.trim(), createdAt = now(), updatedAt = now()))
    suspend fun renamePlaylist(id: Long, name: String) = dao.renamePlaylist(id, name.trim(), now())
    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)

    suspend fun addToPlaylist(id: Long, tracks: List<Track>) {
        var pos = dao.maxPosition(id)
        dao.insertPlaylistItems(tracks.map { PlaylistItemEntity(playlistId = id, recordingId = it.recordingId, surahId = it.surahId, position = ++pos) })
        dao.touchPlaylist(id, now())
    }
    suspend fun removeFromPlaylist(itemId: Long) = dao.deletePlaylistItem(itemId)
    suspend fun movePlaylistItem(playlistId: Long, from: Int, to: Int) {
        val items = dao.playlistItemsOnce(playlistId).toMutableList()
        if (from !in items.indices || to !in items.indices) return
        items.add(to, items.removeAt(from))
        dao.reorder(playlistId, items.map { it.id }, now())
    }

    // History & progress
    fun history(limit: Int = 200): Flow<List<HistoryEntity>> = dao.history(limit)
    /** Most recent first, one entry per track. */
    fun recentTracks(limit: Int = 20): Flow<List<Track>> = dao.history(400).map { h ->
        h.map { Track(it.recordingId, it.surahId) }.distinct().take(limit)
    }
    suspend fun recordPlay(t: Track) {
        dao.insertHistory(HistoryEntity(recordingId = t.recordingId, surahId = t.surahId, playedAt = now()))
        dao.trimHistory(now() - 180L * 24 * 60 * 60 * 1000)
    }
    suspend fun clearHistory() = dao.clearHistory()

    val lastProgress: Flow<ProgressEntity?> = dao.lastProgress()
    suspend fun saveProgress(t: Track, positionMs: Long, durationMs: Long) =
        dao.upsertProgress(ProgressEntity(t.recordingId, t.surahId, positionMs, durationMs, now()))
    suspend fun progress(t: Track): ProgressEntity? = dao.progress(t.recordingId, t.surahId)
}
