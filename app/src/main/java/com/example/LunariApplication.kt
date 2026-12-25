package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.widgets.WidgetSyncManager
import java.io.File

class LunariApplication : Application(), ImageLoaderFactory {

    private var cachedImageLoader: ImageLoader? = null

    override fun onCreate() {
        super.onCreate()
        WidgetSyncManager.refreshAllWidgetsAsync(this)
    }

    override fun newImageLoader(): ImageLoader {
        return cachedImageLoader ?: ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.18)
                    .strongReferencesEnabled(true)
                    .weakReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                val diskDir = File(cacheDir, "lunari_image_cache").apply {
                    runCatching { if (!exists()) mkdirs() }
                }
                DiskCache.Builder()
                    .directory(diskDir)
                    .maxSizeBytes(48L * 1024L * 1024L)
                    .build()
            }
            .crossfade(180)
            .respectCacheHeaders(false)
            .allowRgb565(true)
            .build()
            .also { cachedImageLoader = it }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            cachedImageLoader?.memoryCache?.clear()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        cachedImageLoader?.memoryCache?.clear()
    }
}
