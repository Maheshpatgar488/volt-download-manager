package dev.voltdm.app

import android.app.Application
import dev.voltdm.app.engine.DownloadController

class VoltApplication : Application() {
    lateinit var controller: DownloadController
        private set

    override fun onCreate() {
        super.onCreate()
        controller = DownloadController(this)
    }
}
