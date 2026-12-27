package com.gleaped.italianlearning.data.settings

import com.gleaped.italianlearning.domain.reminders.PlanHint
import com.gleaped.italianlearning.domain.backup.PreferenceCodec
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.gleaped.italianlearning.domain.practice.SessionLength
import com.gleaped.italianlearning.domain.practice.WalkRound
import com.gleaped.italianlearning.domain.progress.HeardWords
import com.gleaped.italianlearning.domain.profile.WhatsNew
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.speech.QuietSpeech
import com.gleaped.italianlearning.domain.srs.CoreDeck
import com.gleaped.italianlearning.domain.feedback.ErrorEntry
import com.gleaped.italianlearning.domain.feedback.ErrorLog
import com.gleaped.italianlearning.domain.practice.EarResult
import com.gleaped.italianlearning.domain.practice.EarTest
import com.gleaped.italianlearning.domain.practice.LiveLadder
import com.gleaped.italianlearning.domain.practice.RealLog
import com.gleaped.italianlearning.domain.practice.RealOpen
import com.gleaped.italianlearning.domain.practice.RealSession
import com.gleaped.italianlearning.domain.practice.SoundDrill
import com.gleaped.italianlearning.domain.practice.SoundScore
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gleaped.italianlearning.domain.progress.LessonCheckpoint
import com.gleaped.italianlearning.domain.progress.LessonCheckpointCodec
import com.gleaped.italianlearning.domain.dictionary.RecentLookups
import com.gleaped.italianlearning.domain.profile.LearnerName
import com.gleaped.italianlearning.domain.profile.OwnGoal
import com.gleaped.italianlearning.domain.reminders.ReminderKind
import com.gleaped.italianlearning.domain.reminders.TipSelector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Look of the app: the Majorca tile design, or the original basil-and-cream look. */
enum class UiStyle { MAJORCA, LEGACY }

/** Text-size setting; [scale] multiplies the whole type scale. */
enum class TextSize(val scale: Float, val label: String) {
    SMALL(0.9f, "S"),
    MEDIUM(1.0f, "M"),
    LARGE(1.15f, "L"),
    EXTRA_LARGE(1.3f, "XL"),
}

/** Fallback when the learner skipped the name prompt; used in dialogues that address them. */
const val DEFAULT_LEARNER_NAME = "Alex"

data class Settings(
    val speechRate: Float = 0.9f,
    val autoPlayAudio: Boolean = true,
    val speechPracticeEnabled: Boolean = true,
    /** "Can't talk now": speaking steps are typed until this time. 0 = not set. */
    val quietSpeechUntilMillis: Long = 0L,
    /** Name of the Italian voice chosen in Settings; blank = the best one installed. */
    val voiceName: String = "",
    /** Recorded voices, "main,second" codes (domain/speech/RecordedVoices.parse); "" = Chiara and Marco. */
    val voiceStyle: String = "",
    /** In role-plays the partner's line is heard before its text is shown. */
    val listenFirst: Boolean = true,
    /** In Conversazione the microphone opens by itself after the partner has spoken. */
    val handsFree: Boolean = false,
    val dailyNewCards: Int = 10,
    /** Target chance of recalling a review card when it falls due, in percent (80 to 95). */
    val desiredRetentionPercent: Int = 90,
    /** The review scheduler follows how well this learner really remembers. */
    val adaptPace: Boolean = true,
    val unlockAllUnits: Boolean = false,
    /** Where the learner joined the course; it can be changed at any time. */
    val startLevel: StartLevel = StartLevel.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val uiStyle: UiStyle = UiStyle.MAJORCA,
    val remindersPaused: Boolean = false,
    /** No reminders for the rest of a day on which the learner has practised. */
    val quietAfterPractice: Boolean = true,
    /** "Pronto?" rings by itself once a day, at a time nobody knows. Off until asked for. */
    val surpriseCalls: Boolean = false,
    /** When the next one comes, 0 when none is set. */
    val nextCallMillis: Long = 0,
    /** 0 = never opened. */
    val lastOpenedMillis: Long = 0L,
    /** 0 = never fired. */
    val lastReminderFiredMillis: Long = 0L,
    /** Which reminder kinds may be sent (all on by default). */
    val reminderGrammar: Boolean = true,
    val reminderReview: Boolean = true,
    val reminderNextLesson: Boolean = true,
    val textSize: TextSize = TextSize.MEDIUM,
    /** The learner's name as typed; blank until set. */
    val userName: String = "",
    /** What, or whom, the learner is learning Italian for, in their own words; blank until told. */
    val ownGoal: String = "",
    /** True once the first-run welcome (name prompt) has been answered or skipped. */
    val onboarded: Boolean = false,
    /** The day of the CELI 3 exam as an epoch day; 0 = not set. */
    val examDateEpochDay: Long = 0L,
    /** Id of the newest "what's new" note already dismissed; 0 = none. */
    val whatsNewSeen: Int = 0,
    /** Monday (epoch day) of the week whose recap was dismissed; 0 = never. */
    val recapSeenWeek: Long = 0L,
    /** Core words added to the review deck each day; 0 = off. */
    val coreWordsPerDay: Int = CoreDeck.DEFAULT_PER_DAY,
    /** Optional on-device Whisper recogniser for speaking steps; off until the learner turns it on. */
    val whisperEnabled: Boolean = false,
    /** Id of the chosen Whisper model (see WhisperModel). */
    val whisperModel: String = "base",
) {
    /** Whether speaking steps use the microphone right now. */
    fun speechNow(nowMillis: Long = System.currentTimeMillis()): Boolean =
        speechPracticeEnabled && !QuietSpeech.active(quietSpeechUntilMillis, nowMillis)

    /** Name used in lesson dialogues. */
    val displayName: String get() = userName.trim().ifEmpty { DEFAULT_LEARNER_NAME }

    val allowedReminderKinds: Set<ReminderKind>
        get() = buildSet {
            if (reminderGrammar) add(ReminderKind.GRAMMAR)
            if (reminderReview) add(ReminderKind.REVIEW)
            if (reminderNextLesson) {
                add(ReminderKind.NEXT_LESSON)
                add(ReminderKind.STORY)
            }
        }
}

/** Reminder rotation state, kept apart from [Settings] so the UI does not recompose on every reminder. */
data class ReminderState(
    /** Increments with every reminder posted; drives [ReminderRotation]. */
    val sequence: Long = 0L,
    /** Grammar tip ids shown (in a notification or the challenge screen), oldest first. */
    val tipHistory: List<String> = emptyList(),
    /** Units the learner has opened (remedial ones feed grammar tips). */
    val openedUnitIds: Set<String> = emptySet(),
)

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    // A damaged file would otherwise stop the app at every start: begin again with the defaults.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    private object Keys {
        val speechRate = floatPreferencesKey("speech_rate")
        val autoPlay = booleanPreferencesKey("auto_play_audio")
        val speechPractice = booleanPreferencesKey("speech_practice")
        val dailyNewCards = intPreferencesKey("daily_new_cards")
        val adaptPace = booleanPreferencesKey("adapt_pace")
        val desiredRetention = intPreferencesKey("desired_retention")
        val unlockAll = booleanPreferencesKey("unlock_all_units")
        val startLevel = stringPreferencesKey("start_level")
        val theme = stringPreferencesKey("theme_mode")
        val uiStyle = stringPreferencesKey("ui_style")
        val remindersPaused = booleanPreferencesKey("reminders_paused")
        val lastOpened = longPreferencesKey("last_opened_millis")
        val lastFired = longPreferencesKey("last_reminder_fired_millis")
        val reminderGrammar = booleanPreferencesKey("reminder_kind_grammar")
        val reminderReview = booleanPreferencesKey("reminder_kind_review")
        val reminderNextLesson = booleanPreferencesKey("reminder_kind_next_lesson")
        val reminderSequence = longPreferencesKey("reminder_sequence")
        val tipHistory = stringPreferencesKey("tip_history")
        val openedUnits = stringSetPreferencesKey("opened_units")
        val recentLookups = stringPreferencesKey("recent_lookups")
        val textSize = stringPreferencesKey("text_size")
        val userName = stringPreferencesKey("user_name")
        val ownGoal = stringPreferencesKey("own_goal")
        val ownGoalAsked = booleanPreferencesKey("own_goal_asked")
        val voiceOffered = booleanPreferencesKey("voice_offered")
        val onboarded = booleanPreferencesKey("onboarded")
        val lessonCheckpoint = stringPreferencesKey("lesson_checkpoint")
        val voiceName = stringPreferencesKey("voice_name")
        val voiceStyle = stringPreferencesKey("voice_style")
        val listenFirst = booleanPreferencesKey("listen_first")
        val handsFree = booleanPreferencesKey("hands_free")
        val quietAfterPractice = booleanPreferencesKey("quiet_after_practice")
        val surpriseCalls = booleanPreferencesKey("surprise_calls")
        val nextCall = longPreferencesKey("next_call_millis")
        val quietSpeechUntil = longPreferencesKey("quiet_speech_until")
        val lastMixDay = longPreferencesKey("last_mix_day")
        val lastSpeakDay = longPreferencesKey("last_speak_day")
        val lastSessionDay = longPreferencesKey("last_session_day")
        val eveningWordsDay = longPreferencesKey("evening_words_day")
        val monthlyPutOffDay = longPreferencesKey("monthly_put_off_day")
        val planHint = stringPreferencesKey("plan_hint")
        val sessionCount = intPreferencesKey("session_count")
        val sessionLength = stringPreferencesKey("session_length")
        val reminderAsked = booleanPreferencesKey("reminder_asked")
        val errorLog = stringPreferencesKey("error_log")
        val soundScores = stringPreferencesKey("sound_scores")
        val soundSeconds = longPreferencesKey("sound_seconds")
        val radioWords = stringPreferencesKey("radio_words")
        val outsideWords = stringPreferencesKey("outside_words")
        val smallLadder = stringPreferencesKey("small_words_ladder")
        val earTests = stringPreferencesKey("ear_tests")
        val realLog = stringPreferencesKey("real_italian_log")
        val realOpen = stringPreferencesKey("real_italian_open")
        val liveLadder = stringPreferencesKey("live_ladder")
        val walked = stringPreferencesKey("walked_words")
        val examDate = longPreferencesKey("exam_date_epoch_day")
        val whatsNewSeen = intPreferencesKey("whats_new_seen")
        val recapSeenWeek = longPreferencesKey("recap_seen_week")
        val coreWordsPerDay = intPreferencesKey("core_words_per_day")
        val whisperEnabled = booleanPreferencesKey("whisper_enabled")
        val whisperModel = stringPreferencesKey("whisper_model")
        val coreNextRank = intPreferencesKey("core_next_rank")
        val coreLastDay = longPreferencesKey("core_last_day")
    }

    /** The lesson the learner left part-way, if any. */
    /** Lessons left half done, the newest first. */
    val lessonCheckpoints: Flow<List<LessonCheckpoint>> =
        store.data.map { LessonCheckpointCodec.decodeAll(it[Keys.lessonCheckpoint]) }.distinctUntilChanged()

    suspend fun lessonCheckpoint(lessonId: String): LessonCheckpoint? = lessonCheckpoints.first().firstOrNull { it.lessonId == lessonId }

    suspend fun saveLessonCheckpoint(checkpoint: LessonCheckpoint) =
        edit {
            val saved = LessonCheckpointCodec.decodeAll(it[Keys.lessonCheckpoint])
            it[Keys.lessonCheckpoint] = LessonCheckpointCodec.encodeAll(LessonCheckpointCodec.put(saved, checkpoint))
        }

    /** Every setting and counter that belongs to the learner rather than to this phone, for a backup. */
    suspend fun exportForBackup(): Map<String, String> =
        store.data.first().asMap().entries
            .filter { it.key.name !in PHONE_ONLY }
            .mapNotNull { (key, value) -> PreferenceCodec.encode(value)?.let { key.name to it } }
            .toMap()

    /** Puts back what [exportForBackup] saved; names this version does not know are ignored. */
    suspend fun importFromBackup(saved: Map<String, String>) {
        if (saved.isEmpty()) return
        store.edit { p ->
            saved.forEach { (name, raw) ->
                if (name in PHONE_ONLY) return@forEach
                when (val value = PreferenceCodec.decode(raw)) {
                    is Boolean -> p[booleanPreferencesKey(name)] = value
                    is Int -> p[intPreferencesKey(name)] = value
                    is Long -> p[longPreferencesKey(name)] = value
                    is Float -> p[floatPreferencesKey(name)] = value
                    is String -> p[stringPreferencesKey(name)] = value
                    is Set<*> -> p[stringSetPreferencesKey(name)] = value.filterIsInstance<String>().toSet()
                }
            }
        }
    }

    /** What a reset clears besides the progress itself: counters and logs, not choices. */
    suspend fun clearLearnerData() = edit { p ->
        listOf(
            Keys.errorLog, Keys.soundScores, Keys.soundSeconds, Keys.coreNextRank, Keys.coreLastDay, Keys.openedUnits,
            Keys.tipHistory, Keys.lastMixDay, Keys.lastSpeakDay, Keys.lastSessionDay, Keys.eveningWordsDay, Keys.sessionCount, Keys.recapSeenWeek,
            Keys.monthlyPutOffDay, Keys.planHint, Keys.radioWords, Keys.walked, Keys.liveLadder, Keys.outsideWords,
            Keys.realLog, Keys.realOpen, Keys.smallLadder, Keys.earTests,
        ).forEach { p.remove(it) }
    }

    /** That lesson is done, or starts over. */
    suspend fun clearLessonCheckpoint(lessonId: String) = edit {
        val left = LessonCheckpointCodec.remove(LessonCheckpointCodec.decodeAll(it[Keys.lessonCheckpoint]), lessonId)
        it[Keys.lessonCheckpoint] = LessonCheckpointCodec.encodeAll(left)
    }

    suspend fun clearLessonCheckpoints() = edit { it.remove(Keys.lessonCheckpoint) }

    val settings: Flow<Settings> = store.data.map { p ->
        val defaults = Settings()
        Settings(
            speechRate = p[Keys.speechRate] ?: defaults.speechRate,
            autoPlayAudio = p[Keys.autoPlay] ?: defaults.autoPlayAudio,
            speechPracticeEnabled = p[Keys.speechPractice] ?: defaults.speechPracticeEnabled,
            quietSpeechUntilMillis = p[Keys.quietSpeechUntil] ?: 0L,
            voiceName = p[Keys.voiceName] ?: defaults.voiceName,
            voiceStyle = p[Keys.voiceStyle] ?: defaults.voiceStyle,
            listenFirst = p[Keys.listenFirst] ?: defaults.listenFirst,
            handsFree = p[Keys.handsFree] ?: defaults.handsFree,
            dailyNewCards = p[Keys.dailyNewCards] ?: defaults.dailyNewCards,
            adaptPace = p[Keys.adaptPace] ?: defaults.adaptPace,
            desiredRetentionPercent = (p[Keys.desiredRetention] ?: defaults.desiredRetentionPercent).coerceIn(80, 95),
            unlockAllUnits = p[Keys.unlockAll] ?: defaults.unlockAllUnits,
            startLevel = StartLevel.of(p[Keys.startLevel]),
            uiStyle = p[Keys.uiStyle]?.let { name -> UiStyle.entries.firstOrNull { it.name == name } } ?: defaults.uiStyle,
            themeMode = p[Keys.theme]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: defaults.themeMode,
            remindersPaused = p[Keys.remindersPaused] ?: defaults.remindersPaused,
            quietAfterPractice = p[Keys.quietAfterPractice] ?: defaults.quietAfterPractice,
            surpriseCalls = p[Keys.surpriseCalls] ?: defaults.surpriseCalls,
            nextCallMillis = p[Keys.nextCall] ?: defaults.nextCallMillis,
            lastOpenedMillis = p[Keys.lastOpened] ?: 0L,
            lastReminderFiredMillis = p[Keys.lastFired] ?: 0L,
            reminderGrammar = p[Keys.reminderGrammar] ?: defaults.reminderGrammar,
            reminderReview = p[Keys.reminderReview] ?: defaults.reminderReview,
            reminderNextLesson = p[Keys.reminderNextLesson] ?: defaults.reminderNextLesson,
            textSize = p[Keys.textSize]?.let { name -> TextSize.entries.firstOrNull { it.name == name } } ?: defaults.textSize,
            userName = p[Keys.userName] ?: "",
            ownGoal = p[Keys.ownGoal] ?: "",
            onboarded = p[Keys.onboarded] ?: false,
            examDateEpochDay = p[Keys.examDate] ?: 0L,
            whatsNewSeen = p[Keys.whatsNewSeen] ?: 0,
            recapSeenWeek = p[Keys.recapSeenWeek] ?: 0L,
            coreWordsPerDay = p[Keys.coreWordsPerDay] ?: defaults.coreWordsPerDay,
            whisperEnabled = p[Keys.whisperEnabled] ?: defaults.whisperEnabled,
            whisperModel = p[Keys.whisperModel] ?: defaults.whisperModel,
        )
    }.distinctUntilChanged()

    val reminderState: Flow<ReminderState> = store.data.map { p ->
        ReminderState(
            sequence = p[Keys.reminderSequence] ?: 0L,
            tipHistory = decodeHistory(p[Keys.tipHistory]),
            openedUnitIds = p[Keys.openedUnits] ?: emptySet(),
        )
    }.distinctUntilChanged()

    /** Words opened in the dictionary, most recent first. */
    val recentLookups: Flow<List<String>> = store.data.map { RecentLookups.decode(it[Keys.recentLookups]) }.distinctUntilChanged()

    suspend fun addRecentLookup(lemma: String) = edit { p ->
        p[Keys.recentLookups] = RecentLookups.encode(RecentLookups.add(RecentLookups.decode(p[Keys.recentLookups]), lemma))
    }

    suspend fun clearRecentLookups() = edit { it.remove(Keys.recentLookups) }

    suspend fun current(): Settings = settings.first()
    suspend fun currentReminderState(): ReminderState = reminderState.first()

    suspend fun setSpeechRate(value: Float) = edit { it[Keys.speechRate] = value }
    suspend fun setAutoPlay(value: Boolean) = edit { it[Keys.autoPlay] = value }
    suspend fun setSpeechPractice(value: Boolean) = edit { it[Keys.speechPractice] = value }
    suspend fun setWhisperEnabled(value: Boolean) = edit { it[Keys.whisperEnabled] = value }
    suspend fun setWhisperModel(id: String) = edit { it[Keys.whisperModel] = id }

    /** Speaking steps are typed until [untilMillis]; 0 turns the microphone back on. */
    suspend fun setQuietSpeechUntil(untilMillis: Long) = edit { it[Keys.quietSpeechUntil] = untilMillis }

    /** The day (epoch day) the daily mix was last finished; 0 = never. */
    val lastMixDay: Flow<Long> = store.data.map { it[Keys.lastMixDay] ?: 0L }.distinctUntilChanged()

    suspend fun markWhatsNewSeen(id: Int) = edit { it[Keys.whatsNewSeen] = id }

    suspend fun markRecapSeen(weekStart: Long) = edit { it[Keys.recapSeenWeek] = weekStart }

    suspend fun markMixDone(epochDay: Long) = edit { it[Keys.lastMixDay] = epochDay }

    /** The day (epoch day) the daily speaking round was last finished; 0 = never. */
    val lastSpeakDay: Flow<Long> = store.data.map { it[Keys.lastSpeakDay] ?: 0L }.distinctUntilChanged()

    suspend fun markSpeakDone(epochDay: Long) = edit { it[Keys.lastSpeakDay] = epochDay }

    /** The day (epoch day) a guided session was last finished; 0 = never. */
    /** The last day "Le parole di oggi" was done. */
    val eveningWordsDay: Flow<Long> = store.data.map { it[Keys.eveningWordsDay] ?: 0L }.distinctUntilChanged()
    suspend fun setEveningWordsDay(epochDay: Long) = edit { it[Keys.eveningWordsDay] = epochDay }

    val lastSessionDay: Flow<Long> = store.data.map { it[Keys.lastSessionDay] ?: 0L }.distinctUntilChanged()

    /** The day (epoch day) the monthly look back was last put off; 0 = never. */
    val monthlyPutOffDay: Flow<Long> = store.data.map { it[Keys.monthlyPutOffDay] ?: 0L }.distinctUntilChanged()

    /** What the next session holds, as Oggi last showed it, for the widget; null before the first plan. */
    suspend fun planHint(): PlanHint? = PlanHint.decode(store.data.first()[Keys.planHint])

    suspend fun setPlanHint(hint: PlanHint) = edit { it[Keys.planHint] = hint.encode() }

    suspend fun putOffMonthly(epochDay: Long) = edit { it[Keys.monthlyPutOffDay] = epochDay }

    /** How many guided sessions have been finished; what alternates between sessions goes by this. */
    val sessionCount: Flow<Int> = store.data.map { it[Keys.sessionCount] ?: 0 }.distinctUntilChanged()

    /** The day counts as done; [nextRound] false keeps the plan where it was, for a session stopped before its first step was over. */
    suspend fun markSessionDone(epochDay: Long, nextRound: Boolean = true) = edit {
        it[Keys.lastSessionDay] = epochDay
        if (nextRound) it[Keys.sessionCount] = (it[Keys.sessionCount] ?: 0) + 1
    }

    /** The length the learner chose last for the day's session. */
    val sessionLength: Flow<SessionLength> = store.data.map { SessionLength.of(it[Keys.sessionLength]) }.distinctUntilChanged()

    suspend fun setSessionLength(value: SessionLength) = edit { it[Keys.sessionLength] = value.name }

    /** Whether the reminder offered after the first session has been answered. */
    val reminderAsked: Flow<Boolean> = store.data.map { it[Keys.reminderAsked] ?: false }.distinctUntilChanged()

    suspend fun markReminderAsked() = edit { it[Keys.reminderAsked] = true }

    /** Whether the learner has been asked what the Italian is for. */
    val ownGoalAsked: Flow<Boolean> = store.data.map { it[Keys.ownGoalAsked] ?: false }.distinctUntilChanged()

    /** Keeps the goal, blank for none, and does not ask again. */
    suspend fun setOwnGoal(value: String) = edit {
        it[Keys.ownGoal] = OwnGoal.clean(value)
        it[Keys.ownGoalAsked] = true
    }

    /** Whether the first voice recording has been offered at the end of a session. */
    val voiceOffered: Flow<Boolean> = store.data.map { it[Keys.voiceOffered] ?: false }.distinctUntilChanged()

    suspend fun markVoiceOffered() = edit { it[Keys.voiceOffered] = true }

    /** The learner's classified mistakes, oldest first (see [ErrorLog]). */
    val errorLog: Flow<List<ErrorEntry>> = store.data.map { ErrorLog.parse(it[Keys.errorLog].orEmpty()) }.distinctUntilChanged()

    suspend fun logError(entry: ErrorEntry) = edit {
        it[Keys.errorLog] = ErrorLog.serialize(ErrorLog.append(ErrorLog.parse(it[Keys.errorLog].orEmpty()), entry))
    }

    suspend fun dropLastError() = edit {
        it[Keys.errorLog] = ErrorLog.serialize(ErrorLog.parse(it[Keys.errorLog].orEmpty()).dropLast(1))
    }
    /** Words heard on Radio, for "Quanto italiano". */
    val radioWords: Flow<HeardWords> = store.data.map { HeardWords.decode(it[Keys.radioWords].orEmpty()) }.distinctUntilChanged()

    suspend fun addRadioWords(words: Int, today: Long) = edit {
        it[Keys.radioWords] = HeardWords.decode(it[Keys.radioWords].orEmpty()).plus(words, today).encode()
    }

    /** The words of the last walks and their day, so the next walk brings others ([WalkRound.choose]). */
    suspend fun walked(): Map<String, Long> = WalkRound.decodeWalked(store.data.first()[Keys.walked].orEmpty())

    suspend fun markWalked(cardId: String, today: Long) = edit {
        it[Keys.walked] = WalkRound.encodeWalked(WalkRound.decodeWalked(it[Keys.walked].orEmpty()) + (cardId to today), today)
    }

    /** Orecchio: right answers and trials per sound contrast, and seconds trained in all. */
    val soundScores: Flow<Map<String, SoundScore>> =
        store.data.map { SoundDrill.parseScores(it[Keys.soundScores].orEmpty()) }.distinctUntilChanged()
    val soundSeconds: Flow<Long> = store.data.map { it[Keys.soundSeconds] ?: 0L }.distinctUntilChanged()

    suspend fun recordSound(contrastId: String, right: Boolean) = edit {
        val old = SoundDrill.parseScores(it[Keys.soundScores].orEmpty())
        it[Keys.soundScores] = SoundDrill.serializeScores(SoundDrill.record(old, contrastId, right))
    }

    suspend fun addSoundSeconds(seconds: Long) = edit { it[Keys.soundSeconds] = (it[Keys.soundSeconds] ?: 0L) + seconds }

    /** Words read in texts the learner brought along, for "Quanto italiano". */
    val outsideWords: Flow<HeardWords> = store.data.map { HeardWords.decode(it[Keys.outsideWords].orEmpty()) }.distinctUntilChanged()

    suspend fun addOutsideWords(words: Int, today: Long) = edit {
        it[Keys.outsideWords] = HeardWords.decode(it[Keys.outsideWords].orEmpty()).plus(words, today).encode()
    }

    /** Parole piccole: how quick the sentences are by now. */
    val smallLadder: Flow<LiveLadder> = store.data.map { LiveLadder.decode(it[Keys.smallLadder].orEmpty()) }.distinctUntilChanged()

    suspend fun setSmallLadder(ladder: LiveLadder) = edit { it[Keys.smallLadder] = ladder.encode() }

    /** Every Prova d'orecchio so far, oldest first. */
    val earTests: Flow<List<EarResult>> = store.data.map { EarTest.decode(it[Keys.earTests]) }.distinctUntilChanged()

    suspend fun addEarTest(result: EarResult) = edit { it[Keys.earTests] = EarTest.encode(EarTest.decode(it[Keys.earTests]) + result) }

    /** Italiano vero: what the learner listened to and watched outside the app. */
    val realLog: Flow<RealLog> = store.data.map { RealLog.decode(it[Keys.realLog].orEmpty()) }.distinctUntilChanged()

    /** Something opened and not told about yet. */
    val realOpen: Flow<RealOpen?> = store.data.map { RealOpen.decode(it[Keys.realOpen].orEmpty()) }.distinctUntilChanged()

    suspend fun setRealOpen(open: RealOpen?) = edit { if (open == null) it.remove(Keys.realOpen) else it[Keys.realOpen] = open.encode() }

    /** Counts [session] and closes what was open, unless it was heard here in the app. */
    suspend fun addReal(session: RealSession, closes: Boolean = true) = edit {
        it[Keys.realLog] = RealLog.decode(it[Keys.realLog].orEmpty()).plus(session).encode()
        if (closes) it.remove(Keys.realOpen)
    }

    /** Dal vivo: how fast and how noisy it is for this learner by now. */
    val liveLadder: Flow<LiveLadder> = store.data.map { LiveLadder.decode(it[Keys.liveLadder].orEmpty()) }.distinctUntilChanged()

    suspend fun setLiveLadder(ladder: LiveLadder) = edit { it[Keys.liveLadder] = ladder.encode() }

    suspend fun setCoreWordsPerDay(value: Int) { edit { it[Keys.coreWordsPerDay] = value.coerceIn(0, CoreDeck.MAX_PER_DAY) } }

    /** Where the core deck stands: the frequency rank to continue after, and the day it last added words. */
    suspend fun coreDeckState(): Pair<Int, Long> {
        val p = store.data.first()
        val start = CoreDeck.startRank(StartLevel.of(p[Keys.startLevel]))
        return maxOf(p[Keys.coreNextRank] ?: 0, start) to (p[Keys.coreLastDay] ?: 0L)
    }

    suspend fun saveCoreDeckState(nextRank: Int, day: Long) {
        edit {
            it[Keys.coreNextRank] = nextRank
            it[Keys.coreLastDay] = day
        }
    }

    /** Sets the exam day (an epoch day); 0 clears it. */
    suspend fun setExamDate(epochDay: Long) {
        edit { prefs ->
            if (epochDay > 0) {
                prefs[Keys.examDate] = epochDay
            } else {
                prefs.remove(Keys.examDate)
            }
        }
    }

    suspend fun setVoiceName(value: String) = edit { it[Keys.voiceName] = value }

    suspend fun setVoiceStyle(value: String) = edit { it[Keys.voiceStyle] = value }
    suspend fun setListenFirst(value: Boolean) = edit { it[Keys.listenFirst] = value }
    suspend fun setHandsFree(value: Boolean) = edit { it[Keys.handsFree] = value }
    suspend fun setDailyNewCards(value: Int) = edit { it[Keys.dailyNewCards] = value }

    suspend fun setAdaptPace(on: Boolean) = edit { it[Keys.adaptPace] = on }
    suspend fun setDesiredRetention(percent: Int) = edit { it[Keys.desiredRetention] = percent.coerceIn(80, 95) }
    suspend fun setStartLevel(value: StartLevel) = edit { it[Keys.startLevel] = value.id }
    suspend fun setUnlockAll(value: Boolean) = edit { it[Keys.unlockAll] = value }
    suspend fun setUiStyle(value: UiStyle) = edit { it[Keys.uiStyle] = value.name }
    suspend fun setThemeMode(value: ThemeMode) = edit { it[Keys.theme] = value.name }
    suspend fun setRemindersPaused(value: Boolean) = edit { it[Keys.remindersPaused] = value }
    suspend fun setQuietAfterPractice(value: Boolean) = edit { it[Keys.quietAfterPractice] = value }
    suspend fun setSurpriseCalls(value: Boolean) = edit { it[Keys.surpriseCalls] = value }
    suspend fun setNextCall(millis: Long) = edit { it[Keys.nextCall] = millis }
    suspend fun markOpened(nowMillis: Long) = edit { it[Keys.lastOpened] = nowMillis }
    suspend fun markReminderFired(nowMillis: Long) = edit { it[Keys.lastFired] = nowMillis }
    suspend fun setReminderGrammar(value: Boolean) = edit { it[Keys.reminderGrammar] = value }
    suspend fun setReminderReview(value: Boolean) = edit { it[Keys.reminderReview] = value }
    suspend fun setReminderNextLesson(value: Boolean) = edit { it[Keys.reminderNextLesson] = value }
    suspend fun setTextSize(value: TextSize) = edit { it[Keys.textSize] = value.name }

    /** Saves the learner's name (trimmed, at most 30 characters) and ends the first-run prompt. */
    suspend fun setUserName(value: String) = edit {
        it[Keys.userName] = LearnerName.clean(value)
        it[Keys.onboarded] = true
    }

    /** Ends the first-run welcome with everything chosen in it; a blank [name] leaves the name unset. */
    suspend fun finishWelcome(name: String, startLevel: StartLevel, voiceStyle: String) = edit {
        LearnerName.clean(name).takeIf { n -> n.isNotEmpty() }?.let { n -> it[Keys.userName] = n }
        it[Keys.startLevel] = startLevel.id
        it[Keys.voiceStyle] = voiceStyle
        it[Keys.onboarded] = true
        // Nothing is new to someone who has just arrived.
        it[Keys.whatsNewSeen] = WhatsNew.notes.maxOf { note -> note.id }
    }

    /** Ends the first-run welcome without choices (a backup was restored instead). */
    suspend fun skipWelcome() = edit { it[Keys.onboarded] = true }

    /** Records a posted reminder: advances the rotation and, for a grammar tip, its history. */
    suspend fun recordReminder(nowMillis: Long, tipId: String?) = edit { p ->
        p[Keys.lastFired] = nowMillis
        p[Keys.reminderSequence] = (p[Keys.reminderSequence] ?: 0L) + 1
        if (tipId != null) p[Keys.tipHistory] = encodeHistory(TipSelector.recordShown(decodeHistory(p[Keys.tipHistory]), tipId))
    }

    /** A tip seen in the app counts as shown, so a reminder does not repeat it straight away. */
    suspend fun markTipShown(tipId: String) = edit { p ->
        p[Keys.tipHistory] = encodeHistory(TipSelector.recordShown(decodeHistory(p[Keys.tipHistory]), tipId))
    }

    suspend fun markUnitOpened(unitId: String) = edit { p ->
        val current = p[Keys.openedUnits] ?: emptySet()
        if (unitId !in current) p[Keys.openedUnits] = current + unitId
    }

    /**
     * Changes the settings. On a full phone the change is lost rather than the app: none of these is worth a crash
     * in the middle of a lesson. False when it was lost.
     */
    private suspend fun edit(change: (MutablePreferences) -> Unit): Boolean =
        try {
            store.edit { change(it) }
            true
        } catch (e: IOException) {
            // Nothing was changed; the next one may fit.
            false
        }

    private companion object {
        /** Tied to this phone or this moment, so neither saved in a backup nor taken from one. */
        val PHONE_ONLY = setOf(
            "last_opened_millis", "last_reminder_fired_millis", "quiet_speech_until", "lesson_checkpoint",
            "voice_name", "whisper_enabled", "whisper_model", "voice_offered", "plan_hint",
        )

        fun decodeHistory(raw: String?): List<String> =
            raw?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()

        fun encodeHistory(ids: List<String>): String = ids.joinToString("\n")
    }
}
