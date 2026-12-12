// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import androidx.core.content.ContextCompat
import java.io.File

object StorageAccess {

    fun useSharedStorage(context: Context): Boolean {
        if (hasAllFilesAccess()) return true
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false
        return runCatching { Environment.getExternalStorageDirectory().canWrite() }
            .getOrDefault(false)
    }

    fun hasAllFilesAccess(): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            false
        }

    fun sharedRoot(): File = Environment.getExternalStorageDirectory()
}
// Mad By Jamal • Asynctric
