// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.content.Context
import java.io.File

object RuntimePaths {

    const val SHARED_WORKSPACE = "Asynctric"
    const val PROJECT_NAME = "DeepAI"
    const val GUEST_WORKSPACE = "/workspace"
    const val GUEST_HOME = "/t3home"

    lateinit var files: File
        private set

    lateinit var runtime: File
        private set

    lateinit var rootfs: File
        private set

    lateinit var bin: File
        private set

    lateinit var lib: File
        private set

    lateinit var tmp: File
        private set

    lateinit var deepai: File
        private set

    lateinit var app: File
        private set

    lateinit var resources: File
        private set

    lateinit var home: File
        private set

    lateinit var download: File
        private set

    lateinit var work: File
        private set

    lateinit var internalWorkspace: File
        private set

    lateinit var proot: File
        private set

    lateinit var loader: File
        private set

    lateinit var node: File
        private set

    lateinit var asarScript: File
        private set

    fun init(context: Context) {
        files = context.filesDir
        runtime = File(files, "runtime")
        rootfs = File(runtime, "rootfs")
        bin = File(runtime, "bin")
        lib = File(runtime, "lib")
        tmp = File(runtime, "tmp")
        deepai = File(files, "deepai")
        app = File(deepai, "app")
        resources = File(deepai, "resources")
        home = File(deepai, "home")
        download = File(deepai, "download")
        work = File(deepai, "work")
        internalWorkspace = File(deepai, "workspace")
        proot = File(bin, "proot")
        loader = File(bin, "proot-loader")
        node = File(rootfs, "opt/node/bin/node")
        asarScript = File(bin, "asar-extract.mjs")
    }

    fun ensureDirs() {
        listOf(runtime, bin, lib, tmp, deepai, app, resources, home, download, work, internalWorkspace)
            .forEach { it.mkdirs() }
        tmp.setExecutable(true, false)
        bin.setExecutable(true, false)
    }

    fun privatePath(): String = files.absolutePath

    fun sharedWorkspaceRoot(): File = File(File("/storage/emulated/0"), SHARED_WORKSPACE)

    fun sharedProjectDir(): File = File(sharedWorkspaceRoot(), PROJECT_NAME)

    fun internalProjectDir(): File = File(File(internalWorkspace, SHARED_WORKSPACE), PROJECT_NAME)
}
// Mad By Jamal • Asynctric
