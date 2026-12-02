package app.rehla.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun fromStatus(s: DownloadStatus): String = s.name
    @TypeConverter fun toStatus(s: String): DownloadStatus = DownloadStatus.valueOf(s)
}

@Database(
    entities = [
        ReciterEntity::class, RecordingEntity::class,
        FavoriteReciterEntity::class, FavoriteSurahEntity::class, FavoriteTrackEntity::class,
        PlaylistEntity::class, PlaylistItemEntity::class,
        HistoryEntity::class, ProgressEntity::class, DownloadEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class RehlaDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun libraryDao(): LibraryDao
    abstract fun downloadDao(): DownloadDao
}
