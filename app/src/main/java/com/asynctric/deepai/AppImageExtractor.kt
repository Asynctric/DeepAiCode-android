// Mad By Jamal • Asynctric
package com.asynctric.deepai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

object AppImageExtractor {

    private const val MARKER = ".asynctric-resources"

    fun isInstalled(): Boolean {
        val marker = File(RuntimePaths.resources, MARKER)
        return marker.isFile &&
            File(RuntimePaths.resources, "opencode/arm64/bin/opencode").isFile
    }

    suspend fun extract(appImage: File, onProgress: (String) -> Unit) = withContext(Dispatchers.IO) {
        onProgress("Extracting the official DeepAI Code image…")
        Logs.add("[appimage] extracting resources from ${appImage.name}")
        FileUtils.deleteTree(RuntimePaths.work)
        RuntimePaths.work.mkdirs()
        appImage.setExecutable(true, false)

        val command = ProotRunner.command(
            workdirGuest = "/work",
            binds = listOf(
                RuntimePaths.work to "/work",
                requireNotNull(appImage.absoluteFile.parentFile) to "/img"
            ),
            guestArgv = ProotRunner.guestEnv(
                "HOME" to "/root",
                "PATH" to "/usr/local/bin:/usr/bin:/bin",
                argv = listOf(
                    "/img/${appImage.name}",
                    "--appimage-extract",
                    "resources/*"
                )
            )
        )
        val exit = ProotRunner.run(command, prefix = "[appimage] ")
        if (exit != 0) {
            throw IOException("AppImage extraction failed with exit code $exit.")
        }

        val extracted = File(RuntimePaths.work, "squashfs-root/resources")
        if (!extracted.isDirectory) {
            throw IOException("The AppImage did not contain a resources directory.")
        }
        if (!File(extracted, "app.asar").isFile) {
            throw IOException("The AppImage is missing app.asar.")
        }

        FileUtils.deleteTree(RuntimePaths.resources)
        RuntimePaths.resources.parentFile?.mkdirs()
        if (!extracted.renameTo(RuntimePaths.resources)) {
            throw IOException("Could not move the extracted resources into place.")
        }
        File(RuntimePaths.resources, MARKER).writeText("1")
        FileUtils.deleteTree(RuntimePaths.work)
        FileUtils.deleteTree(appImage)
        Logs.add("[appimage] resources extracted successfully")
    }
}
// Mad By Jamal • Asynctric
