package com.gleaped.italianlearning.screens

import com.gleaped.italianlearning.ui.lesson.TakeStrips
import com.gleaped.italianlearning.domain.speech.TakeLook
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.ViewModelStore
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.gleaped.italianlearning.ItalianoApp
import com.gleaped.italianlearning.MainActivity
import com.gleaped.italianlearning.data.db.LessonProgressEntity
import com.gleaped.italianlearning.data.db.SrsCardEntity
import com.gleaped.italianlearning.domain.srs.Rating
import com.gleaped.italianlearning.domain.srs.SrsState
import com.gleaped.italianlearning.data.db.ActivityDayEntity
import com.gleaped.italianlearning.data.settings.ThemeMode
import com.gleaped.italianlearning.domain.practice.SessionStep
import com.gleaped.italianlearning.domain.practice.StepKind
import com.gleaped.italianlearning.domain.progress.LessonCheckpoint
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.home.HomeScreen
import com.gleaped.italianlearning.ui.lesson.LessonScreen
import com.gleaped.italianlearning.ui.life.LifeLetterScreen
import com.gleaped.italianlearning.ui.life.LifeMomentScreen
import com.gleaped.italianlearning.ui.life.LifeScreen
import com.gleaped.italianlearning.ui.life.ADueScreen
import com.gleaped.italianlearning.ui.life.BivioScreen
import com.gleaped.italianlearning.ui.life.FornelliScreen
import com.gleaped.italianlearning.ui.life.PensieriScreen
import com.gleaped.italianlearning.ui.life.PostaScreen
import com.gleaped.italianlearning.ui.life.SayScreen
import com.gleaped.italianlearning.ui.life.StoriesScreen
import com.gleaped.italianlearning.domain.life.Gap
import com.gleaped.italianlearning.domain.life.MyStory
import com.gleaped.italianlearning.ui.progress.ProgressScreen
import com.gleaped.italianlearning.ui.progress.VoiceScreen
import com.gleaped.italianlearning.ui.review.ReviewScreen
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import com.gleaped.italianlearning.ui.settings.SettingsScreen
import com.gleaped.italianlearning.ui.conversation.ConversationScreen
import com.gleaped.italianlearning.ui.oral.OralExamScreen
import com.gleaped.italianlearning.ui.theme.ItalianoTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Not a test of behaviour: a tour of the app's main screens that saves a PNG of each, so the UI
 * can be looked at without a phone. Runs only with `./gradlew testDebugUnitTest -Pscreenshots=<dir>`
 * (see app/build.gradle.kts); the Screenshots workflow does that and publishes the images.
 *
 * Each stop is best effort: a screen that can't be reached is skipped, so one renamed label
 * never hides the rest of the tour.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenTourTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val outDir = File(System.getProperty("screenshots.dir") ?: "build/screenshots").apply { mkdirs() }
    private var count = 0

    @Test
    fun tour() {
        val app = ApplicationProvider.getApplicationContext<ItalianoApp>()
        runBlocking {
            // -PscreenshotsTheme=dark runs the same tour in the dark theme.
            if (System.getProperty("screenshots.theme") == "dark") app.container.settings.setThemeMode(ThemeMode.DARK)
        }
        settle()
        // The first run: name, level, voices.
        shot("welcome-name")
        open("Skip")
        open("Me la cavo")
        shot("welcome-level")
        open("Not sure?")
        shot("welcome-check")
        open("I'll choose myself")
        open("Avanti")
        shot("welcome-voices")
        open("Later")
        runBlocking { app.container.settings.skipWelcome() }
        settle()
        shot("today")
        scrollShot("today-lower")

        tab("Corso", "Course")?.let { shot("course") }
        tab("Pratica", "Today")?.let {
            if (it == "Today") open("Palestra")
            shot("practice")
            scrollShot("practice-lower")
        }
        tab("Ripasso", "Review")?.let { shot("review") }
        tab("Progressi")?.let {
            shot("progress")
            scrollShot("progress-lower")
        }
        // Settings: a tab on older builds, the gear in the top bar now.
        if (tab("Settings") == null) clickDescription("Settings")
        shot("settings")
        // Settings is a menu of pages now; show two of them.
        for ((page, name) in listOf("Voci e audio" to "settings-audio", "Promemoria" to "settings-reminders")) {
            if (runCatching { open(page, scroll = false) }.isSuccess) {
                shot(name)
                back()
            }
        }
        back()
        if (tab("Grammar") == null) {
            tab("Corso")
            open("Grammatica")
        }
        shot("grammar")
        back()
        tab("Oggi", "Today")
        clickDescription("Look up a word")
        shot("lookup")
        type("house")
        Thread.sleep(1500)
        shot("lookup-english")
        // Found by one of its forms, the entry opens at that form.
        type("andò")
        Thread.sleep(1500)
        open("andare")
        shot("lookup-form")
        // A first card for the deck, so the day's session begins with a review.
        open("Add to my review deck", scroll = false)
        open("Allena questo verbo", scroll = false)
        shot("drill-one-verb")
        back()
        back()
        back()
        tab("Pratica")?.let {
            open("Allenamento")
            shot("practice-door")
            // The verb drill is the round the door starts with.
            open("Inizia")
            shot("drill-verbs")
            open("Inizia")
            shot("drill-verbs-question")
            type("parlerebbe")
            open("Check")
            shot("drill-verbs-wrong")
            back()
            toTopLevel()
        }
        // Practice screens from the learning-science work: fluency, dictogloss and a rule check.
        tab("Pratica")?.let {
            // Near the top of Pratica (the tab keeps its scroll); performScrollTo can loop forever here.
            repeat(2) { runCatching { rule.onRoot().performTouchInput { swipeDown(startY = bottom * 0.2f, endY = bottom * 0.85f, durationMillis = 400) }; settle() } }
            open("Leggere e ascoltare", scroll = false)
            open("Ricostruisci", scroll = false)
            shot("drill-dictogloss")
            open("Listen")
            open("Listen again")
            shot("drill-dictogloss-write")
            back()
            toTopLevel()
        }
        tab("Corso", "Course")
        open("Grammatica")
        open("Pronuncia", scroll = false)
        scrollShot("grammar-topic-end")
        repeat(3) { runCatching { rule.onRoot().performTouchInputSwipeUp(); settle() } }
        open("Mettiti alla prova", scroll = false)
        shot("rule-check")
        back()
        toTopLevel()
        tab("Pratica")?.let {
            open("Parlare", scroll = false)
            shot("practice-speaking")
            open("Scioltezza", scroll = false)
            shot("drill-fluency")
            back()
            open("Reagisci al volo", scroll = false)
            shot("drill-reactions")
            open("Inizia", scroll = false)
            shot("drill-reactions-asking")
            open("Choose from three", scroll = false)
            shot("drill-reactions-choices")
            back()
            open("Fai tu le domande", scroll = false)
            shot("asking")
            open("Inizia", scroll = false)
            shot("asking-talk")
            says("Che lavoro fai?")
            shot("asking-answered")
            back()
            back()
            open("A raffica", scroll = false)
            shot("rapid")
            open("Inizia", scroll = false)
            shot("rapid-running")
            back()
            open("Non sono d'accordo", scroll = false)
            shot("argue")
            open("Inizia", scroll = false)
            shot("argue-talk")
            says("Non sono d'accordo, perché secondo me non è sempre così")
            says("Per esempio mia sorella fa il contrario ed è contenta")
            shot("argue-under-way")
            says("È vero, ma si potrebbe provare")
            shot("argue-end")
            back()
            open("Fai da interprete", scroll = false)
            shot("interpret")
            open("Inizia", scroll = false)
            shot("interpret-talk")
            back()
            open("In compagnia", scroll = false)
            shot("company")
            open("Inizia", scroll = false)
            shot("company-talk")
            says("Sì, va bene")
            shot("company-break-in")
            open("Show me how", scroll = false)
            says("Sì, va bene")
            says("No, non lo so")
            shot("company-end")
            back()
            open("Passaparola", scroll = false)
            shot("retell")
            open("Inizia", scroll = false)
            open("Ascolta", scroll = false)
            shot("retell-message")
            open("Racconta a", scroll = false)
            says("Allora, ha detto che arriva tardi")
            open("Help me", scroll = false)
            shot("retell-talk")
            repeat(12) { open("Help me", scroll = false) }
            shot("retell-end")
            back()
            open("Pronto?", scroll = false)
            shot("call")
            open("Fai squillare", scroll = false)
            shot("call-ringing")
            open("Rispondi", scroll = false)
            shot("call-talk")
            repeat(4) { says("Sì, va bene, grazie") }
            shot("call-end")
            back()
            open("La tua mossa", scroll = false)
            shot("moves")
            open("Inizia", scroll = false)
            shot("moves-talk")
            back()
            open("Dillo con altre parole", scroll = false)
            shot("describe")
            open("Inizia", scroll = false)
            shot("describe-talk")
            back()
            open("Quattro chiacchiere", scroll = false)
            shot("free-talk")
            back()
            toTopLevel()
        }
        tab("Pratica")?.let {
            open("Leggere e ascoltare", scroll = false)
            open("Dal vivo", scroll = false)
            shot("drill-live")
            open("Inizia", scroll = false)
            shot("drill-live-asking")
            back()
            open("A tavola", scroll = false)
            shot("table")
            open("Siediti", scroll = false)
            shot("table-listening")
            // The first one leads from the meal to the list of meals.
            back()
            back()
            open("Radiodramma", scroll = false)
            shot("drama")
            open("Comincia", scroll = false)
            shot("drama-episode")
            back()
            back()
            open("Vocali", scroll = false)
            shot("voice-notes")
            open("Ascolta il vocale", scroll = false)
            shot("voice-notes-listening")
            back()
            open("Parole piccole", scroll = false)
            shot("drill-small")
            open("Inizia", scroll = false)
            shot("drill-small-asking")
            back()
            open("Come dicono davvero", scroll = false)
            shot("drill-spoken")
            open("Inizia", scroll = false)
            shot("drill-spoken-asking")
            back()
            open("Cartelli e bollette", scroll = false)
            open("Inizia", scroll = false)
            shot("drill-signs")
            back()
            open("Notizie", scroll = false)
            shot("news")
            back()
            open("Prova d'orecchio", scroll = false)
            shot("ear-test")
            open("Inizia", scroll = false)
            shot("ear-test-asking")
            back()
            open("Dal mondo", scroll = false)
            shot("outside")
            back()
            open("Che hanno detto?", scroll = false)
            shot("overheard")
            back()
            open("Che c'è scritto?", scroll = false)
            shot("written")
            back()
            open("Italiano vero", scroll = false)
            shot("real")
            back()
            toTopLevel()
        }
        tab("Corso", "Course")
        open("A1 –")
        shot("level")
        back()

        // The day's session: its first step with the session strip, then a card turned over.
        tab("Oggi", "Today")
        open("Inizia")
        shot("session-step")
        open("Show answer")
        shot("review-answer")
        back()

        // Moving on from the review opens the lesson step, straight at its first exercise; one step done, the session can close.
        tab("Oggi", "Today")
        open("Continua")
        open("Skip")
        shot("lesson-step1")
        scrollShot("lesson-step1-lower")

        // The closing screen, after a session with one step done.
        runCatching {
            GuidedSessionHolder.start(listOf(SessionStep(StepKind.REVIEW, "Ripasso", 2), SessionStep(StepKind.LESSON, "Com'era? L'imperfetto", 8)))
            GuidedSessionHolder.note { it.withSaid("Vorrei un tavolo per due, per favore").withLearned("lo scontrino: receipt").withLine("Quanto costa questo maglione?") }
            GuidedSessionHolder.advance()
            leaveLesson()
            tab("Oggi", "Today")
            shot("today-under-way")
            open("Stop for today")
            shot("session-end")
            open("A domani")
            shot("today-done")
        }

        // A lesson from the course: the first unit of A1, its first lesson.
        toTopLevel()
        tab("Corso", "Course")
        open("A1 –")
        open(" lessons")
        shot("unit")
        show(app) { LessonScreen(unitId = "a1-01", lessonId = "a1-01-l1", onClose = {}, onOpenLesson = { _, _ -> }, onReview = {}) }
        open("Inizia", scroll = false)
        shot("grammar-lesson-step1")

        mistakes(app)
        cardFaces(app)
        pictureTask(app)
        largeText(app)
        exercises(app)
        // Last, because a scene listens and speaks: if it ever stalls, the rest of the tour is safe.
        conversation(app)
    }

    /** One typed mistake, from the hint to the notebook: the lesson opens right at the exercise. */
    private fun mistakes(app: ItalianoApp) {
        runBlocking {
            app.container.settings.saveLessonCheckpoint(LessonCheckpoint(MISTAKE_UNIT, MISTAKE_LESSON, MISTAKE_INDEX, emptyMap()))
        }
        show(app) { LessonScreen(unitId = MISTAKE_UNIT, lessonId = MISTAKE_LESSON, onClose = {}, onOpenLesson = { _, _ -> }, onReview = {}) }
        open("Continua dal passo")
        shot("mistake-exercise")
        type(MISTAKE)
        open("Check")
        settle()
        shot("mistake-second-try")
        open("Show the answer")
        settle()
        shot("mistake-explained")
        open("More", scroll = false)
        shot("mistake-explained-more")
        show(app) { ProgressScreen(onBack = {}, onOpenUnit = {}, onOpenWriting = {}) }
        open("Errori", scroll = false)
        shot("mistake-notebook")
        scrollShot("mistake-notebook-lower")
    }

    /** A common word asked by ear, then in a sentence, then met again in a lesson done before. */
    private fun cardFaces(app: ItalianoApp) {
        val today = LocalDate.now().toEpochDay()
        val word = runBlocking { app.container.dictionary.entryFor("disegnare") } ?: return
        fun card(id: String, front: String, back: String, example: String, times: Int) = SrsCardEntity(
            id, front, back, example, if (id.startsWith("c:")) "~core" else "a2-01", -5.0, times, 5, today, 0, today - 20, today - 5,
        )
        runBlocking {
            app.container.database.progressDao().insertLessons(
                app.container.content.load().units.values.filter { it.id in setOf("a1-05", "a1-06", "a1-07") }.flatMap { u -> u.lessons.map { LessonProgressEntity(it.id, u.id, 1L, 5, 0, 0, 1) } },
            )
        }
        for ((name, times) in listOf("listen" to 2, "gap" to 3)) {
            runBlocking {
                app.container.database.srsDao().clear()
                app.container.database.srsDao().insertAll(listOf(card("c:${word.id}", "disegnare", "to draw", "Mia figlia disegna benissimo.", times)))
            }
            show(app) { ReviewScreen(onDone = {}) }
            waitFor("Show answer")
            shot("card-$name")
            if (name == "gap") type("disegnare")
            open(if (name == "gap") "Check" else "Show answer")
            shot("card-$name-answer")
        }
        runBlocking {
            app.container.database.srsDao().clear()
            app.container.database.srsDao().insertAll(listOf(card("v:a1-05:finire", "finire", "to finish", "Finisco alle sei.", 1)))
        }
        show(app) { ReviewScreen(onDone = {}) }
        waitFor("Show answer")
        Thread.sleep(1500)
        open("Show answer")
        shot("card-met-again")
        val known = listOf("ricordare" to "to remember", "scegliere" to "to choose", "spiegare" to "to explain", "la notizia" to "news")
        watched("the memory section") { memory(app) }
        watched("the words of the evening") { evening(app) }
        ownSentence(app, known.mapIndexed { i, (it, en) -> card("c:${900_000 + i}", it, en, "", 4).copy(example = null, intervalDays = 20) })
    }

    /** The day's new words, once more in the evening. */
    private fun evening(app: ItalianoApp) {
        val today = LocalDate.now().toEpochDay()
        val words = listOf(Triple("scegliere", "to choose", "Non so quale scegliere."), Triple("la notizia", "news", "Ho una bella notizia."), Triple("spiegare", "to explain", "Me lo spieghi?"))
        runBlocking {
            app.container.database.srsDao().clear()
            app.container.database.srsDao().insertAll(words.mapIndexed { i, (it, en, example) -> SrsCardEntity("v:a1-05:e$i", it, en, example, "a1-05", -5.0, 1, 4, today + 4, 0, today, today) })
        }
        show(app) { com.gleaped.italianlearning.ui.practice.EveningWordsScreen(onBack = {}) }
        waitFor("Show answer")
        shot("evening-words")
        open("Show answer", scroll = false)
        shot("evening-words-answer")
        repeat(3) {
            open("La sapevo", scroll = false)
            open("Show answer", scroll = false)
        }
        shot("evening-words-end")
    }

    /** What the learner remembers now and would without practice, in Progressi. */
    private fun memory(app: ItalianoApp) {
        val today = LocalDate.now().toEpochDay()
        runBlocking {
            app.container.database.srsDao().insertAll(
                (1..120).map { SrsCardEntity("v:a1-05:w$it", "parola$it", "word $it", null, "a1-05", -5.0, 4, 5 + it % 40, today + it % 5, 0, today - 60, today - it % 40) },
            )
            println("Screen tour: cards are in")
            repeat(90) { app.container.memory.record(SrsState(-5.0, 3, 10 + it % 30, today, 0), if (it % 9 == 0) Rating.AGAIN else Rating.GOOD, today) }
        }
        println("Screen tour: answers are in")
        show(app) { ProgressScreen(onBack = {}, onOpenUnit = {}, onOpenWriting = {}) }
        println("Screen tour: progress is shown")
        waitFor("La tua memoria")
        // Swiped, not scrolled to: with the clock held still, scrolling to a node far down never comes to an end.
        scrollShot("progress-memory")
        scrollShot("progress-memory-lower")
    }

    /** Words known but never used, each in a sentence of one's own. */
    private fun ownSentence(app: ItalianoApp, cards: List<SrsCardEntity>) {
        runBlocking {
            app.container.database.srsDao().clear()
            app.container.database.srsDao().insertAll(cards)
        }
        show(app) { com.gleaped.italianlearning.ui.practice.OwnSentenceScreen(onBack = {}) }
        waitFor("Inizia")
        Thread.sleep(1000)
        shot("own-sentence")
        open("Inizia", scroll = false)
        shot("own-sentence-word")
        open("Type instead")
        type("Ieri sera volevo spiegare e ricordare e scegliere una notizia")
        open("Check", scroll = false)
        Thread.sleep(1000)
        settle()
        shot("own-sentence-answer")
    }

    /** The photo task of the oral, with its picture. */
    private fun pictureTask(app: ItalianoApp) {
        runBlocking { app.container.settings.saveLessonCheckpoint(LessonCheckpoint("celi-05", "celi-05-l1", 8, emptyMap())) }
        show(app) { LessonScreen(unitId = "celi-05", lessonId = "celi-05-l1", onClose = {}, onOpenLesson = { _, _ -> }, onReview = {}) }
        open("Continua dal passo")
        Thread.sleep(500)
        settle()
        shot("picture-task")
    }

    /** A week of practice on Today, then the same and three busy screens with the phone's text at its largest usual size. */
    private fun largeText(app: ItalianoApp) {
        runBlocking {
            val today = LocalDate.now().toEpochDay()
            app.container.database.progressDao().insertActivity(listOf(6L, 5L, 3L, 1L).map { ActivityDayEntity(today - it, 1, 5) })
            // An update with many changes: the notice on Today offers the whole list, though never on the first day.
            app.container.database.progressDao().insertLessons(listOf(LessonProgressEntity("b1-01-l1", "b1-01", System.currentTimeMillis(), 8, 1, 1, 1)))
            app.container.settings.markWhatsNewSeen(30)
        }
        show(app) { HomeScreen(onCourse = {}) }
        shot("today-week")
        // The monthly recording as a step of the plan, a month after the first.
        java.io.File(app.filesDir, "voice").apply { mkdirs() }.resolve("take-${LocalDate.now().toEpochDay() - 30}.m4a").writeBytes(ByteArray(8))
        show(app) { VoiceScreen(onBack = {}, onFinished = {}, finishLabel = "Finish") }
        shot("voice-step")
        // The list only: a scene itself never comes to rest, because it listens.
        show(app) { ConversationScreen(onBack = {}) }
        shot("conversations")
        show(app, fontScale = LARGE) { HomeScreen(onCourse = {}) }
        shot("large-today")
        show(app) { LifeScreen(onBack = {}, onOpen = {}) }
        shot("life")
        scrollShot("life-lower")
        show(app) { LifeMomentScreen(id = "casa", onBack = {}, onOpenNeed = {}, onRehearse = {}) }
        shot("life-moment")
        scrollShot("life-moment-lower")
        show(app) { LifeLetterScreen(onBack = {}, onOpen = {}) }
        shot("life-letter")
        show(app) { StoriesScreen(onBack = {}) }
        shot("stories")
        runBlocking { app.container.stories.put(MyStory("il-viaggio", "Il viaggio che racconto sempre", STORY, stage = 1)) }
        show(app) { StoriesScreen(onBack = {}, startStory = "il-viaggio") }
        shot("story-telling")
        show(app) { StoriesScreen(onBack = {}, startStory = "che-figura") }
        shot("story-writing")
        show(app) { ADueScreen(onBack = {}) }
        shot("a-due")
        show(app) { ADueScreen(onBack = {}, startGame = "dilemmi") }
        shot("a-due-game")
        show(app) { PensieriScreen(onBack = {}) }
        shot("pensieri")
        show(app) { PensieriScreen(onBack = {}, startPlace = "fila") }
        shot("pensieri-question")
        show(app) { FornelliScreen(onBack = {}) }
        shot("fornelli")
        show(app) { FornelliScreen(onBack = {}, startRecipe = "carbonara") }
        shot("fornelli-shopping")
        show(app) { FornelliScreen(onBack = {}, startRecipe = "carbonara", startStep = 1) }
        shot("fornelli-step")
        show(app) { BivioScreen(onBack = {}) }
        shot("bivio")
        show(app) { BivioScreen(onBack = {}, startStory = "treno") }
        shot("bivio-page")
        runBlocking { app.container.bivi.put(com.gleaped.italianlearning.domain.life.BivioReading("treno", listOf("inizio", "sala", "camminata", "sveglia"), listOf("sveglia"))) }
        show(app) { BivioScreen(onBack = {}, startStory = "treno") }
        shot("bivio-ending")
        show(app) { PostaScreen(onBack = {}) }
        shot("posta")
        runBlocking {
            val day = java.time.LocalDate.now().toEpochDay()
            app.container.posta.collect("A2", day - 2)
            app.container.posta.received.value.orEmpty().filter { it.open }.forEach {
                app.container.posta.answer(it.id, app.container.posta.book().letter(it.id)!!.model, day)
            }
        }
        show(app) { PostaScreen(onBack = {}, startPerson = "giulia") }
        shot("posta-giulia")
        show(app) { SayScreen(onBack = {}, startQuery = "I'm running late") }
        Thread.sleep(6000)
        shot("say")
        runBlocking {
            app.container.gaps.put(Gap(1, "It's not my fault", "Non è colpa mia.", 0))
            app.container.gaps.put(Gap(2, "I was about to call you", "", 0))
        }
        show(app) { SayScreen(onBack = {}) }
        shot("say-list")
        show(app, fontScale = LARGE) { ProgressScreen(onBack = {}, onOpenUnit = {}, onOpenWriting = {}) }
        shot("large-progress")
        show(app, fontScale = LARGE) { SettingsScreen(section = "audio") }
        shot("large-settings")
        show(app, fontScale = LARGE) { ReviewScreen(onDone = {}) }
        open("Show answer")
        shot("large-review")
    }

    /** The exercises with the most on them, each as it is and with large text: long course texts crowd these first. */
    private fun exercises(app: ItalianoApp) {
        for ((name, at) in BUSY) {
            val unit = at.first.substringBeforeLast("-l")
            for (large in listOf(false, true)) {
                runBlocking { app.container.settings.saveLessonCheckpoint(LessonCheckpoint(unit, at.first, at.second, emptyMap())) }
                show(app, fontScale = if (large) LARGE else 1f) { LessonScreen(unitId = unit, lessonId = at.first, onClose = {}, onOpenLesson = { _, _ -> }, onReview = {}) }
                open("Continua dal passo")
                shot((if (large) "large-" else "exercise-") + name)
            }
        }
    }

    /** A scene as it is played, from the first line to its closing card, and the oral exam's front page. */
    private fun conversation(app: ItalianoApp) {
        show(app) { OralExamScreen(onBack = {}) }
        shot("oral-exam")
        show(app) { ConversationScreen(onBack = {}, startScene = "a1-bar") }
        shot("scene")
        open("Type instead", scroll = false)
        type("Vorrei un cappuccino, per favore")
        shot("scene-typing")
        open("Send", scroll = false)
        open("Help me say it", scroll = false)
        shot("scene-answered")
        repeat(12) {
            if (rule.onAllNodes(hasText("Skip") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) open("Skip", scroll = false)
        }
        shot("scene-end")
        // What "Registra e confronta" draws; the tour has no microphone, so the two takes are made up.
        val model = List(34) { i -> if (i in 13..15) 0.05f else 0.35f + 0.6f * kotlin.math.abs(kotlin.math.sin(i * 0.75)).toFloat() }
        val mine = List(41) { i -> if (i == 17) 0.05f else 0.25f + 0.6f * kotlin.math.abs(kotlin.math.sin(i * 0.6)).toFloat() }
        show(app) { Column(Modifier.padding(20.dp)) { TakeStrips(TakeLook(model, mine, "Your voice goes down at the end, so this sounds like a statement. In the model it goes up.")) } }
        shot("take-strips")
    }

    private fun show(app: ItalianoApp, fontScale: Float = 1f, content: @Composable () -> Unit) {
        val dark = System.getProperty("screenshots.theme") == "dark"
        // Each screen gets its own store, as in the app: with a shared one a second lesson would show the first.
        val owner = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(
                    LocalViewModelStoreOwner provides owner,
                    LocalAppContainer provides app.container,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    ItalianoTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                        Surface(color = MaterialTheme.colorScheme.background) { content() }
                    }
                }
            }
        }
        settle()
    }

    /** Types into the first text field on screen. */
    private fun type(text: String) {
        runCatching {
            rule.onAllNodes(hasSetTextAction())[0].performTextReplacement(text)
            settle()
        }.onFailure { println("Screen tour: could not type (${it.message})") }
    }

    /** Back in a lesson asks first. */
    private fun leaveLesson() {
        back()
        open("Leave", scroll = false)
    }

    private companion object {
        const val LARGE = 1.6f

        /** Name, lesson and place in it of the exercises in [exercises]. */
        val BUSY = listOf(
            "pairs" to ("c1-14-l4" to 3), "buckets" to ("c1-13-l2" to 4), "cloze" to ("celi-09-l2" to 3),
            "conjugation" to ("b1-07-l4" to 4), "build" to ("c1-07-l5" to 7), "order" to ("sp-b2-l6" to 2),
            "roleplay" to ("sp-b1-l6" to 9), "write" to ("celi-15-l1" to 7), "mood" to ("cg-07-l2" to 4),
            "minimal-pair" to ("c1-15-l1" to 5), "trigger" to ("cg-08-l2" to 3), "gap-listen" to ("foto-b1-l1" to 3),
            "speak" to ("foto-b2-l2" to 9), "reading" to ("celi-09-l1" to 4), "transform" to ("cg-05-l3" to 7),
        )
        const val STORY = "Tre anni fa siamo partiti per la Sardegna con una tenda. Il secondo giorno pioveva così forte che la strada era diventata un fiume. Una signora ci ha fatto entrare in casa senza chiederci niente."
        const val MISTAKE_UNIT = "b1-01"
        const val MISTAKE_LESSON = "b1-01-l3"
        const val MISTAKE_INDEX = 7
        const val MISTAKE = "Quando ho arrivato in ufficio, la porta era chiuso"
    }

    /**
     * Lets the screen load: data comes from Room and DataStore on real background threads, so this
     * waits in real time too. The clock is driven by hand so spinners and other endless animations
     * never keep the test from going idle.
     */
    private fun settle() {
        rule.mainClock.autoAdvance = false
        repeat(6) {
            Thread.sleep(150)
            rule.mainClock.advanceTimeBy(300)
            rule.waitForIdle()
        }
    }

    /** Gives a screen that loads in many small steps the time to show [text]. */
    private fun waitFor(text: String) {
        repeat(25) { if (rule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isEmpty()) settle() }
    }

    private fun shot(name: String) {
        settle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val file = File(outDir, "%02d-%s.png".format(++count, name))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("Screen tour: saved ${file.absolutePath}")
    }

    /** Scrolls the first scrollable list or column down a screenful and shoots again. */
    private fun scrollShot(name: String) {
        runCatching {
            rule.onRoot().performTouchInputSwipeUp()
            shot(name)
        }.onFailure { println("Screen tour: no scroll for $name (${it.message})") }
    }

    private fun SemanticsNodeInteraction.performTouchInputSwipeUp() {
        performTouchInput { swipeUp(startY = bottom * 0.85f, endY = bottom * 0.15f, durationMillis = 400) }
    }

    /** Clicks the first bottom-bar item whose label is one of [labels]; returns the label used. */
    private fun tab(vararg labels: String): String? {
        for (label in labels) {
            val nodes = rule.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes()
            if (nodes.isNotEmpty()) {
                rule.onAllNodes(hasText(label) and hasClickAction())[nodes.size - 1].performClick()
                settle()
                return label
            }
        }
        println("Screen tour: no tab ${labels.joinToString("/")}")
        return null
    }

    /** Clicks the first clickable node that contains [text], scrolling it into view if needed. */
    private fun open(text: String, scroll: Boolean = true) {
        println("Screen tour: opening $text")
        val watchdog = stuckReport(text)
        try {
            openNow(text, scroll)
        } finally {
            watchdog.cancel()
        }
    }

    /** A stop that reads and writes the app's stores itself: says where it is, and where it is stuck. */
    private fun watched(step: String, stop: () -> Unit) {
        println("Screen tour: $step")
        val watchdog = stuckReport(step)
        try {
            stop()
        } finally {
            watchdog.cancel()
        }
    }

    /** If a step takes over a minute, prints where the test thread is stuck, once. */
    private fun stuckReport(step: String): java.util.Timer {
        val testThread = Thread.currentThread()
        return java.util.Timer(true).apply {
            schedule(
                object : java.util.TimerTask() {
                    override fun run() {
                        println("Screen tour: STUCK at $step")
                        Thread.getAllStackTraces().filterKeys { it == testThread || it.name.contains("main", ignoreCase = true) || it.name.contains("Dispatcher") || it.name.contains("room", ignoreCase = true) }.forEach { (t, frames) ->
                            println("Screen tour: thread ${t.name}")
                            frames.take(40).forEach { println("Screen tour:   at $it") }
                        }
                    }
                },
                60_000,
            )
        }
    }

    private fun openNow(text: String, scroll: Boolean) {
        runCatching {
            val matcher = hasText(text, substring = true) and hasClickAction()
            // A screen that is still reading its data gets a moment to show the button.
            repeat(3) { if (rule.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) settle() }
            val node = rule.onAllNodes(matcher)[0]
            if (scroll) {
                runCatching { node.performScrollTo() }
                node.performClick()
            } else {
                // Without scrolling the button may be below the edge, where no finger reaches it.
                node.performSemanticsAction(SemanticsActions.OnClick)
            }
            settle()
        }.onFailure { println("Screen tour: could not open $text (${it.message})") }
        println("Screen tour: opened $text")
    }

    /** Types [text] into a talk and sends it. */
    private fun says(text: String) {
        runCatching {
            if (rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty()) open("Type instead", scroll = false)
            type(text)
            open("Send", scroll = false)
        }.onFailure { println("Screen tour: could not say $text (${it.message})") }
    }

    private fun clickDescription(description: String) {
        runCatching {
            rule.onAllNodes(hasContentDescription(description) and hasClickAction())[0].performClick()
            settle()
        }.onFailure { println("Screen tour: no button $description") }
    }

    /**
     * Presses Back until a bottom-bar tab is showing, at most three times. Never presses it on a
     * top-level screen, where Back would close the app and stall the tour.
     */
    private fun toTopLevel() {
        repeat(3) {
            if (rule.onAllNodes(hasText("Pratica") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) return
            back()
        }
    }

    private fun back() {
        println("Screen tour: back")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        // A talk under way asks first.
        val leave = rule.onAllNodes(hasText("Leave") and hasClickAction())
        if (leave.fetchSemanticsNodes().isNotEmpty()) {
            leave[0].performSemanticsAction(SemanticsActions.OnClick)
            settle()
        }
    }
}
