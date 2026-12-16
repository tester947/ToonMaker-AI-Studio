package com.toonmaker.studio

import android.app.Application
import android.content.ComponentCallbacks2
import com.toonmaker.core.ai.engine.ModelSlot
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ToonMakerApplication : Application() {
    @Inject lateinit var modelSlot: ModelSlot

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** On memory pressure, release any loaded AI model first (6 GB RAM target). */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            scope.launch { modelSlot.release() }
        }
    }
}
