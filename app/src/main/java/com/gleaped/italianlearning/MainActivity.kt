package com.gleaped.italianlearning

import com.gleaped.italianlearning.domain.speech.RecordedVoices
import com.gleaped.italianlearning.widget.TodayWidget
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.gleaped.italianlearning.data.settings.Settings
import com.gleaped.italianlearning.domain.profile.LearnerName
import com.gleaped.italianlearning.reminders.DeepLinks
import com.gleaped.italianlearning.speech.AnswerRecorder
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.navigation.AppNavigation
import com.gleaped.italianlearning.ui.navigation.PendingDeepLink
import com.gleaped.italianlearning.ui.onboarding.WelcomeScreen
import com.gleaped.italianlearning.ui.reading.SharedIn
import com.gleaped.italianlearning.ui.theme.ItalianoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZonedDateTime

class MainActivity : ComponentActivity() {

    /** Set when a notification opened (or re-opened) the app; consumed by [AppNavigation]. */
    private var pendingDeepLink by mutableStateOf<PendingDeepLink?>(null)
    private var deepLinkCounter = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as ItalianoApp).container
        // Only a fresh launch: after recreation the launch intent was already handled.
        if (savedInstanceState == null) handleIntent(intent)
        // Warm the content cache in the background so the course map opens instantly, and the scenes for the day's plan.
        lifecycleScope.launch { container.content.load() }
        lifecycleScope.launch { container.conversations.scenarios() }
        if (savedInstanceState == null && pendingDeepLink == null && !container.firstScreenReady) keepStartPicture(container)
        // Once a week, a while after opening so it is in nobody's way, the app keeps a copy of everything.
        if (savedInstanceState == null) {
            container.appScope.launch {
                delay(20_000)
                container.snapshots.takeIfDue()
            }
        }
        // Left open past midnight, the app moves on to the new day by itself.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    container.learning.refreshDay()
                    val now = ZonedDateTime.now()
                    val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                    delay(Duration.between(now, midnight).toMillis() + 1_000)
                }
            }
        }
        setContent {
            val loaded by container.settings.settings.collectAsStateWithLifecycle<Settings?>(initialValue = null)
            val settings = loaded ?: Settings(onboarded = true)
            LaunchedEffect(settings.speechRate) { container.tts.setRate(settings.speechRate) }
            LaunchedEffect(settings.voiceStyle) { container.tts.voiceStyle = settings.voiceStyle }
            LaunchedEffect(settings.displayName) { container.tts.learnerName = LearnerName.clean(settings.displayName) }
            LaunchedEffect(settings.voiceName) { container.tts.setPreferredVoice(settings.voiceName) }
            CompositionLocalProvider(LocalAppContainer provides container) {
                ItalianoTheme(themeMode = settings.themeMode, textSize = settings.textSize, uiStyle = settings.uiStyle) {
                    if (loaded != null && !settings.onboarded) {
                        SideEffect { container.firstScreenReady = true }
                        WelcomeScreen(
                            onFinish = { chosen ->
                                container.appScope.launch {
                                    if (!container.settings.finishWelcome(chosen.name, chosen.startLevel, chosen.voiceStyle)) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(applicationContext, "The phone is full, so this could not be saved. Free some space and tap again.", Toast.LENGTH_LONG).show()
                                        }
                                        return@launch
                                    }
                                    if (chosen.downloadVoices) container.voicePack.downloadAll(RecordedVoices.parse(chosen.voiceStyle))
                                }
                            },
                        )
                    } else {
                        AppNavigation(
                            deepLink = pendingDeepLink,
                            onDeepLinkHandled = { handled -> if (pendingDeepLink == handled) pendingDeepLink = null },
                        )
                    }
                }
            }
        }
    }

    /** Keeps the phone's start picture up until Oggi has something to show, for a second and a half at the most: no empty page, no turning circle. */
    private fun keepStartPicture(container: AppContainer) {
        val page = findViewById<View>(android.R.id.content)
        val started = System.nanoTime()
        page.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!container.firstScreenReady && System.nanoTime() - started < START_PICTURE_NANOS) return false
                page.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    /** The app redraws itself when the phone is turned or goes dark, so nothing being written or said is lost. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The status bar icons follow light and dark mode.
        enableEdgeToEdge()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (SharedIn.take(intent)) return
        val target = DeepLinks.parse(intent) ?: return
        pendingDeepLink = PendingDeepLink(target, ++deepLinkCounter)
    }

    override fun onStart() {
        super.onStart()
        // Opening the app ends "quiet mode" and re-arms the next reminder.
        val container = (application as ItalianoApp).container
        lifecycleScope.launch {
            container.settings.markOpened(System.currentTimeMillis())
            runCatching { container.reminderScheduler.reschedule() }
            runCatching { container.reminderScheduler.scheduleCall() }
            // A few new core words a day; a failure here must not affect the app.
            runCatching { container.coreDeck.topUp() }
        }
    }

    override fun onStop() {
        super.onStop()
        // The Whisper model takes memory about the size of its file; it is reloaded in a moment when next used.
        val container = (application as ItalianoApp).container
        // A lesson does not read on from a pocket; Radio and In cammino, which are meant to, have players of their own.
        container.tts.stop()
        AnswerRecorder.interruptPlayback()
        container.appScope.launch {
            runCatching { container.whisper.release() }
            runCatching { container.parakeet.release() }
            runCatching { container.partner.release() }
        }
        // Keep the home-screen widget in step with what was just practised.
        TodayWidget.refresh(this)
    }

    private companion object {
        const val START_PICTURE_NANOS = 1_500_000_000L
    }
}
