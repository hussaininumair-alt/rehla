package app.rehla.ui.nav

import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object ExploreRoute
@Serializable object LibraryRoute
@Serializable object PrayerRoute

@Serializable data class SurahRoute(val id: Int)
@Serializable data class ReciterRoute(val id: String, val recordingId: String? = null)
@Serializable data class CollectionRoute(val name: String)
@Serializable data class PlaylistRoute(val id: Long)
@Serializable object DownloadsRoute
@Serializable object HistoryRoute
@Serializable data class FavoritesRoute(val kind: String)
@Serializable object SettingsRoute
@Serializable object PrayerSettingsRoute
@Serializable object LocationRoute
@Serializable data class DocumentRoute(val doc: String)
@Serializable object ReciterPickerRoute
@Serializable data class ReaderRoute(val surah: Int, val verse: Int = 0)
