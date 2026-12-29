package com.example.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MicOwner {
    NONE,
    TUNER,
    RECORDER,
}

/**
 * Single owner coordinator for microphone capture (Tuner vs Recorder) and audio conflicts.
 * Guarantees AudioRecord is never opened simultaneously by two features.
 */
class AudioCoordinator {
    private val _micOwner = MutableStateFlow(MicOwner.NONE)
    val micOwner: StateFlow<MicOwner> = _micOwner.asStateFlow()

    @Synchronized
    fun acquireMic(requested: MicOwner): Boolean {
        return when (_micOwner.value) {
            MicOwner.NONE, requested -> {
                _micOwner.value = requested
                true
            }
            else -> false
        }
    }

    @Synchronized
    fun releaseMic(owner: MicOwner) {
        if (_micOwner.value == owner) {
            _micOwner.value = MicOwner.NONE
        }
    }

    @Synchronized
    fun forceTransfer(newOwner: MicOwner) {
        _micOwner.value = newOwner
    }
}
