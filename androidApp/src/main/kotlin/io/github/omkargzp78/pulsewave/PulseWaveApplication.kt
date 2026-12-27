/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave

import android.app.Application
import io.github.omkargzp78.pulsewave.platform.AndroidPlatformHolder

class PulseWaveApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidPlatformHolder.init(this)
    }
}
