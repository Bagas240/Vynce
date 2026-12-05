package com.example

import android.app.Application
import com.example.data.CardArtworkStore
import com.example.data.VynceRepository
import com.example.data.local.VynceDatabase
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
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        CardArtworkStore.trimMemory(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        CardArtworkStore.evictMemoryCache()
    }
}
