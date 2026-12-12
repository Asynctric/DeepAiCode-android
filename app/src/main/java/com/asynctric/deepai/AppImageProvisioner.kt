// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object AppImageProvisioner {

    private const val BASE = "https://downloads.deepai.org/deepai-code/releases/"
    private const val YML = "latest-linux-arm64.yml"
    private const val UA = "DeepAICodeAndroid/1.0.0"
    private const val PINNED_VERSION = "0.3.59"
    private const val PINNED_FILE = "DeepAI-Code-0.3.59-arm64.AppImage"
    private const val PINNED_SHA256 =
        "57238f73292bdb9d5dda8cd4858066eda1d5ad732534976820d88f6b0e51228d"

    data class Release(
        val version: String,
        val fileName: String,
        val sha512: String?,
        val size: Long?
    )

    suspend fun ensure(
        imported: File?,
        log: (String) -> Unit,
        onProgress: (Long, Long?) -> Unit
    ): File = withContext(Dispatchers.IO) {
        RuntimePaths.download.mkdirs()
        val target = File(RuntimePaths.download, "appimage.AppImage")

        if (imported != null) {
            if (!FileUtils.isElf(imported) || imported.length() < 50L * 1024 * 1024) {
                throw IOException("The selected file is not a DeepAI Code AppImage.")
            }
            log("[appimage] using user-provided file: ${imported.name} (${imported.length()} bytes)")
            if (imported.absolutePath != target.absolutePath) {
                imported.copyTo(target, overwrite = true)
                imported.delete()
            }
            target.setExecutable(true, false)
            return@withContext target
        }

        if (target.isFile && target.length() > 50L * 1024 * 1024 && FileUtils.isElf(target)) {
            log("[appimage] reusing downloaded image (${target.length()} bytes)")
            target.setExecutable(true, false)
            return@withContext target
        }

        val release = runCatching { fetchRelease() }
            .onFailure { log("[appimage] release metadata unavailable: ${it.message}") }
            .getOrNull()
        val reference = release?.fileName?.takeIf { it.isNotBlank() } ?: PINNED_FILE
        val version = release?.version?.takeIf { it.isNotBlank() } ?: PINNED_VERSION

        val url = if (reference.startsWith("http://") || reference.startsWith("https://")) {
            reference
        } else {
            BASE + reference.trimStart('/')
        }

        log("[appimage] downloading DeepAI Code $version from the official server")
        download(url, target, release?.sha512, release?.size) { done, total ->
            onProgress(done, total)
        }

        if (release?.sha512.isNullOrBlank()) {
            if (version != PINNED_VERSION) {
                target.delete()
                throw IOException("The release did not provide an integrity hash; refusing to run it.")
            }
            val sha256 = sha256(target)
            log("[appimage] sha256=$sha256")
            if (!sha256.equals(PINNED_SHA256, ignoreCase = true)) {
                target.delete()
                throw IOException("The downloaded AppImage failed the SHA-256 check.")
            }
        }
        if (!FileUtils.isElf(target)) {
            target.delete()
            throw IOException("The downloaded file is not a DeepAI Code AppImage.")
        }
        target.setExecutable(true, false)
        log("[appimage] verified ${target.length()} bytes")
        target
    }

    private fun fetchRelease(): Release {
        val text = fetchText(BASE + YML)
        if (text.isBlank()) throw IOException("empty release metadata")
        return parseRelease(text)
    }

    private fun fetchText(url: String): String {
        val connection = open(url)
        return connection.inputStream.use { input ->
            val buffer = ByteArray(64 * 1024)
            val out = StringBuilder()
            while (out.length < 512 * 1024) {
                val read = input.read(buffer)
                if (read < 0) break
                out.append(String(buffer, 0, read, Charsets.UTF_8))
            }
            out.toString()
        }.also { connection.disconnect() }
    }

    private fun parseRelease(text: String): Release {
        var version = ""
        var path = ""
        var topSha = ""
        var currentUrl: String? = null
        var currentSha: String? = null
        var currentSize: Long? = null
        val files = LinkedHashMap<String, Pair<String?, Long?>>()

        fun flush() {
            val url = currentUrl ?: return
            files[url] = currentSha to currentSize
            currentSha = null
            currentSize = null
        }

        for (line in text.lineSequence()) {
            val indented = line.startsWith(" ") || line.startsWith("\t")
            val value = line.trim()
            if (value.isEmpty()) continue
            when {
                !indented && value.startsWith("version:") ->
                    version = value.substringAfter(':').trim()
                !indented && value.startsWith("path:") ->
                    path = value.substringAfter(':').trim()
                !indented && value.startsWith("sha512:") ->
                    topSha = value.substringAfter(':').trim()
                indented && value.startsWith("- url:") -> {
                    flush()
                    currentUrl = value.substringAfter(':').trim()
                }
                indented && value.startsWith("sha512:") ->
                    currentSha = value.substringAfter(':').trim()
                indented && value.startsWith("size:") ->
                    currentSize = value.substringAfter(':').trim().toLongOrNull()
            }
        }
        flush()

        val chosen = files[path]
        return Release(
            version = version,
            fileName = path,
            sha512 = chosen?.first ?: topSha.ifBlank { null },
            size = chosen?.second
        )
    }

    private fun download(
        url: String,
        target: File,
        sha512Base64: String?,
        expectedSize: Long?,
        onProgress: (Long, Long?) -> Unit
    ) {
        val temp = File(target.parentFile, target.name + ".part")
        temp.delete()
        val connection = open(url)
        val total = connection.contentLengthLong.takeIf { it > 0 } ?: expectedSize
        val digest = MessageDigest.getInstance("SHA-512")
        var done = 0L
        var lastReport = 0L
        try {
            connection.inputStream.use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        done += read
                        if (done - lastReport >= 4L * 1024 * 1024) {
                            lastReport = done
                            onProgress(done, total)
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        if (total != null && total > 0 && done != total) {
            temp.delete()
            throw IOException("Incomplete download ($done of $total bytes).")
        }
        if (!sha512Base64.isNullOrBlank()) {
            val actual = Base64.encodeToString(digest.digest(), Base64.NO_WRAP)
            if (!actual.equals(sha512Base64.trim(), ignoreCase = true)) {
                temp.delete()
                throw IOException("The official AppImage failed its SHA-512 integrity check.")
            }
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        onProgress(done, total ?: done)
    }

    private fun open(raw: String): HttpURLConnection {
        var current = URL(raw)
        var redirects = 0
        while (true) {
            val connection = current.openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("User-Agent", UA)
            connection.setRequestProperty("Accept", "*/*")
            connection.connect()
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || redirects++ >= 5) {
                    throw IOException("HTTP $code while downloading the release.")
                }
                current = URL(current, location)
                continue
            }
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                    ?.take(300)?.trim().orEmpty()
                connection.disconnect()
                throw IOException("HTTP $code $detail".trim())
            }
            return connection
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
// Mad By Jamal • Asynctric
