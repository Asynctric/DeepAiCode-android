// Mad By Jamal • Asynctric
package com.asynctric.deepai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object Logs {

    private const val MAX_LINES = 1200
    private const val MAX_LINE = 4000

    private val lock = Any()
    private val buffer = ArrayDeque<String>()
    private val mutable = MutableStateFlow("")
    val text: StateFlow<String> = mutable

    fun add(line: String) {
        val clean = stripAnsi(line).take(MAX_LINE)
        synchronized(lock) {
            buffer.addLast(clean)
            while (buffer.size > MAX_LINES) buffer.removeFirst()
            mutable.value = buffer.joinToString("\n")
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            mutable.value = ""
        }
    }

    private fun stripAnsi(value: String): String {
        if (value.indexOf('\u001B') < 0) return value
        return value.replace(Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]"), "")
    }
}
// Mad By Jamal • Asynctric
