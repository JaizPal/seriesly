package es.jpe.seriesly

import android.app.Application
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import es.jpe.seriesly.data.datastore.UserPreferencesRepository
import es.jpe.seriesly.data.local.AppDatabase
import es.jpe.seriesly.data.remote.OnlineMediaService
import es.jpe.seriesly.data.repository.MediaRepository

class SerieslyApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var preferencesRepository: UserPreferencesRepository
        private set

    lateinit var onlineMediaService: OnlineMediaService
        private set

    lateinit var mediaRepository: MediaRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Configuración global optimizada de Coil con caché en memoria y en disco
        val imageLoader = ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.30)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("poster_image_cache"))
                    .maxSizePercent(0.15)
                    .build()
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)

        database = AppDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        onlineMediaService = OnlineMediaService()
        mediaRepository = MediaRepository(
            mediaItemDao = database.mediaItemDao(),
            sideNoteDao = database.sideNoteDao(),
            preferencesRepository = preferencesRepository,
            onlineMediaService = onlineMediaService
        )

        // Resolver en segundo plano cualquier carátula faltante
        mediaRepository.resolveMissingPostersInBackground()
    }

    companion object {
        lateinit var instance: SerieslyApp
            private set
    }
}
