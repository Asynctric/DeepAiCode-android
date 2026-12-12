// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.content.Context
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import java.util.concurrent.TimeUnit

object ServerController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pairingPattern = Regex("Pairing URL:\\s*(http://\\S+)")

    private var process: Process? = null
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var stopping = false

    @Volatile
    private var starting = false

    @Volatile
    private var generation = 0

    var port: Int = 0
        private set

    val isRunning: Boolean
        get() = process?.isAlive == true

    @Synchronized
    fun start(context: Context) {
        if (isRunning || starting) return
        starting = true
        stopping = false
        val run = ++generation
        val appContext = context.applicationContext
        job = scope.launch {
            try {
                runServer(appContext, run)
            } finally {
                if (generation == run) starting = false
            }
        }
    }

    @Synchronized
    fun stop() {
        val run = generation
        stopping = true
        if (generation == run) starting = false
        val current = process
        process = null
        runCatching { current?.destroy() }
        scope.launch {
            if (current != null && !current.waitFor(3, TimeUnit.SECONDS)) {
                runCatching { current.destroyForcibly() }
            }
            if (generation == run) {
                releaseWakeLock()
                AppState.server.value = ServerState.Stopped
            }
        }
    }

    fun restart(context: Context) {
        val appContext = context.applicationContext
        stop()
        scope.launch {
            delay(800)
            runCatching { ServerService.start(appContext) }
                .onFailure { Logs.add("[server] restart failed: ${it.message}") }
        }
    }

    private suspend fun runServer(context: Context, run: Int) {
        if (generation != run) return
        AppState.server.value = ServerState.Starting
        try {
            if (stopping) return
            RuntimeFiles.prepare(context)
            if (!RootfsInstaller.isInstalled(context)) {
                throw IllegalStateException("The Linux runtime is not installed yet.")
            }
            if (!AsarExtractor.isInstalled()) {
                throw IllegalStateException("The DeepAI Code application is not unpacked yet.")
            }

            val checks = RuntimeSelfCheck.verify(context)
            Logs.add("[runtime] ${RuntimeSelfCheck.format(checks).replace("\n", " | ")}")
            val critical = setOf(
                "Private storage",
                "PRoot loader",
                "Ubuntu rootfs",
                "Node.js runtime",
                "Expanded server bundle"
            )
            val failures = checks.filter { !it.ok && it.label in critical }
            if (failures.isNotEmpty()) {
                throw IllegalStateException(
                    "Runtime self-check failed: ${failures.joinToString { it.label }}"
                )
            }

            val serverPort = findFreePort()
            port = serverPort
            val shared = StorageAccess.useSharedStorage(context)
            val workspaceRoot = if (shared) {
                File("/storage/emulated/0")
            } else {
                RuntimePaths.internalWorkspace
            }
            val projectDir = if (shared) {
                RuntimePaths.sharedProjectDir()
            } else {
                RuntimePaths.internalProjectDir()
            }
            projectDir.mkdirs()
            if (!projectDir.isDirectory) {
                throw IllegalStateException(
                    "Could not create the Asynctric project folder at ${projectDir.absolutePath}"
                )
            }

            val binds = mutableListOf(
                RuntimePaths.app to "/app",
                RuntimePaths.resources to "/resources",
                RuntimePaths.home to RuntimePaths.GUEST_HOME,
                RuntimePaths.tmp to "/tmp",
                workspaceRoot to RuntimePaths.GUEST_WORKSPACE
            )
            if (shared) {

                binds.add(File("/storage") to "/storage")
            }
            if (File("/system").exists()) binds.add(File("/system") to "/system")
            if (File("/vendor").exists()) binds.add(File("/vendor") to "/vendor")

            val argv = ProotRunner.guestEnv(
                "HOME" to RuntimePaths.GUEST_HOME,
                "PATH" to "/opt/node/bin:/usr/local/bin:/usr/bin:/bin",
                "SHELL" to "/bin/bash",
                "TMPDIR" to "/tmp",
                "TERM" to "xterm-256color",
                "LANG" to "C.UTF-8",
                "ASYNCTRIC_RUNTIME" to "android-proot",
                "ASYNCTRIC_ANDROID_APP" to context.packageName,
                "ASYNCTRIC_HOST" to "android",
                "ASYNCTRIC_PRIVATE_FILES" to RuntimePaths.privatePath(),
                "ANDROID_DATA" to "/data",
                "ANDROID_ROOT" to "/system",
                "ANDROID_STORAGE" to "/storage/emulated/0",
                "EXTERNAL_STORAGE" to "/storage/emulated/0",
                "PUBLIC_STORAGE" to "/storage/emulated/0",
                "T3CODE_BUNDLED_PI_ENTRY" to
                    "/app/node_modules/@earendil-works/pi-coding-agent/dist/bundle/cli.js",
                "T3CODE_BUNDLED_OPENCODE" to "/resources/opencode/arm64/bin/opencode",
                argv = listOf(
                    ProotRunner.GUEST_NODE,
                    "/app/apps/server/dist/bin.mjs",
                    "serve",
                    "--host", "127.0.0.1",
                    "--port", serverPort.toString(),
                    "--base-dir", RuntimePaths.GUEST_HOME,
                    "--no-browser",
                    "--auto-bootstrap-project-from-cwd"
                )
            )

            val command = ProotRunner.command(
                workdirGuest = "${RuntimePaths.GUEST_WORKSPACE}/${RuntimePaths.SHARED_WORKSPACE}/${RuntimePaths.PROJECT_NAME}",
                binds = binds,
                guestArgv = argv
            )
            Logs.add("[runtime] private=${RuntimePaths.privatePath()} shared=$shared")
            Logs.add("[server] launching on 127.0.0.1:$serverPort")
            val builder = ProotRunner.builder(command)
            builder.redirectErrorStream(true)
            val proc = builder.start()
            process = proc
            acquireWakeLock(context)

            proc.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    if (line.isBlank()) continue
                    Logs.add(line)
                    val match = pairingPattern.find(line)
                    if (match != null && generation == run) {
                        val pairingUrl = match.groupValues[1]
                        if (!awaitServer(serverPort)) {
                            Logs.add("[server] port $serverPort is not answering yet")
                        }
                        AppState.server.value = ServerState.Ready(serverPort, pairingUrl)
                    }
                }
            }

            val exit = proc.waitFor()
            if (process === proc) process = null
            if (generation == run) {
                releaseWakeLock()
                if (!stopping) {
                    val message = "The local engine exited (code $exit)."
                    Logs.add("[server] $message")
                    AppState.server.value = ServerState.Failed(message)
                }
            }
        } catch (t: Throwable) {
            if (generation == run) {
                runCatching { process?.destroy() }
                process = null
                releaseWakeLock()
                val message = t.message ?: t.javaClass.simpleName
                Logs.add("[server] $message")
                AppState.server.value = ServerState.Failed(message)
            }
        }
    }

    private fun awaitServer(port: Int): Boolean {
        repeat(20) {
            val connection = runCatching {
                (URL("http://127.0.0.1:$port/").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 1000
                    readTimeout = 1000
                    instanceFollowRedirects = false
                }
            }.getOrNull() ?: return@repeat
            try {
                val code = connection.responseCode
                if (code in 200..399) return true
            } catch (_: Throwable) {

            } finally {
                runCatching { connection.disconnect() }
            }
            Thread.sleep(250)
        }
        return false
    }

    private fun findFreePort(): Int =
        ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1")).use { it.localPort }

    private fun acquireWakeLock(context: Context) {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val manager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = manager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "DeepAICode:server"
            ).apply {
                setReferenceCounted(false)
                acquire()
            }
        }.onFailure { Logs.add("[server] wake lock unavailable: ${it.message}") }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
    }
}
// Mad By Jamal • Asynctric
