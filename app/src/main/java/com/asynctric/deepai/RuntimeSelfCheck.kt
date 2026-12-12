// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.content.Context
import java.io.File

object RuntimeSelfCheck {

    data class Item(val label: String, val ok: Boolean, val detail: String)

    fun verify(context: Context): List<Item> {
        val privatePath = runCatching { RuntimePaths.files.canonicalPath }.getOrNull()
            ?: context.filesDir.canonicalPath
        val expectedSuffix = "/${context.packageName}/files"
        val ownSandbox = privatePath.endsWith(expectedSuffix)

        return listOf(
            Item(
                "Private storage",
                ownSandbox,
                privatePath
            ),
            Item(
                "PRoot loader",
                RuntimePaths.proot.canExecute() && RuntimePaths.loader.isFile,
                RuntimePaths.bin.absolutePath
            ),
            Item(
                "Ubuntu rootfs",
                File(RuntimePaths.rootfs, "bin/bash").canExecute(),
                RuntimePaths.rootfs.absolutePath
            ),
            Item(
                "Node.js runtime",
                RuntimePaths.node.canExecute(),
                RuntimePaths.node.absolutePath
            ),
            Item(
                "Official DeepAI Code image",
                AppImageExtractor.isInstalled(),
                RuntimePaths.deepai.absolutePath
            ),
            Item(
                "Expanded server bundle",
                AsarExtractor.isInstalled() &&
                    File(RuntimePaths.app, "apps/server/dist/bin.mjs").isFile,
                RuntimePaths.app.absolutePath
            ),
            Item(
                "Guest home",
                RuntimePaths.home.isDirectory,
                RuntimePaths.home.absolutePath
            )
        )
    }

    fun isReady(context: Context): Boolean = verify(context).all { it.ok }

    fun format(items: List<Item>): String = items.joinToString("\n") { item ->
        "${if (item.ok) "OK" else "FAIL"}  ${item.label}  ${item.detail}"
    }
}
// Mad By Jamal • Asynctric
