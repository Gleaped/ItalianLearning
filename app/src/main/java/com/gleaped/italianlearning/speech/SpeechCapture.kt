package com.gleaped.italianlearning.speech

import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontStyle
import android.provider.Settings
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gleaped.italianlearning.ui.components.KeepScreenOn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.settings.Settings as AppSettings
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.gleaped.italianlearning.R
import com.gleaped.italianlearning.domain.speech.LanguageCheck
import com.gleaped.italianlearning.domain.speech.LongRecording
import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.domain.speech.SpokenWords

/** Why speech could not be used; the caller then offers typing or skipping. */
enum class SpeechUnavailable { PERMISSION_DENIED, NO_RECOGNIZER, LANGUAGE_UNAVAILABLE }

/**
 * Microphone button using Android's SpeechRecognizer with it-IT.
 * RECORD_AUDIO is requested the first time the learner taps the mic.
 */
@Composable
fun SpeechCapture(
    enabled: Boolean,
    onResult: (List<String>) -> Unit,
    onUnavailable: (SpeechUnavailable) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The sentence the learner is meant to say, when there is one. Once every word of it has been heard
     * and the learner pauses, listening ends at once instead of waiting out the silence.
     */
    expected: String? = null,
    /** Hands-free: each new number (from 1) opens the microphone as if it had been tapped. */
    listenNow: Int = 0,
    /** Nothing was said while listening. */
    onSilence: () -> Unit = {},
    /** Listening ended with an error, so no answer is coming: hands-free then waits for a tap. */
    onFailure: () -> Unit = {},
    /** How long a pause may be before the answer counts as finished. */
    patience: Patience = Patience.REPEATING,
    /** Under the closed microphone. */
    invitation: String = "Tap the mic and speak",
    /** While it listens on through pauses ([Patience.joins]). */
    calmly: String = TAKE_YOUR_TIME,
) {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val tts = container.tts
    val whisper = container.whisper
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val parakeet = container.parakeet
    val whisperState by whisper.state.collectAsState()
    val parakeetState by parakeet.state.collectAsState()
    val chooseParakeet = settings.whisperModel == ParakeetEngine.ID
    val whisperModel = WhisperModel.of(settings.whisperModel)
    // An on-device recogniser is used only when switched on in Settings and its model is on the phone;
    // otherwise Android's recogniser.
    val useParakeet = settings.whisperEnabled && chooseParakeet && parakeetState.supported && parakeetState.installed
    val useWhisper = useParakeet || (
        settings.whisperEnabled && !chooseParakeet && whisperState.supported && whisperModel in whisperState.installed
        )
    val scope = rememberCoroutineScope()
    val whisperStop = remember { AtomicBoolean(false) }
    var whisperJob by remember { mutableStateOf<Job?>(null) }
    var transcribing by remember { mutableStateOf(false) }
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)
    val currentExpected by rememberUpdatedState(expected)
    val currentOnSilence by rememberUpdatedState(onSilence)
    val currentOnFailure by rememberUpdatedState(onFailure)
    val earlyStop = remember { AtomicBoolean(false) }
    // With Android's recogniser and a longer answer: what earlier stretches of it held, and whether the learner has said it is over.
    var soFar by remember { mutableStateOf("") }
    val finished = remember { AtomicBoolean(false) }
    val answerSince = remember { AtomicLong(0L) }
    var listening by remember { mutableStateOf(false) }
    var heardOut by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var partial by remember { mutableStateOf("") }
    // Not 0 while Android's recogniser owes a sign of life; each wait has its own number.
    var waiting by remember { mutableStateOf(0) }
    var waits by remember { mutableStateOf(0) }
    var level by remember { mutableStateOf(0f) }
    var offerOfflinePack by remember { mutableStateOf(false) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    // Load the Whisper model while the learner reads the step, not after they have spoken.
    LaunchedEffect(useWhisper, useParakeet, whisperModel) {
        when {
            useParakeet -> runCatching { parakeet.warm() }
            useWhisper -> runCatching { whisper.warm(whisperModel) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            whisperJob?.cancel()
            recognizer?.destroy()
            recognizer = null
        }
    }

    KeepScreenOn(listening || transcribing)
    // In the background the phone silences the microphone, and nobody expects the app to go on listening
    // from a pocket: leaving the app ends the turn, and a tap starts it again.
    fun giveUpTurn() {
        whisperJob?.cancel()
        recognizer?.cancel()
        listening = false
        transcribing = false
        level = 0f
        partial = ""
        soFar = ""
        status = null
        waiting = 0
    }

    fun awaitPhone() {
        waits++
        waiting = waits
    }

    /** Everything said is in: the answer goes to whoever asked. */
    fun deliver(alternatives: List<String>) {
        listening = false
        level = 0f
        partial = ""
        soFar = ""
        status = null
        waiting = 0
        currentOnResult(alternatives)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (listening || transcribing) giveUpTurn() }

    // A tap on a model while the microphone is open: the app must not take its own voice for the answer.
    LaunchedEffect(tts) {
        // Once the learner has finished speaking the microphone is closed and the answer on its way: that is kept.
        tts.started.drop(1).collect { if (listening && !transcribing && !heardOut) giveUpTurn() }
    }

    fun start() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            currentOnUnavailable(SpeechUnavailable.NO_RECOGNIZER)
            return
        }
        // The phone's on-device recogniser (Android 12+) answers sooner than one that may go to a server.
        // If it lacks Italian or fails, the ordinary recogniser is used from then on.
        val onDevice = OnDeviceRecognition.usable(context)
        val r = recognizer ?: OnDeviceRecognition.create(context, onDevice).also { created ->
            created.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (!finished.get()) waiting = 0
                    status = if (patience.joins) calmly else "Parla pure… (speak now)"
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) {
                    // About -2 dB is silence and 10 dB is loud speech; the bar only shows that the mic hears something.
                    level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    heardOut = true
                    status = "Un attimo…"
                    awaitPhone()
                }

                override fun onError(error: Int) {
                    waiting = 0
                    // Nothing more came after a pause: what was said before it is the answer.
                    if (soFar.isNotBlank()) {
                        deliver(listOf(soFar))
                        return
                    }
                    listening = false
                    level = 0f
                    if (onDevice && OnDeviceRecognition.shouldFallBack(error)) {
                        OnDeviceRecognition.failed = true
                        recognizer?.destroy()
                        recognizer = null
                        start()
                        return
                    }
                    when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            currentOnUnavailable(SpeechUnavailable.PERMISSION_DENIED)
                        ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE -> {
                            status = "Italian speech recognition isn't installed on this device."
                            offerOfflinePack = true
                            currentOnUnavailable(SpeechUnavailable.LANGUAGE_UNAVAILABLE)
                        }
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                        {
                            status = "Speech recognition isn't available offline. Try typing instead."
                            offerOfflinePack = true
                            currentOnFailure()
                        }
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            status = "Didn't catch that. Tap the mic and try again."
                            currentOnSilence()
                        }
                        else -> {
                            status = "Something went wrong. Try again or type instead."
                            currentOnFailure()
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    waiting = 0
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        .map { "$soFar $it".trim() }.filter { it.isNotBlank() }
                    // A pause is not the end of a longer answer: listen on until the learner says so or stays silent.
                    if (patience.joins && list.isNotEmpty() && !finished.get() && System.currentTimeMillis() - answerSince.get() < patience.maxMs) {
                        soFar = list.first()
                        partial = soFar
                        heardOut = false
                        scope.launch {
                            delay(RESTART_MS)
                            when {
                                !listening || soFar.isBlank() -> Unit
                                finished.get() -> deliver(listOf(soFar))
                                else -> {
                                    awaitPhone()
                                    recognizer?.startListening(recognitionIntent(context, patience))
                                }
                            }
                        }
                        return
                    }
                    listening = false
                    level = 0f
                    partial = ""
                    soFar = ""
                    if (list.isEmpty()) {
                        status = "Didn't catch that. Tap the mic and try again."
                        currentOnSilence()
                    } else {
                        status = null
                        currentOnResult(list)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    // The words appear as they are recognised, so the learner sees at once that the phone hears them.
                    val now = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    partial = "$soFar $now".trim()
                    // The whole sentence has been said: finish now rather than wait for Android's silence timeout.
                    val target = currentExpected
                    if (target != null && partial.isNotBlank() && !earlyStop.get() && SpokenWords.coversAll(partial, target)) {
                        earlyStop.set(true)
                        recognizer?.stopListening()
                        awaitPhone()
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizer = created
        }
        // The microphone must not pick up the app's own voice.
        tts.stop()
        listening = true
        heardOut = false
        partial = ""
        offerOfflinePack = false
        status = "Ascolto…"
        earlyStop.set(false)
        finished.set(false)
        soFar = ""
        answerSince.set(System.currentTimeMillis())
        awaitPhone()
        r.startListening(recognitionIntent(context, patience))
    }

    fun startWhisper() {
        // The microphone must not pick up the app's own voice.
        tts.stop()
        whisperStop.set(false)
        earlyStop.set(false)
        listening = true
        transcribing = false
        partial = ""
        offerOfflinePack = false
        status = if (patience.joins) calmly else "Ascolto…"
        val engine: suspend (FloatArray) -> String? =
            if (useParakeet) { samples -> parakeet.transcribe(samples) } else { samples -> whisper.transcribe(whisperModel, samples) }
        // The models hear half a minute at a time.
        suspend fun hear(samples: FloatArray): String? {
            val said = ArrayList<String>()
            for (piece in LongRecording.pieces(samples)) said += (engine(piece) ?: return null).trim()
            return said.filter { it.isNotBlank() }.joinToString(" ")
        }
        whisperJob = scope.launch {
            // While the learner speaks, the words so far are transcribed about once a second and shown,
            // like Android's recogniser does. If the last of these already covers everything said, it is
            // the answer, so there is no wait once the learner stops.
            val live = LiveAudio(patience)
            var liveText: String? = null
            var liveCount = 0
            var recordingDone = false
            val liveJob = launch {
                var waited = 0L
                while (isActive && !recordingDone) {
                    delay(LIVE_STEP_MS)
                    waited += LIVE_STEP_MS
                    // Every word of the sentence is in and the learner has paused: stop listening now.
                    val target = currentExpected
                    if (target != null && live.quietMillis >= EARLY_STOP_QUIET_MS &&
                        liveText?.let { SpokenWords.coversAll(it, target) } == true
                    ) {
                        earlyStop.set(true)
                    }
                    if (waited < LIVE_INTERVAL_MS) continue
                    waited = 0L
                    val ready = live.ready
                    if (!live.heardSpeech || ready <= liveCount) continue
                    // Beyond what the model hears at once, the words so far stay on screen and the rest is read at the end.
                    if (ready > LongRecording.MAX_SECONDS * LongRecording.RATE) break
                    val started = System.currentTimeMillis()
                    val text = engine(live.snapshot()) ?: break
                    liveText = text
                    liveCount = ready
                    if (text.isNotBlank() && !recordingDone) partial = text
                    // On a phone too slow to keep up, live passes would only delay the final answer.
                    if (System.currentTimeMillis() - started > LIVE_TOO_SLOW_MS) break
                }
            }
            try {
                val recording = WhisperRecorder.record(onLevel = { level = it }, stopRequested = { whisperStop.get() || earlyStop.get() }, live = live, patience = patience)
                recordingDone = true
                level = 0f
                if (recording == null) {
                    status = "The microphone could not be opened. Try again or type instead."
                    currentOnFailure()
                    return@launch
                }
                if (!recording.heardSpeech) {
                    status = "Didn't catch that. Tap the mic and try again."
                    currentOnSilence()
                    return@launch
                }
                transcribing = true
                status = "Sto trascrivendo… (transcribing)"
                liveJob.join()
                // The last live pass is the answer if it heard all the speech, or if it already held the whole sentence.
                val covered = liveText?.takeIf { text ->
                    liveCount >= recording.samples.size || (earlyStop.get() && currentExpected?.let { SpokenWords.coversAll(text, it) } == true)
                }
                var text = covered ?: hear(recording.samples)
                // Parakeet picks the language itself; an answer that doesn't look Italian is heard again by
                // Whisper, told it is Italian, when a Whisper model is on the phone.
                if (useParakeet && !text.isNullOrBlank()) {
                    val target = currentExpected
                    val recheck = WhisperModel.byAccuracy.firstOrNull { whisperState.supported && it in whisperState.installed }
                    if (recheck != null && (target == null || !SpokenWords.coversAll(text, target))) {
                        val known = container.dictionary.ranks(LanguageCheck.forms(text)).keys
                        if (LanguageCheck.looksForeign(text, known)) {
                            status = "Riascolto in italiano… (checking in Italian)"
                            val again = LongRecording.pieces(recording.samples).map { whisper.transcribe(recheck, it).orEmpty().trim() }
                            text = again.joinToString(" ").trim().ifBlank { text }
                            // On a phone with little memory the two together could get the app closed.
                            if (container.parakeet.shortOfMemory) whisper.release()
                        }
                    }
                }
                if (text.isNullOrBlank()) {
                    status = if (text == null) {
                        "The on-device recogniser could not start. Turn it off in Settings → Parlare, or try again."
                    } else {
                        "Didn't catch that. Tap the mic and try again."
                    }
                    if (text == null) currentOnFailure() else currentOnSilence()
                } else {
                    status = null
                    currentOnResult(listOf(text))
                }
            } finally {
                liveJob.cancel()
                listening = false
                transcribing = false
                level = 0f
            }
        }
    }

    // A recogniser that dies or loses its server may never call back, and the microphone would stay on "Un attimo…".
    LaunchedEffect(waiting) {
        if (waiting == 0) return@LaunchedEffect
        delay(ANSWER_LIMIT_MS)
        if (!listening || transcribing) return@LaunchedEffect
        val heard = partial.ifBlank { soFar }
        recognizer?.destroy()
        recognizer = null
        if (heard.isNotBlank()) {
            deliver(listOf(heard))
        } else {
            if (OnDeviceRecognition.usable(context)) OnDeviceRecognition.failed = true
            giveUpTurn()
            status = "The phone's speech recognition didn't answer. Tap the mic and try again."
            currentOnFailure()
        }
    }

    fun begin() = if (useWhisper) startWhisper() else start()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else currentOnUnavailable(SpeechUnavailable.PERMISSION_DENIED)
    }

    fun tapToSpeak() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            begin()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun finish() {
        finished.set(true)
        if (useWhisper) {
            whisperStop.set(true)
        } else {
            recognizer?.stopListening()
            if (waiting == 0) awaitPhone()
        }
    }

    LaunchedEffect(listenNow) {
        if (listenNow > 0 && enabled && !listening && !transcribing) tapToSpeak()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledIconButton(
            onClick = {
                if (listening) finish() else tapToSpeak()
            },
            enabled = enabled && !transcribing,
            modifier = Modifier.size(72.dp),
            colors = if (listening) {
                IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.secondary)
            } else {
                IconButtonDefaults.filledIconButtonColors()
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = if (listening) "Stop listening" else "Speak",
                modifier = Modifier.size(36.dp),
            )
        }
        Text(
            text = status ?: if (listening) "Ascolto…" else invitation,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        if (listening && !transcribing) {
            ProgressBar(progress = { level }, modifier = Modifier.fillMaxWidth(0.5f))
            if (partial.isNotBlank()) {
                Text(
                    text = "“$partial”",
                    style = MaterialTheme.typography.bodyLarge,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                )
            }
            if (patience.joins) OutlinedButton(onClick = { finish() }) { Text("Ho finito") }
        }
        if (offerOfflinePack && !listening) {
            TextButton(onClick = {
                // Opens the phone's voice input settings, where the Italian offline pack can be added.
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }) { Text("Get Italian offline speech") }
        }
    }
}

/** How often an on-device recogniser re-reads the growing recording to show the words so far. */
private const val LIVE_INTERVAL_MS = 900L
private const val LIVE_STEP_MS = 100L
private const val LIVE_TOO_SLOW_MS = 1_500L
private const val EARLY_STOP_QUIET_MS = 400

/** A breath between two stretches of one answer, so that the recogniser is ready again. */
private const val RESTART_MS = 120L

/** How long Android's recogniser may take to open the microphone or to answer once it has closed it. */
private const val ANSWER_LIMIT_MS = 10_000L

private const val TAKE_YOUR_TIME = "Parla con calma… (take your time)"

private fun recognitionIntent(context: Context, patience: Patience): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "it-IT")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        // Not every phone listens to these; where it does, a pause to think is allowed.
        if (patience != Patience.REPEATING) {
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, patience.silenceMs)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, patience.silenceMs)
        }
    }

// SpeechRecognizer.ERROR_LANGUAGE_* were added in API 31; values inlined so minSdk 26 is fine.
private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
private const val ERROR_LANGUAGE_UNAVAILABLE = 13

/** Prefers the phone's on-device recogniser where there is one, until it fails once in this run of the app. */
private object OnDeviceRecognition {
    @Volatile var failed = false

    fun usable(context: Context): Boolean =
        !failed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    fun create(context: Context, onDevice: Boolean): SpeechRecognizer =
        if (onDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }

    /** Errors that mean the on-device recogniser cannot do Italian here, rather than that nothing was said. */
    fun shouldFallBack(error: Int): Boolean = error in setOf(
        ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE,
        SpeechRecognizer.ERROR_SERVER,
        ERROR_SERVER_DISCONNECTED, ERROR_CANNOT_CHECK_SUPPORT,
    )
}

private const val ERROR_SERVER_DISCONNECTED = 11
private const val ERROR_CANNOT_CHECK_SUPPORT = 14
