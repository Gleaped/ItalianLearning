package com.gleaped.italianlearning.ui.session

import com.gleaped.italianlearning.domain.practice.ActiveSession
import com.gleaped.italianlearning.domain.practice.SessionStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The guided session under way, if any. Kept in memory: after the app is closed, Today offers a fresh plan. */
object GuidedSessionHolder {
    private val _state = MutableStateFlow<ActiveSession?>(null)
    val state: StateFlow<ActiveSession?> = _state

    fun start(steps: List<SessionStep>): SessionStep? {
        if (steps.isEmpty()) return null
        _state.value = ActiveSession(steps)
        return steps.first()
    }

    /** Marks the current step done and returns the next one, or null when the session is over (it is then cleared). */
    fun advance(): SessionStep? {
        val next = _state.value?.advance() ?: return null
        _state.value = if (next.finished) null else next
        return next.current
    }

    fun stop() {
        _state.value = null
    }
}
