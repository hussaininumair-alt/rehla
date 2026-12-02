package app.rehla.di

import android.content.Context
import androidx.room.Room
import app.rehla.BuildConfig
import app.rehla.data.local.CatalogDao
import app.rehla.data.local.DownloadDao
import app.rehla.data.local.LibraryDao
import app.rehla.data.local.RehlaDatabase
import app.rehla.data.provider.AudioProvider
import app.rehla.data.provider.Mp3QuranProvider
import app.rehla.data.provider.QuranComProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    @Provides @Singleton
    fun okHttp(@ApplicationContext context: Context): OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "http"), 20L * 1024 * 1024))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addNetworkInterceptor { chain ->
            chain.proceed(chain.request().newBuilder()
                .header("User-Agent", "Rehla/${BuildConfig.VERSION_NAME} (Android)").build())
        }
        .build()

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): RehlaDatabase =
        Room.databaseBuilder(context, RehlaDatabase::class.java, "rehla.db").build()

    @Provides fun catalogDao(db: RehlaDatabase): CatalogDao = db.catalogDao()
    @Provides fun libraryDao(db: RehlaDatabase): LibraryDao = db.libraryDao()
    @Provides fun downloadDao(db: RehlaDatabase): DownloadDao = db.downloadDao()

    @Provides @Singleton @Named("app")
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ProviderModule {
    @Binds @IntoSet abstract fun mp3quran(p: Mp3QuranProvider): AudioProvider
    @Binds @IntoSet abstract fun qurancom(p: QuranComProvider): AudioProvider
}
