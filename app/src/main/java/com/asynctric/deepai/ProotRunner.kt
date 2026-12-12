// Mad By Jamal • Asynctric
package com.asynctric.deepai

import java.io.File

object ProotRunner {

    const val GUEST_NODE = "/opt/node/bin/node"
    const val GUEST_ENV = "/usr/bin/env"
    const val GUEST_BASH = "/bin/bash"

    fun command(
        workdirGuest: String,
        binds: List<Pair<File, String>>,
        guestArgv: List<String>
    ): List<String> {
        val command = mutableListOf(
            RuntimePaths.proot.absolutePath,
            "--kill-on-exit",
            "--link2symlink",
            "-0",
            "-r", RuntimePaths.rootfs.absolutePath,
            "-w", workdirGuest,
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys"
        )
        for ((host, guest) in binds) {
            command.add("-b")
            command.add("${host.absolutePath}:$guest")
        }
        command.addAll(guestArgv)
        return command
    }

    fun builder(command: List<String>): ProcessBuilder {
        RuntimePaths.work.mkdirs()
        val builder = ProcessBuilder(command)
        builder.directory(RuntimePaths.work)
        val env = builder.environment()
        env.remove("LD_PRELOAD")
        env.remove("LD_LIBRARY_PATH")
        env.remove("NODE_OPTIONS")
        env.remove("NODE_EXTRA_CA_CERTS")
        env.remove("SSL_CERT_FILE")
        env.remove("SSL_CERT_DIR")
        env["PROOT_TMP_DIR"] = RuntimePaths.tmp.absolutePath
        env["PROOT_LOADER"] = RuntimePaths.loader.absolutePath
        env["LD_LIBRARY_PATH"] = RuntimePaths.lib.absolutePath
        env["TMPDIR"] = RuntimePaths.tmp.absolutePath
        return builder
    }

    fun guestEnv(vararg values: Pair<String, String>, argv: List<String>): List<String> {
        val out = mutableListOf(GUEST_ENV, "-i")
        values.forEach { out.add("${it.first}=${it.second}") }
        out.addAll(argv)
        return out
    }

    fun run(command: List<String>, prefix: String = ""): Int {
        val builder = builder(command)
        builder.redirectErrorStream(true)
        val process = builder.start()
        process.inputStream.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                if (line.isNotBlank()) {
                    Logs.add(if (prefix.isEmpty()) line else "$prefix$line")
                }
            }
        }
        return process.waitFor()
    }
}
// Mad By Jamal • Asynctric
