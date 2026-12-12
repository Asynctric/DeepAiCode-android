// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ServerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannels(this)
        startForegroundCompat(Notifier.serverNotification(this))
        serviceScope.launch {
            AppState.server.collect { state ->
                when (state) {
                    is ServerState.Ready -> Notifier.updateServer(
                        this@ServerService,
                        state.port,
                        null
                    )
                    is ServerState.Failed -> Notifier.updateServer(
                        this@ServerService,
                        null,
                        state.message
                    )
                    ServerState.Starting -> Notifier.updateServer(
                        this@ServerService,
                        null,
                        getString(R.string.notif_starting_text)
                    )
                    ServerState.Stopped -> Notifier.updateServer(
                        this@ServerService,
                        null,
                        getString(R.string.notif_stopped_text)
                    )
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ServerController.stop()
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundCompat(Notifier.serverNotification(this))
        ServerController.start(applicationContext)
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        Notifier.cancelAuth(this)
        ServerController.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat(notification: android.app.Notification) {
        ServiceCompat.startForeground(
            this,
            Notifier.SERVER_NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
    }

    companion object {
        const val ACTION_STOP = "com.asynctric.deepai.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, ServerService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ServerService::class.java))
        }
    }
}
// Mad By Jamal • Asynctric
