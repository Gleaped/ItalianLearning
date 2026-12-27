package com.gleaped.italianlearning

import com.gleaped.italianlearning.ui.settings.restartApp
import com.gleaped.italianlearning.data.progress.MockRepository
import com.gleaped.italianlearning.data.backup.BackupRepository
import android.app.Application
import android.content.Context
import com.gleaped.italianlearning.data.LearningRepository
import com.gleaped.italianlearning.data.content.ContentRepository
import com.gleaped.italianlearning.data.core.CoreDeckService
import com.gleaped.italianlearning.data.db.AppDatabase
import com.gleaped.italianlearning.data.dictionary.DictionaryRepository
import com.gleaped.italianlearning.data.reference.ReferenceRepository
import com.gleaped.italianlearning.data.settings.SettingsRepository
import com.gleaped.italianlearning.reminders.Notifications
import com.gleaped.italianlearning.reminders.ReminderContentBuilder
import com.gleaped.italianlearning.reminders.ReminderScheduler
import com.gleaped.italianlearning.reminders.Shortcuts
import com.gleaped.italianlearning.data.flags.FlagRepository
import com.gleaped.italianlearning.data.exam.PaperRepository
import com.gleaped.italianlearning.data.oral.OralRepository
import com.gleaped.italianlearning.data.oral.OralPaperRepository
import com.gleaped.italianlearning.data.conversation.ConversationRepository
import com.gleaped.italianlearning.data.writing.WritingRepository
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.domain.practice.MixCandidate
import com.gleaped.italianlearning.domain.practice.SpeakingQuestions
import com.gleaped.italianlearning.speech.TtsManager
import com.gleaped.italianlearning.speech.VoicePack
import com.gleaped.italianlearning.speech.ParakeetEngine
import com.gleaped.italianlearning.speech.WhisperEngine
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Hand-wired dependencies; the app is small enough not to need a DI framework. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** True once the app has shown a page: until then the start picture stays (see [MainActivity]). */
    @Volatile var firstScreenReady = false

    /** Starts the app afresh in a moment, so that every store reads its file again. */
    suspend fun restartSoon() {
        delay(1_500)
        restartApp(appContext)
    }

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val content: ContentRepository by lazy { ContentRepository(appContext, settings) }
    val reference: ReferenceRepository by lazy { ReferenceRepository(appContext) }
    val dictionary: DictionaryRepository by lazy { DictionaryRepository(appContext) }
    val libraryRanks: com.gleaped.italianlearning.data.dictionary.LibraryRanks by lazy {
        com.gleaped.italianlearning.data.dictionary.LibraryRanks(
            appScope, content, dictionary,
            kept = java.io.File(appContext.noBackupFilesDir, "library-ranks.txt"),
            stamp = dictionary::apkStamp,
        )
    }
    /** The error notebook: every typed mistake with its reason. */
    val mistakes: com.gleaped.italianlearning.data.practice.MistakeRepository by lazy {
        com.gleaped.italianlearning.data.practice.MistakeRepository.get(appContext)
    }
    /** "Pronto?": who may ring, and who rings next. */
    val phoneCalls: com.gleaped.italianlearning.data.practice.PhoneCalls by lazy {
        com.gleaped.italianlearning.data.practice.PhoneCalls(appContext) {
            val s = settings.current()
            val loaded = content.load()
            com.gleaped.italianlearning.domain.progress.CourseProgress(
                loaded.course, loaded.units, learning.completedLessonIds.first(), s.unlockAllUnits, s.startLevel,
            ).learnerLevel()
        }
    }
    /** Answers of finished conversations that come back in "Parla". */
    val talkLog: com.gleaped.italianlearning.data.practice.TalkLogRepository by lazy {
        com.gleaped.italianlearning.data.practice.TalkLogRepository(appContext)
    }
    val sayAgain: com.gleaped.italianlearning.data.practice.SayAgainRepository by lazy {
        com.gleaped.italianlearning.data.practice.SayAgainRepository(appContext)
    }
    /** The questions of "Parla" beside those of the lessons, open to this learner now. */
    suspend fun speakingQuestions(units: Collection<CourseUnit>, completedLessonIds: Set<String>): List<MixCandidate> = withContext(Dispatchers.IO) {
        val text = runCatching { appContext.assets.open("practice/questions.txt").bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrDefault("")
        SpeakingQuestions.open(SpeakingQuestions.parse(text), units, completedLessonIds, settings.current().startLevel)
    }
    val learning: LearningRepository by lazy { LearningRepository(database) }
    val reminderScheduler: ReminderScheduler by lazy {
        ReminderScheduler(appContext, database.reminderDao(), settings)
    }
    val reminderContent: ReminderContentBuilder by lazy { ReminderContentBuilder(content, learning, settings, conversations) }
    val voicePack: VoicePack by lazy { VoicePack(appContext) }
    val whisper: WhisperEngine by lazy { WhisperEngine(appContext) }
    val parakeet: ParakeetEngine by lazy { ParakeetEngine(appContext) }
    /** The optional language model that talks in "Quattro chiacchiere". */
    val partner: com.gleaped.italianlearning.speech.PartnerEngine by lazy { com.gleaped.italianlearning.speech.PartnerEngine(appContext) }
    /** Writes down a recorded answer, when an on-device recogniser is installed. */
    val transcriber: com.gleaped.italianlearning.speech.RecordingTranscriber by lazy {
        com.gleaped.italianlearning.speech.RecordingTranscriber(whisper, parakeet, dictionary)
    }
    val tts: TtsManager by lazy { TtsManager(appContext, voicePack) }
    val writing: WritingRepository by lazy { WritingRepository(appContext) }
    val coreDeck: CoreDeckService by lazy { CoreDeckService(settings, content, dictionary, learning) }
    val flags: FlagRepository by lazy { FlagRepository(appContext) }
    val oral: OralRepository by lazy { OralRepository(appContext) }
    val mocks: MockRepository by lazy { MockRepository.get(appContext) }
    val oralPapers: OralPaperRepository by lazy { OralPaperRepository(appContext) }
    val conversations: ConversationRepository by lazy { ConversationRepository(appContext) }
    val phrases: com.gleaped.italianlearning.data.phrases.PhraseRepository by lazy {
        com.gleaped.italianlearning.data.phrases.PhraseRepository(appContext)
    }
    /** How well the learner remembers, card by card; it sets the pace of the reviews. */
    val memory: com.gleaped.italianlearning.data.practice.MemoryRepository by lazy {
        com.gleaped.italianlearning.data.practice.MemoryRepository(appContext)
    }
    /** The words that come out in the learner's own speech and writing. */
    val words: com.gleaped.italianlearning.data.words.WordUseRepository by lazy {
        com.gleaped.italianlearning.data.words.WordUseRepository(appContext, dictionary, writing, learning)
    }
    /** The moments of "La tua vita in italiano" and the ones that have happened. */
    val life: com.gleaped.italianlearning.data.life.LifeRepository by lazy { com.gleaped.italianlearning.data.life.LifeRepository(appContext) }
    /** The learner's own stories. */
    val stories: com.gleaped.italianlearning.data.life.StoryRepository by lazy { com.gleaped.italianlearning.data.life.StoryRepository(appContext) }
    /** A text file among the assets. Reads from disk: not on the main thread. */
    fun asset(path: String): String = appContext.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

    /** The stories with choices. */
    val bivi: com.gleaped.italianlearning.data.life.BivioRepository by lazy { com.gleaped.italianlearning.data.life.BivioRepository(appContext) }
    /** Who writes to the learner, and the answers. */
    val posta: com.gleaped.italianlearning.data.life.PostaRepository by lazy { com.gleaped.italianlearning.data.life.PostaRepository(appContext) }
    /** What the learner could not say, and the sentences to find it in. */
    val gaps: com.gleaped.italianlearning.data.life.GapRepository by lazy { com.gleaped.italianlearning.data.life.GapRepository(appContext) }
    val papers: PaperRepository by lazy { PaperRepository(appContext) }
    val backup: BackupRepository by lazy { BackupRepository(database, writing, settings, appContext.filesDir, com.gleaped.italianlearning.data.writing.Drafts(appContext)) }
    val snapshots: com.gleaped.italianlearning.data.backup.SnapshotStore by lazy {
        com.gleaped.italianlearning.data.backup.SnapshotStore(appContext.filesDir, backup)
    }

    init {
        // The review scheduler reads the learner's target recall chance from here.
        appScope.launch {
            settings.settings.collect {
                com.gleaped.italianlearning.domain.srs.Fsrs.desiredRetention = it.desiredRetentionPercent / 100.0
                memory.follow(it.adaptPace)
            }
        }
    }
}

class ItalianoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        Shortcuts.publish(this)
        GuidedSessionHolder.attach(this)
    }
}
