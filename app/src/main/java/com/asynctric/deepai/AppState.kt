// Mad By Jamal • Asynctric
package com.asynctric.deepai

import kotlinx.coroutines.flow.MutableStateFlow

sealed interface InstallState {
    object Idle : InstallState
    data class Working(
        val title: String,
        val detail: String = "",
        val progress: Int? = null,

        val step: Int = -1
    ) : InstallState

    object Done : InstallState
    data class Failed(val message: String, val detail: String = "") : InstallState
}

sealed interface ServerState {
    object Stopped : ServerState
    object Starting : ServerState
    data class Ready(val port: Int, val pairingUrl: String?) : ServerState
    data class Failed(val message: String) : ServerState
}

object AppState {
    val install = MutableStateFlow<InstallState>(InstallState.Idle)
    val server = MutableStateFlow<ServerState>(ServerState.Stopped)
}
// Mad By Jamal • Asynctric
