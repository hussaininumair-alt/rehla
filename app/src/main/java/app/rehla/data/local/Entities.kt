package app.rehla.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "reciters")
data class ReciterEntity(
    @PrimaryKey val id: String,
    val nameEn: String,
    val nameAr: String,
)

@Entity(tableName = "recordings", indices = [Index("reciterId")])
data class RecordingEntity(
    @PrimaryKey val id: String,
    val reciterId: String,
    val provider: String,
    val providerRecordingId: String,
    val riwayahKey: String,
    val riwayahEn: String,
    val riwayahAr: String,
    val style: String,
    val labelEn: String,
    val labelAr: String,
    /** Comma-separated Surah numbers. */
    val surahs: String,
    val server: String,
    val downloadPolicy: String,
)

@Entity(tableName = "favorite_reciters")
data class FavoriteReciterEntity(@PrimaryKey val reciterId: String, val addedAt: Long)

@Entity(tableName = "favorite_surahs")
data class FavoriteSurahEntity(@PrimaryKey val surahId: Int, val addedAt: Long)

@Entity(tableName = "favorite_tracks", primaryKeys = ["recordingId", "surahId"])
data class FavoriteTrackEntity(val recordingId: String, val surahId: Int, val addedAt: Long)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "playlist_items", indices = [Index("playlistId")])
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val recordingId: String,
    val surahId: Int,
    val position: Int,
)

@Entity(tableName = "history", indices = [Index("playedAt")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordingId: String,
    val surahId: Int,
    val playedAt: Long,
)

@Entity(tableName = "progress", primaryKeys = ["recordingId", "surahId"], indices = [Index("updatedAt")])
data class ProgressEntity(
    val recordingId: String,
    val surahId: Int,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
)

enum class DownloadStatus { Queued, Running, Paused, Completed, Failed }

@Entity(tableName = "downloads", primaryKeys = ["recordingId", "surahId"], indices = [Index("reciterId"), Index("status")])
data class DownloadEntity(
    val recordingId: String,
    val surahId: Int,
    val reciterId: String,
    val url: String,
    val filePath: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: DownloadStatus,
    val error: String?,
    val createdAt: Long,
    val updatedAt: Long,
)
