// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        RuntimePaths.init(context)
        RuntimePaths.ensureDirs()
        if (!RootfsInstaller.isInstalled(context) || !AsarExtractor.isInstalled()) return
        runCatching { ServerService.start(context) }
    }
}
// Mad By Jamal • Asynctric
