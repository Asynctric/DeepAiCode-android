// Mad By Jamal • Asynctric
package com.asynctric.deepai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

object AsarExtractor {

    private const val MARKER = ".asynctric-asar"

    fun isInstalled(): Boolean {
        val marker = File(RuntimePaths.app, MARKER)
        return marker.isFile &&
            File(RuntimePaths.app, "apps/server/dist/bin.mjs").isFile &&
            File(RuntimePaths.app, "node_modules/node-pty/build/Release/pty.node").isFile
    }

    suspend fun extract(onProgress: (String) -> Unit) = withContext(Dispatchers.IO) {
        onProgress("Unpacking the DeepAI Code application…")
        Logs.add("[asar] extracting app.asar")
        FileUtils.deleteTree(RuntimePaths.app)
        RuntimePaths.app.mkdirs()

        val command = ProotRunner.command(
            workdirGuest = "/work",
            binds = listOf(
                RuntimePaths.bin to "/tools",
                RuntimePaths.resources to "/resources",
                RuntimePaths.app to "/app"
            ),
            guestArgv = ProotRunner.guestEnv(
                "HOME" to "/root",
                "PATH" to "/opt/node/bin:/usr/local/bin:/usr/bin:/bin",
                argv = listOf(
                    ProotRunner.GUEST_NODE,
                    "/tools/asar-extract.mjs",
                    "/resources/app.asar",
                    "/app",
                    "/resources/app.asar.unpacked"
                )
            )
        )
        val exit = ProotRunner.run(command, prefix = "[asar] ")
        if (exit != 0) {
            throw IOException("app.asar extraction failed with exit code $exit.")
        }
        if (!File(RuntimePaths.app, "apps/server/dist/bin.mjs").isFile) {
            throw IOException("The application bundle is incomplete.")
        }
        File(RuntimePaths.app, MARKER).writeText("1")
        Logs.add("[asar] application unpacked")

        FileUtils.deleteTree(File(RuntimePaths.resources, "app.asar"))
        FileUtils.deleteTree(File(RuntimePaths.resources, "app.asar.unpacked"))
    }
}
// Mad By Jamal • Asynctric
