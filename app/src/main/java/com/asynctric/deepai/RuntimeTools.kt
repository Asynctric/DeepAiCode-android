// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object RuntimeTools {

    private const val GUEST_PATH =
        "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"

    private fun gitInstalled(): Boolean = File(RuntimePaths.rootfs, "usr/bin/git").isFile

    suspend fun install(context: Context, onProgress: (String) -> Unit) = withContext(Dispatchers.IO) {
        RuntimeFiles.prepare(context)
        if (gitInstalled()) {
            Logs.add("[tools] git already installed")
            return@withContext
        }
        onProgress("Installing Git and certificates inside the Linux environment…")
        Logs.add("[tools] apt-get update")

        val updateExit = ProotRunner.run(
            ProotRunner.command(
                workdirGuest = "/",
                binds = emptyList(),
                guestArgv = ProotRunner.guestEnv(
                    "HOME" to "/root",
                    "PATH" to GUEST_PATH,
                    "DEBIAN_FRONTEND" to "noninteractive",
                    "APT_LISTCHANGES_FRONTEND" to "none",
                    argv = listOf(
                        "/usr/bin/apt-get",
                        "-o", "Acquire::http::Timeout=30",
                        "-o", "Acquire::https::Timeout=30",
                        "-o", "Acquire::Retries=2",
                        "update"
                    )
                )
            ),
            prefix = "[tools] "
        )
        if (updateExit != 0) {
            Logs.add("[tools] apt-get update failed with exit code $updateExit; continuing")
            return@withContext
        }

        Logs.add("[tools] apt-get install git ca-certificates curl openssh-client")
        val installExit = ProotRunner.run(
            ProotRunner.command(
                workdirGuest = "/",
                binds = emptyList(),
                guestArgv = ProotRunner.guestEnv(
                    "HOME" to "/root",
                    "PATH" to GUEST_PATH,
                    "DEBIAN_FRONTEND" to "noninteractive",
                    "APT_LISTCHANGES_FRONTEND" to "none",
                    argv = listOf(
                        "/usr/bin/apt-get",
                        "-y",
                        "--no-install-recommends",
                        "-o", "Acquire::http::Timeout=30",
                        "-o", "Acquire::https::Timeout=30",
                        "-o", "Acquire::Retries=2",
                        "install",
                        "git",
                        "ca-certificates",
                        "curl",
                        "openssh-client"
                    )
                )
            ),
            prefix = "[tools] "
        )
        if (installExit != 0) {
            Logs.add("[tools] package installation failed with exit code $installExit; continuing")
            return@withContext
        }

        ProotRunner.run(
            ProotRunner.command(
                workdirGuest = "/",
                binds = emptyList(),
                guestArgv = ProotRunner.guestEnv(
                    "HOME" to "/root",
                    "PATH" to GUEST_PATH,
                    argv = listOf("/usr/bin/apt-get", "clean")
                )
            ),
            prefix = "[tools] "
        )
        FileUtils.deleteTree(File(RuntimePaths.rootfs, "var/lib/apt/lists"))
        File(RuntimePaths.rootfs, "var/lib/apt/lists/partial").mkdirs()
        Logs.add("[tools] git installed")
    }
}
// Mad By Jamal • Asynctric
