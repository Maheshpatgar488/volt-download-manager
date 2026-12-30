package dev.voltdm.app

import android.app.Application
import dev.voltdm.app.engine.DownloadController
import dev.voltdm.app.engine.VoltNativeRuntime

class VoltApplication : Application() {
    lateinit var controller: DownloadController
        private set

    override fun onCreate() {
        super.onCreate()
        VoltNativeRuntime.init(this)
        controller = DownloadController(this)
    }
}
