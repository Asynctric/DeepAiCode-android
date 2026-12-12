// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.content.Context
import android.net.ConnectivityManager
import java.io.File

object RuntimeFiles {

    fun prepare(context: Context) {
        RuntimePaths.ensureDirs()
        writeResolvConf(context)
        writeHosts()
        File(RuntimePaths.rootfs, "root").mkdirs()
        File(RuntimePaths.rootfs, "tmp").mkdirs()
        File(RuntimePaths.rootfs, "var/tmp").mkdirs()
        File(RuntimePaths.rootfs, "tmp").setExecutable(true, false)
        File(RuntimePaths.rootfs, "var/tmp").setExecutable(true, false)
    }

    private fun writeResolvConf(context: Context) {
        val servers = dnsServers(context).ifEmpty { listOf("8.8.8.8", "1.1.1.1") }
        val text = buildString {
            servers.distinct().forEach { append("nameserver ").append(it).append('\n') }
            append("options timeout:2 attempts:2\n")
        }
        runCatching {
            File(RuntimePaths.rootfs, "etc").mkdirs()
            File(RuntimePaths.rootfs, "etc/resolv.conf").writeText(text)
        }
    }

    private fun writeHosts() {
        runCatching {
            File(RuntimePaths.rootfs, "etc").mkdirs()
            File(RuntimePaths.rootfs, "etc/hosts").writeText(
                "127.0.0.1 localhost\n::1 localhost\n"
            )
        }
    }

    private fun dnsServers(context: Context): List<String> {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return@runCatching emptyList()
            val props = cm.getLinkProperties(network) ?: return@runCatching emptyList()
            props.dnsServers.mapNotNull { it.hostAddress }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }
}
// Mad By Jamal • Asynctric
