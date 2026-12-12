// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.content.Context
import android.system.ErrnoException
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

object RootfsInstaller {

    private const val ZIP_ASSET = "runtime/rootfs.zip"
    private const val SYMLINK_ASSET = "runtime/rootfs-symlinks.tsv"
    private const val VERSION_ASSET = "runtime/version.txt"
    private const val MARKER = ".asynctric-runtime"
    private const val BUFFER = 128 * 1024

    fun bundledVersion(context: Context): String = runCatching {
        context.assets.open(VERSION_ASSET).bufferedReader().use { it.readText().trim() }
    }.getOrDefault("0")

    fun installedVersion(): String? {
        val marker = File(RuntimePaths.rootfs, MARKER)
        return if (marker.isFile) runCatching { marker.readText().trim() }.getOrNull() else null
    }

    fun isInstalled(context: Context): Boolean {
        val version = bundledVersion(context)
        if (version.isEmpty() || installedVersion() != version) return false
        return RuntimePaths.node.isFile &&
            File(RuntimePaths.rootfs, "usr/bin/bash").isFile &&
            File(RuntimePaths.rootfs, "etc/passwd").isFile &&
            RuntimePaths.proot.isFile &&
            RuntimePaths.loader.isFile &&
            RuntimePaths.asarScript.isFile
    }

    suspend fun install(context: Context, onProgress: (Long, Long?) -> Unit) = withContext(Dispatchers.IO) {
        val version = bundledVersion(context)
        Logs.add("[setup] installing rootfs version $version")
        FileUtils.deleteTree(RuntimePaths.rootfs)
        RuntimePaths.rootfs.mkdirs()

        var written = 0L
        var lastReport = 0L
        context.assets.open(ZIP_ASSET).use { raw ->
            ZipInputStream(BufferedInputStream(raw, BUFFER)).use { zip ->
                extractZip(zip) { delta ->
                    written += delta
                    if (written - lastReport >= 16L * 1024 * 1024) {
                        lastReport = written
                        onProgress(written, null)
                    }
                }
            }
        }

        installSymlinks(context)
        File(RuntimePaths.rootfs, "root").mkdirs()
        File(RuntimePaths.rootfs, "tmp").mkdirs()
        File(RuntimePaths.rootfs, "var/tmp").mkdirs()
        File(RuntimePaths.rootfs, "tmp").setExecutable(true, false)
        File(RuntimePaths.rootfs, "var/tmp").setExecutable(true, false)
        copyAsset(context, "runtime/bin/proot", RuntimePaths.proot)
        copyAsset(context, "runtime/bin/proot-loader", RuntimePaths.loader)
        copyAsset(context, "runtime/lib/libtalloc.so.2", File(RuntimePaths.lib, "libtalloc.so.2"))
        copyAsset(context, "runtime/lib/libandroid-shmem.so", File(RuntimePaths.lib, "libandroid-shmem.so"))
        copyAsset(context, "runtime/bin/asar-extract.mjs", RuntimePaths.asarScript)
        RuntimePaths.proot.setExecutable(true, false)
        RuntimePaths.loader.setExecutable(true, false)
        File(RuntimePaths.lib, "libtalloc.so.2").setReadable(true, false)
        File(RuntimePaths.lib, "libandroid-shmem.so").setReadable(true, false)

        File(RuntimePaths.rootfs, MARKER).writeText(version)
        Logs.add("[setup] rootfs installed ($written bytes)")
        onProgress(written, written)
    }

    private fun extractZip(zip: ZipInputStream, onBytes: (Long) -> Unit) {
        val rootPath = RuntimePaths.rootfs.canonicalPath
        val buffer = ByteArray(BUFFER)
        while (true) {
            val entry = zip.nextEntry ?: break
            var name = entry.name.replace('\\', '/')
            while (name.startsWith("./")) name = name.substring(2)
            name = name.trimStart('/')
            if (name.isEmpty() || name == ".") {
                zip.closeEntry()
                continue
            }
            val target = File(RuntimePaths.rootfs, name)
            val canonical = target.canonicalFile
            if (canonical.path != rootPath && !canonical.path.startsWith("$rootPath${File.separator}")) {
                throw SecurityException("Unsafe ZIP entry: $name")
            }
            if (entry.isDirectory || name.endsWith("/")) {
                canonical.mkdirs()
                canonical.setExecutable(true, false)
            } else {
                canonical.parentFile?.mkdirs()
                FileOutputStream(canonical).use { output ->
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        onBytes(read.toLong())
                    }
                }
                canonical.setExecutable(true, false)
            }
            zip.closeEntry()
        }
    }

    private fun installSymlinks(context: Context) {
        runCatching {
            context.assets.open(SYMLINK_ASSET).bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    if (line.isBlank()) return@forEach
                    val split = line.split('\t')
                    if (split.size < 2) return@forEach
                    var relative = split[0].trim().trimStart('/')
                    val target = split[1]
                    if (relative.isEmpty() || relative.contains("..")) return@forEach
                    val link = File(RuntimePaths.rootfs, relative)
                    link.parentFile?.mkdirs()
                    FileUtils.deleteTree(link)
                    try {
                        Os.symlink(target, link.absolutePath)
                    } catch (e: ErrnoException) {
                        Logs.add("[setup] symlink failed $relative -> $target (${e.errno})")
                    }
                }
            }
        }.onFailure {
            Logs.add("[setup] symlink manifest unavailable: ${it.message}")
        }
    }

    private fun copyAsset(context: Context, asset: String, target: File) {
        target.parentFile?.mkdirs()
        context.assets.open(asset).use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output, BUFFER) }
        }
        target.setExecutable(true, false)
    }
}
// Mad By Jamal • Asynctric
