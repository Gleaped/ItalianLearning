package com.gleaped.italianlearning.ui.session

import com.gleaped.italianlearning.domain.practice.ActiveSession
import com.gleaped.italianlearning.domain.practice.SessionLog
import com.gleaped.italianlearning.domain.practice.SessionStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** The guided session under way, if any. Kept in memory: after the app is closed, Today offers a fresh plan. */
object GuidedSessionHolder {
    private val _state = MutableStateFlow<ActiveSession?>(null)
    val state: StateFlow<ActiveSession?> = _state

    /** The day's session that has just ended, for the closing screen. */
    var ended: ActiveSession? = null
        private set

    /** [daily] is false for a Palestra revisit chain, which doesn't mark the day's session done. */
    fun start(steps: List<SessionStep>, daily: Boolean = true): SessionStep? {
        if (steps.isEmpty()) return null
        _state.value = ActiveSession(steps, daily = daily)
        return steps.first()
    }

    /**
     * Marks the current step done, or [skipped], and returns the next one. Null when the session is
     * over: it is then cleared and kept in [ended].
     */
    fun advance(skipped: Boolean = false): SessionStep? {
        val next = _state.value?.advance(skipped) ?: return null
        if (next.finished) {
            ended = next
            _state.value = null
        } else {
            _state.value = next
        }
        return next.current
    }

    /** Notes something that went well; nothing happens outside a session. */
    fun note(change: (SessionLog) -> SessionLog) {
        _state.update { it?.copy(log = change(it.log)) }
    }

    /** Ends the session here and returns it as it stood. */
    fun stop(): ActiveSession? {
        val now = _state.value
        ended = now
        _state.value = null
        return now
    }
}
