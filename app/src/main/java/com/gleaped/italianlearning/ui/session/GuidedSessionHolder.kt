package com.gleaped.italianlearning.ui.session

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.gleaped.italianlearning.domain.practice.ActiveSession
import com.gleaped.italianlearning.domain.practice.SessionLog
import com.gleaped.italianlearning.domain.practice.SessionSave
import com.gleaped.italianlearning.domain.practice.SessionStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * The guided session under way, if any. The day's session is also kept on the phone, so it goes on
 * where it was after the app has been closed; the next day starts with a fresh plan.
 */
object GuidedSessionHolder {
    private var prefs: SharedPreferences? = null

    /** Picks up the day's session after the app was closed, and keeps it from here on. Called once, at start. */
    fun attach(context: Context) {
        val store = context.applicationContext.getSharedPreferences("guided_session", Context.MODE_PRIVATE)
        prefs = store
        day = LocalDate.now().toEpochDay()
        if (_state.value == null) _state.value = SessionSave.decode(store.getString(KEY, null), day)
    }

    private fun keep() {
        val now = _state.value?.takeIf { it.daily }
        prefs?.edit { if (now == null) remove(KEY) else putString(KEY, SessionSave.encode(now, day)) }
    }

    /** Lets go of a day's session begun before today, when the app comes back to the front the morning after. */
    fun dropYesterday() {
        if (_state.value?.daily != true || day == LocalDate.now().toEpochDay()) return
        _state.value = null
        keep()
    }

    private const val KEY = "session"

    /** The day the session under way was begun on. */
    private var day = LocalDate.now().toEpochDay()
    private val _state = MutableStateFlow<ActiveSession?>(null)
    val state: StateFlow<ActiveSession?> = _state

    /** A conversation has begun and is not over: skipping it now would lose it. */
    val talking = MutableStateFlow(false)

    /** The day's session that has just ended, for the closing screen. */
    var ended: ActiveSession? = null
        private set

    /** [daily] is false for a Palestra revisit chain, which doesn't mark the day's session done. */
    fun start(steps: List<SessionStep>, daily: Boolean = true): SessionStep? {
        if (steps.isEmpty()) return null
        day = LocalDate.now().toEpochDay()
        _state.value = ActiveSession(steps, daily = daily)
        keep()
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
        keep()
        return next.current
    }

    /** Notes something that went well; nothing happens outside a session. */
    fun note(change: (SessionLog) -> SessionLog) {
        _state.update { it?.copy(log = change(it.log)) }
        keep()
    }

    /** The learner answered, said or rated something: from now on, stopping still counts the day. */
    fun touch() {
        if (_state.value?.touched != false) return
        _state.update { it?.copy(touched = true) }
        keep()
    }

    /** Ends the session here and returns it as it stood. */
    fun stop(): ActiveSession? {
        val now = _state.value
        ended = now
        _state.value = null
        keep()
        return now
    }
}
