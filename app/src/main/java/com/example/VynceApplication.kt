package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.data.CardArtworkStore
import com.example.data.ProfileAvatarStore
import com.example.data.VynceRepository
import com.example.data.local.VynceDatabase
import com.example.data.receipt.ReceiptScanner
import com.example.data.update.GitHubReleaseChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VynceApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: VynceDatabase by lazy {
        VynceDatabase.getInstance(this)
    }

    val repository: VynceRepository by lazy {
        VynceRepository(database, applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            repository.ensureInitialized()
            ReceiptScanner.cleanupStaleTempFiles(applicationContext)
            CardArtworkStore.pruneUnusedFiles(
                applicationContext,
                repository.getReferencedArtworkPaths()
            )
            cleanupStaleUpdateApks()
        }
    }

    private fun cleanupStaleUpdateApks() {
        val cutoffMs = System.currentTimeMillis() - 3L * 86_400_000L
        runCatching {
            val updatesDir = java.io.File(cacheDir, "updates")
            if (updatesDir.exists()) {
                updatesDir.listFiles()?.forEach { file ->
                    if (file.isFile && file.lastModified() < cutoffMs) {
                        file.delete()
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        CardArtworkStore.trimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        ) {
            ProfileAvatarStore.evictMemoryCache()
            GitHubReleaseChecker.clearHttpCache()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        CardArtworkStore.evictMemoryCache()
        ProfileAvatarStore.evictMemoryCache()
        GitHubReleaseChecker.clearHttpCache()
    }
}
