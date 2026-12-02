package app.rehla.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Query("SELECT * FROM reciters")
    fun reciters(): Flow<List<ReciterEntity>>

    @Query("SELECT * FROM recordings")
    fun recordings(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun recording(id: String): RecordingEntity?

    @Query("SELECT COUNT(*) FROM reciters")
    suspend fun reciterCount(): Int

    @Query("DELETE FROM recordings WHERE provider = :provider")
    suspend fun deleteRecordings(provider: String)

    @Query("DELETE FROM reciters WHERE id NOT IN (SELECT DISTINCT reciterId FROM recordings)")
    suspend fun deleteOrphanReciters()

    @Upsert suspend fun upsertReciters(items: List<ReciterEntity>)
    @Upsert suspend fun upsertRecordings(items: List<RecordingEntity>)

    @Query("SELECT * FROM reciters WHERE id IN (:ids)")
    suspend fun recitersById(ids: List<String>): List<ReciterEntity>

    /** Replaces one provider's catalogue atomically. Reciter names already set by another provider are kept. */
    @Transaction
    suspend fun replaceProvider(provider: String, reciters: List<ReciterEntity>, recordings: List<RecordingEntity>) {
        deleteRecordings(provider)
        val existing = recitersById(reciters.map { it.id }).associateBy { it.id }
        upsertReciters(reciters.map { r ->
            val e = existing[r.id]
            if (e == null) r else r.copy(
                nameEn = e.nameEn.ifBlank { r.nameEn },
                nameAr = e.nameAr.ifBlank { r.nameAr },
            )
        })
        upsertRecordings(recordings)
        deleteOrphanReciters()
    }
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM favorite_reciters ORDER BY addedAt DESC")
    fun favoriteReciters(): Flow<List<FavoriteReciterEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addFavoriteReciter(e: FavoriteReciterEntity)
    @Query("DELETE FROM favorite_reciters WHERE reciterId = :id") suspend fun removeFavoriteReciter(id: String)

    @Query("SELECT * FROM favorite_surahs ORDER BY addedAt DESC")
    fun favoriteSurahs(): Flow<List<FavoriteSurahEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addFavoriteSurah(e: FavoriteSurahEntity)
    @Query("DELETE FROM favorite_surahs WHERE surahId = :id") suspend fun removeFavoriteSurah(id: Int)

    @Query("SELECT * FROM favorite_tracks ORDER BY addedAt DESC")
    fun favoriteTracks(): Flow<List<FavoriteTrackEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addFavoriteTrack(e: FavoriteTrackEntity)
    @Query("DELETE FROM favorite_tracks WHERE recordingId = :rec AND surahId = :surah")
    suspend fun removeFavoriteTrack(rec: String, surah: Int)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC") fun playlists(): Flow<List<PlaylistEntity>>
    @Query("SELECT * FROM playlists WHERE id = :id") fun playlist(id: Long): Flow<PlaylistEntity?>
    @Insert suspend fun insertPlaylist(p: PlaylistEntity): Long
    @Query("UPDATE playlists SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String, now: Long)
    @Query("UPDATE playlists SET updatedAt = :now WHERE id = :id") suspend fun touchPlaylist(id: Long, now: Long)
    @Query("DELETE FROM playlists WHERE id = :id") suspend fun deletePlaylistRow(id: Long)
    @Query("DELETE FROM playlist_items WHERE playlistId = :id") suspend fun clearPlaylist(id: Long)

    @Transaction
    suspend fun deletePlaylist(id: Long) { clearPlaylist(id); deletePlaylistRow(id) }

    @Query("SELECT * FROM playlist_items WHERE playlistId = :id ORDER BY position")
    fun playlistItems(id: Long): Flow<List<PlaylistItemEntity>>
    @Query("SELECT * FROM playlist_items ORDER BY playlistId, position")
    fun allPlaylistItems(): Flow<List<PlaylistItemEntity>>
    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_items WHERE playlistId = :id")
    suspend fun maxPosition(id: Long): Int
    @Insert suspend fun insertPlaylistItems(items: List<PlaylistItemEntity>)
    @Query("DELETE FROM playlist_items WHERE id = :itemId") suspend fun deletePlaylistItem(itemId: Long)
    @Query("SELECT * FROM playlist_items WHERE playlistId = :id ORDER BY position")
    suspend fun playlistItemsOnce(id: Long): List<PlaylistItemEntity>
    @Query("UPDATE playlist_items SET position = :pos WHERE id = :itemId")
    suspend fun setPosition(itemId: Long, pos: Int)

    @Transaction
    suspend fun reorder(playlistId: Long, orderedItemIds: List<Long>, now: Long) {
        orderedItemIds.forEachIndexed { i, id -> setPosition(id, i) }
        touchPlaylist(playlistId, now)
    }

    // History & progress
    @Insert suspend fun insertHistory(e: HistoryEntity)
    @Query("SELECT * FROM history ORDER BY playedAt DESC LIMIT :limit")
    fun history(limit: Int): Flow<List<HistoryEntity>>
    @Query("DELETE FROM history") suspend fun clearHistory()
    @Query("DELETE FROM history WHERE playedAt < :before") suspend fun trimHistory(before: Long)

    @Upsert suspend fun upsertProgress(e: ProgressEntity)
    @Query("SELECT * FROM progress ORDER BY updatedAt DESC LIMIT 1")
    fun lastProgress(): Flow<ProgressEntity?>
    @Query("SELECT * FROM progress WHERE recordingId = :rec AND surahId = :surah")
    suspend fun progress(rec: String, surah: Int): ProgressEntity?
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY updatedAt DESC") fun all(): Flow<List<DownloadEntity>>
    @Query("SELECT * FROM downloads WHERE recordingId = :rec AND surahId = :surah")
    suspend fun get(rec: String, surah: Int): DownloadEntity?
    @Query("SELECT * FROM downloads WHERE recordingId = :rec AND surahId = :surah")
    fun observe(rec: String, surah: Int): Flow<DownloadEntity?>
    @Query("SELECT * FROM downloads WHERE status = 'Completed'") suspend fun completed(): List<DownloadEntity>
    @Query("SELECT * FROM downloads WHERE status IN ('Queued','Running')") suspend fun pending(): List<DownloadEntity>
    @Upsert suspend fun upsert(e: DownloadEntity)
    @Query("UPDATE downloads SET downloadedBytes = :done, totalBytes = :total, status = :status, error = :error, updatedAt = :now WHERE recordingId = :rec AND surahId = :surah")
    suspend fun update(rec: String, surah: Int, done: Long, total: Long, status: DownloadStatus, error: String?, now: Long)
    @Query("UPDATE downloads SET status = :status, updatedAt = :now WHERE recordingId = :rec AND surahId = :surah")
    suspend fun setStatus(rec: String, surah: Int, status: DownloadStatus, now: Long)
    @Query("DELETE FROM downloads WHERE recordingId = :rec AND surahId = :surah") suspend fun delete(rec: String, surah: Int)
}
