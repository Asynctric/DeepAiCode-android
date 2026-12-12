// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File

object FileUtils {

    private const val ELF_MAGIC_0 = 0x7F
    private const val ELF_MAGIC_1 = 'E'.code
    private const val ELF_MAGIC_2 = 'L'.code
    private const val ELF_MAGIC_3 = 'F'.code

    fun deleteTree(file: File) {
        val stat = try {
            Os.lstat(file.absolutePath)
        } catch (e: ErrnoException) {
            return
        }
        if ((stat.st_mode and OsConstants.S_IFMT) == OsConstants.S_IFDIR) {
            file.listFiles()?.forEach { deleteTree(it) }
            runCatching { file.delete() }
        } else {
            runCatching { file.delete() }
        }
    }

    fun isElf(file: File): Boolean {
        if (!file.isFile || file.length() < 4) return false
        return runCatching {
            file.inputStream().use { input ->
                val b = ByteArray(4)
                if (input.read(b) != 4) return false
                (b[0].toInt() and 0xFF) == ELF_MAGIC_0 &&
                    (b[1].toInt() and 0xFF) == ELF_MAGIC_1 &&
                    (b[2].toInt() and 0xFF) == ELF_MAGIC_2 &&
                    (b[3].toInt() and 0xFF) == ELF_MAGIC_3
            }
        }.getOrDefault(false)
    }

    fun freeBytes(directory: File): Long = runCatching { directory.usableSpace }.getOrDefault(0L)
}
// Mad By Jamal • Asynctric
