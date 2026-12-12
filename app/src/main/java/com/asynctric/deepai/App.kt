// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.app.Application

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        RuntimePaths.init(this)
        RuntimePaths.ensureDirs()
        Notifier.ensureChannels(this)
    }

    companion object {
        const val CHANNEL_SERVER = "deepai-server"
        const val CHANNEL_AUTH = "deepai-auth"
    }
}
// Mad By Jamal • Asynctric
