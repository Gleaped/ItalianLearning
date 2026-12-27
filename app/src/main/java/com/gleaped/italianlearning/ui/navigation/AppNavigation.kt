package com.gleaped.italianlearning.ui.navigation

import com.gleaped.italianlearning.domain.practice.DayPlan
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation.navArgument
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import com.gleaped.italianlearning.ui.practice.PracticeDoor
import com.gleaped.italianlearning.ui.session.SessionEndScreen
import com.gleaped.italianlearning.domain.practice.ActiveSession
import androidx.compose.ui.text.style.TextOverflow
import java.time.LocalTime
import androidx.compose.material3.Badge
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.CompositionLocalProvider
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalOnSessionStep
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import com.gleaped.italianlearning.data.settings.UiStyle
import com.gleaped.italianlearning.ui.theme.LocalUiStyle
import com.gleaped.italianlearning.ui.theme.Majorca
import androidx.compose.material3.BadgedBox
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.ui.components.LeaveGuards
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.gleaped.italianlearning.ui.progress.ProgressScreen
import com.gleaped.italianlearning.ui.exam.PapersScreen
import com.gleaped.italianlearning.ui.oral.OralScreen
import com.gleaped.italianlearning.ui.conversation.ConversationScreen
import com.gleaped.italianlearning.ui.oral.OralExamScreen
import com.gleaped.italianlearning.ui.practice.VerbDrillScreen
import com.gleaped.italianlearning.ui.practice.SoundDrillScreen
import com.gleaped.italianlearning.ui.progress.WritingScreen
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gleaped.italianlearning.domain.practice.LevelCheck
import com.gleaped.italianlearning.domain.practice.Practice
import com.gleaped.italianlearning.R
import com.gleaped.italianlearning.domain.reminders.ReminderTarget
import com.gleaped.italianlearning.ui.challenge.ChallengeScreen
import com.gleaped.italianlearning.ui.course.CourseMapScreen
import com.gleaped.italianlearning.ui.course.LevelScreen
import com.gleaped.italianlearning.ui.course.UnitScreen
import com.gleaped.italianlearning.ui.grammar.GrammarScreen
import com.gleaped.italianlearning.ui.grammar.GrammarTopicScreen
import com.gleaped.italianlearning.ui.home.HomeScreen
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
import com.gleaped.italianlearning.ui.lookup.LookupScreen
import com.gleaped.italianlearning.ui.lookup.WordEntryScreen
import com.gleaped.italianlearning.ui.lookup.WordLookupHost
import com.gleaped.italianlearning.ui.reading.SharedIn
import com.gleaped.italianlearning.ui.reading.SharedWordLookup
import com.gleaped.italianlearning.ui.lesson.LessonScreen
import com.gleaped.italianlearning.ui.review.ReviewScreen
import com.gleaped.italianlearning.ui.settings.SettingsScreen
import com.gleaped.italianlearning.ui.settings.SettingsSection
import com.gleaped.italianlearning.domain.practice.SessionStep
import com.gleaped.italianlearning.domain.practice.StepKind
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import com.gleaped.italianlearning.ui.session.SessionStrip
import com.gleaped.italianlearning.ui.progress.VoiceScreen
import kotlinx.coroutines.launch
import java.time.LocalDate

object Routes {
    const val TODAY = "today"
    const val COURSE = "course"
    const val REVIEW = "review"
    const val SETTINGS = "settings"
    const val SETTINGS_SECTION = "settings/{section}"
    const val UNIT = "unit/{unitId}"
    const val LEVEL = "level/{levelId}"
    const val LESSON = "lesson/{unitId}/{lessonId}"
    const val CHALLENGE = "challenge/{unitId}/{tipId}"
    const val GRAMMAR = "grammar"
    const val GRAMMAR_TOPIC = "grammar/topic/{topicId}"
    const val LOOKUP = "lookup"
    const val ORAL = DayPlan.ORAL_ROUND_ROUTE
    const val VOICE = DayPlan.VOICE_ROUTE
    const val CONVERSATION = "conversation"
    const val ORAL_EXAM = DayPlan.ORAL_EXAM_ROUTE
    const val ORAL_PART = DayPlan.ORAL_PART_ROUTE
    const val PAPERS = "papers"
    const val VERBS = "verbs"
    const val VERB = "verb/{lemmaId}"
    const val GYM = "gym"
    const val GYM_DOOR = "gym/{door}"
    const val FORMAL = "formal"
    const val FLUENCY = "fluency"
    const val REACTIONS = "reactions"
    const val ASKING = "asking"
    const val DESCRIBE = "describe"
    const val MOVES = "moves"
    const val ARGUE = "argue"
    const val INTERPRET = "interpret"
    const val COMPANY = "company"
    const val RETELL = "retell"
    const val CALL = "call"
    const val CALL_FROM = "call/{callId}"
    const val RAPID = "rapid"
    const val FREE_TALK = "free-talk"
    const val OWN_SENTENCE = "own-sentence"
    const val EVENING = "evening-words"
    const val DICTOGLOSS = "dictogloss"
    const val LIVE = "live"
    const val REAL = "real"
    const val OVERHEARD = "overheard"
    const val WRITTEN = "written"
    const val SMALL = "small"
    const val TABLE = "table"
    const val DRAMA = DayPlan.DRAMA_ROUTE
    const val VOICE_NOTES = DayPlan.VOICE_NOTES_ROUTE
    const val SPOKEN = "spoken"
    const val SIGNS = "signs"
    const val EAR_TEST = DayPlan.EAR_TEST_ROUTE
    const val NEWS = DayPlan.NEWS_ROUTE
    const val OUTSIDE = "outside"
    const val EARS = "ears"
    const val WALK = "walk"
    const val RADIO = "radio"
    const val TRAPS = "traps"
    const val NUMBERS = "numbers"
    const val PRONOUNS = "pronouns"
    const val PREPOSITIONS = "prepositions"
    const val CONNECTORS = "connectors"
    const val COLLOCATIONS = "collocations"
    const val FAMILIES = "families"
    const val WORD = "word/{lemmaId}?form={form}"
    const val PROGRESS = "progress"
    const val WRITING = "writing"
    const val DIARY = "diary"
    const val GROWTH = "growth"
    const val SESSION_END = "session-end"
    const val LIFE = "life"
    const val LIFE_LETTER = "life-letter"
    const val LIFE_MOMENT = "life/{momentId}"
    /** One conversation, opened from outside its list. */
    const val SCENE = "scene/{sceneId}"
    const val STORIES = "stories"
    const val POSTA = "posta?p={p}"
    const val A_DUE = "a-due"

    /** La posta and Le tue storie as steps of the day. */
    const val LETTER_STEP = "letter"
    const val STORY_STEP = "own-story"
    const val PENSIERI = "pensieri"
    const val FORNELLI = "fornelli"
    const val BIVIO = "bivio"
    const val SAY = "say?q={q}"

    fun unit(id: String) = "unit/${Uri.encode(id)}"
    fun level(id: String) = "level/${Uri.encode(id)}"
    fun lesson(unitId: String, lessonId: String) = "lesson/${Uri.encode(unitId)}/${Uri.encode(lessonId)}"
    fun challenge(unitId: String, tipId: String) = "challenge/${Uri.encode(unitId)}/${Uri.encode(tipId)}"
    fun grammarTopic(id: String) = "grammar/topic/${Uri.encode(id)}"
    fun practiceDoor(id: String) = "gym/${Uri.encode(id)}"
    fun word(lemmaId: Long) = "word/$lemmaId"
    /** The entry with its forms first, the tables that hold [form] open. */
    fun wordForms(lemmaId: Long, form: String) = "word/$lemmaId?form=${Uri.encode(form)}"
    fun lifeMoment(id: String) = "life/${Uri.encode(id)}"
    fun posta(person: String = "") = "posta?p=$person"
    fun say(query: String = "") = "say?q=${Uri.encode(query)}"
    fun scene(id: String) = "scene/${Uri.encode(id)}"
    fun verbs(lemmaId: Long) = "verb/$lemmaId"
    fun settingsSection(id: String) = "settings/${Uri.encode(id)}"
}

/** A notification target waiting to be opened; [id] makes repeated taps distinct. */
data class PendingDeepLink(val target: ReminderTarget, val id: Long)

/** [label] is the bottom-bar label, [title] the top app bar title. */
private data class TopLevel(val route: String, val label: String, val title: String, @param:DrawableRes val icon: Int)

// Five destinations, one per kind of thing to do: today's session, the course, extra practice,
// review cards and progress. Grammar lives in the course; Settings is the gear in the top bar.
private val topLevel = listOf(
    TopLevel(Routes.TODAY, "Oggi", "Oggi", R.drawable.ic_today),
    TopLevel(Routes.COURSE, "Corso", "Il corso", R.drawable.ic_map),
    TopLevel(Routes.GYM, "Pratica", "Pratica", R.drawable.ic_practice),
    TopLevel(Routes.REVIEW, "Ripasso", "Ripasso", R.drawable.ic_cards),
    TopLevel(Routes.PROGRESS, "Progressi", "I tuoi progressi", R.drawable.ic_progress),
)

/** Screens without their own top bar that are not tabs: the shared top bar gives them a title and Back. */
private val plainScreens = mapOf(
    Routes.SETTINGS to "Impostazioni",
    Routes.GRAMMAR to "Grammatica",
)

/** Screens without the blue header: a lesson has its progress bar there, the others start with their text. */
private val ownHeader = setOf(Routes.LESSON, Routes.SESSION_END, null)

private fun greeting(name: String): String {
    val hello = when (LocalTime.now().hour) {
        in 5..11 -> "Buongiorno"
        in 12..17 -> "Buon pomeriggio"
        else -> "Buonasera"
    }
    return if (name.isEmpty()) hello else "$hello, $name"
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * @param deepLink set when a reminder notification is tapped (cold start or while running);
 * the app opens its target and then calls [onDeepLinkHandled].
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(deepLink: PendingDeepLink?, onDeepLinkHandled: (PendingDeepLink) -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val currentTopLevel = topLevel.firstOrNull { it.route == currentRoute }
    val plainTitle = plainScreens[currentRoute]
        ?: if (currentRoute == Routes.SETTINGS_SECTION) SettingsSection.of(backStack?.arguments?.getString("section"))?.title else null
    val container = LocalAppContainer.current
    // Cards a review session would offer now, shown as a badge on the Review tab.
    val reviewReady by remember(container) {
        container.learning
            .reviewCounts(container.settings.settings.map { it.dailyNewCards }.distinctUntilChanged())
            .map { it.first + it.second }
    }.collectAsStateWithLifecycle(0)
    val session by GuidedSessionHolder.state.collectAsStateWithLifecycle()
    val userName by remember(container) { container.settings.settings.map { it.userName.trim() }.distinctUntilChanged() }
        .collectAsStateWithLifecycle("")

    // On a step of the day's session (the review, a lesson or a drill) the session strip shows.
    val onStep = session?.let { active ->
        when (currentRoute) {
            Routes.REVIEW -> active.onReview
            Routes.LESSON -> backStack?.arguments?.let {
                active.isCurrentLesson(it.getString("unitId").orEmpty(), it.getString("lessonId").orEmpty())
            } == true
            else -> active.isCurrentDrill(currentRoute)
        }
    } == true
    // The tabs hide during a session step, so the step and its strip are all there is to look at.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (!onStep) GuidedSessionHolder.dropYesterday()
    }
    val showBottomBar = currentTopLevel != null && !onStep

    /** Opens [step], replacing a lesson that is showing so Back returns to Today. */
    fun openStep(step: SessionStep) {
        val onLesson = nav.currentBackStackEntry?.destination?.route == Routes.LESSON
        if (step.kind == StepKind.REVIEW) {
            if (onLesson) nav.popBackStack()
            nav.navigateTopLevel(Routes.REVIEW)
        } else if (step.route.isNotEmpty()) {
            // A drill or a conversation: each has a screen of its own.
            if (onLesson) nav.popBackStack()
            nav.navigate(step.route) { launchSingleTop = true }
        } else {
            nav.navigate(Routes.lesson(step.unitId, step.lessonId)) {
                if (onLesson) popUpTo(Routes.LESSON) { inclusive = true }
            }
        }
    }

    /** The day's session is over: say so on its closing screen, unless nothing was done. */
    fun closeSession(ended: ActiveSession?) {
        if (nav.currentBackStackEntry?.destination?.route == Routes.LESSON) nav.popBackStack()
        if (ended == null || !ended.daily) return
        nav.navigateTopLevel(Routes.TODAY)
        val stepDone = ended.completed.isNotEmpty()
        if (!stepDone && !ended.touched) return
        container.appScope.launch { container.settings.markSessionDone(LocalDate.now().toEpochDay(), nextRound = stepDone && !ended.outAndAbout) }
        nav.navigate(Routes.SESSION_END) { launchSingleTop = true }
    }

    /** The current step is done or [skipped]: open the next one, or close the session. */
    fun advanceSession(skipped: Boolean = false) {
        // A finished drill leaves the back stack, so Back from the next step returns to Today.
        if (session?.isCurrentDrill(nav.currentBackStackEntry?.destination?.route) == true) nav.popBackStack()
        // A recording passed over is not asked for again the day after next.
        if (skipped && session?.isCurrentDrill(Routes.VOICE) == true) {
            container.appScope.launch { container.settings.putOffMonthly(LocalDate.now().toEpochDay()) }
        }
        val next = GuidedSessionHolder.advance(skipped)
        if (next != null) openStep(next) else closeSession(GuidedSessionHolder.ended)
    }

    /** "Stop for today": the steps done so far count, and the rest is let go. */
    fun endSession() {
        if (session?.isCurrentDrill(nav.currentBackStackEntry?.destination?.route) == true) nav.popBackStack()
        closeSession(GuidedSessionHolder.stop())
    }

    /** Label of the button that moves on from the current step. */
    fun nextLabel(): String {
        val s = session ?: return ""
        val next = s.steps.getOrNull(s.index + 1)
        return if (next == null) "Finish" else "Avanti: ${next.title}"
    }

    Scaffold(
        topBar = {
            // Today greets the learner where other screens show their name.
            val title = if (currentRoute == Routes.TODAY) greeting(userName) else currentTopLevel?.title ?: plainTitle
            // A step of the day has the session strip for a header.
            if (title != null && !onStep) {
                ItalianoTopBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        if (currentTopLevel == null) {
                            IconButton(onClick = { nav.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { nav.navigate(Routes.LOOKUP) { launchSingleTop = true } }) {
                            Icon(Icons.Filled.Search, contentDescription = "Look up a word")
                        }
                        if (currentTopLevel != null) {
                            IconButton(onClick = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } }) {
                                Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
                            }
                        }
                    },
                )
            } else if (LocalUiStyle.current == UiStyle.MAJORCA && !onStep && currentRoute !in ownHeader) {
                // The screen draws the header itself, below the status bar: carry the blue up behind the clock.
                Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Majorca.Blue))
            }
        },
        bottomBar = {
            if (showBottomBar) {
                val majorca = LocalUiStyle.current == UiStyle.MAJORCA
                NavigationBar(
                    containerColor = if (majorca) Majorca.Blue else NavigationBarDefaults.containerColor,
                    contentColor = if (majorca) Majorca.Cream else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    topLevel.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { nav.navigateTopLevel(item.route) },
                            icon = {
                                // A quiet dot, not a count: a big number reads as a pile to get through.
                                if (item.route == Routes.REVIEW && reviewReady > 0) {
                                    BadgedBox(
                                        badge = {
                                            val named = Modifier.semantics { contentDescription = "Cards ready" }
                                            if (majorca) Badge(named, containerColor = Majorca.Lemon) else Badge(named)
                                        },
                                    ) {
                                        Icon(painterResource(item.icon), contentDescription = null)
                                    }
                                } else {
                                    Icon(painterResource(item.icon), contentDescription = null)
                                }
                            },
                            // One line whatever the text size: the icon and the title bar carry the rest.
                            label = {
                                Text(
                                    item.label,
                                    fontSize = with(LocalDensity.current) { 12.sp * (1.15f / fontScale).coerceAtMost(1f) },
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            colors = if (majorca) {
                                NavigationBarItemDefaults.colors(
                                    selectedIconColor = Majorca.Blue,
                                    selectedTextColor = Majorca.Cream,
                                    unselectedIconColor = Majorca.BlueSoft,
                                    unselectedTextColor = Majorca.BlueSoft,
                                    indicatorColor = Majorca.Terracotta,
                                )
                            } else {
                                NavigationBarItemDefaults.colors()
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                // One keyboard inset for every screen (#5): content always ends at the keyboard's top.
                .imePadding(),
        ) {
          Column(Modifier.fillMaxSize()) {
            val active = session
            if (active != null && onStep) {
                SessionStrip(active, onSkip = { advanceSession(skipped = true) }, onEnd = { endSession() }, onPause = { nav.navigateTopLevel(Routes.TODAY) })
            }
            // Long-press an Italian word on any screen to look it up.
            CompositionLocalProvider(LocalOnSessionStep provides onStep) {
            WordLookupHost {
            SharedWordLookup()
            NavHost(navController = nav, startDestination = Routes.TODAY, modifier = Modifier.weight(1f)) {
                composable(Routes.TODAY) {
                    HomeScreen(
                        onCourse = { nav.navigateTopLevel(Routes.COURSE) },
                        onProgress = { nav.navigateTopLevel(Routes.PROGRESS) },
                        onExamSettings = { nav.navigate(Routes.settingsSection(SettingsSection.PROFILE.id)) { launchSingleTop = true } },
                        onStartSession = { steps -> GuidedSessionHolder.start(steps)?.let { openStep(it) } },
                        onResumeSession = { session?.current?.let { openStep(it) } },
                        onEndSession = { endSession() },
                        onDoor = { nav.navigate(Routes.practiceDoor(it.id)) { launchSingleTop = true } },
                        onOpenUnit = { nav.navigate(Routes.unit(it)) { launchSingleTop = true } },
                        onEvening = { nav.navigate(Routes.EVENING) { launchSingleTop = true } },
                        onReview = { nav.navigateTopLevel(Routes.REVIEW) },
                        onPosta = { nav.navigate(Routes.posta(it)) { launchSingleTop = true } },
                        onLife = { id -> nav.navigate(if (id == null) Routes.LIFE else Routes.lifeMoment(id)) { launchSingleTop = true } },
                    )
                }
                composable(Routes.LIFE) {
                    LifeScreen(
                        onBack = { nav.popBackStack() },
                        onOpen = { nav.navigate(Routes.lifeMoment(it)) { launchSingleTop = true } },
                        onLetter = { nav.navigate(Routes.LIFE_LETTER) { launchSingleTop = true } },
                    )
                }
                composable(Routes.LIFE_LETTER) {
                    LifeLetterScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(Routes.lifeMoment(it)) { launchSingleTop = true } })
                }
                composable(Routes.LIFE_MOMENT) { entry ->
                    LifeMomentScreen(
                        id = entry.arguments?.getString("momentId").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onOpenNeed = { need ->
                            val lesson = need.lessonId
                            nav.navigate(if (lesson == null) Routes.unit(need.unitId) else Routes.lesson(need.unitId, lesson)) { launchSingleTop = true }
                        },
                        onSay = { nav.navigate(Routes.say()) { launchSingleTop = true } },
                        onRehearse = { nav.navigate(Routes.scene(it)) { launchSingleTop = true } },
                    )
                }
                composable(Routes.A_DUE) { ADueScreen(onBack = { nav.popBackStack() }) }
                composable(Routes.BIVIO) { BivioScreen(onBack = { nav.popBackStack() }) }
                composable(Routes.FORNELLI) { FornelliScreen(onBack = { nav.popBackStack() }) }
                composable(Routes.PENSIERI) { PensieriScreen(onBack = { nav.popBackStack() }, onSay = { nav.navigate(Routes.say()) { launchSingleTop = true } }) }
                composable(Routes.POSTA, arguments = listOf(navArgument("p") { defaultValue = "" })) { entry ->
                    PostaScreen(onBack = { nav.popBackStack() }, startPerson = entry.arguments?.getString("p")?.ifEmpty { null }, onSay = { nav.navigate(Routes.say()) { launchSingleTop = true } })
                }
                composable(Routes.SAY, arguments = listOf(navArgument("q") { defaultValue = "" })) { entry ->
                    SayScreen(onBack = { nav.popBackStack() }, startQuery = entry.arguments?.getString("q").orEmpty())
                }
                composable(Routes.LETTER_STEP) {
                    PostaScreen(
                        onBack = { nav.popBackStack() },
                        onSay = { nav.navigate(Routes.say()) { launchSingleTop = true } },
                        onFinished = if (session?.isCurrentDrill(Routes.LETTER_STEP) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.STORY_STEP) {
                    StoriesScreen(
                        onBack = { nav.popBackStack() },
                        onSay = { nav.navigate(Routes.say()) { launchSingleTop = true } },
                        onFinished = if (session?.isCurrentDrill(Routes.STORY_STEP) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.STORIES) { StoriesScreen(onBack = { nav.popBackStack() }, onSay = { nav.navigate(Routes.say()) { launchSingleTop = true } }) }
                composable(Routes.SCENE) { entry ->
                    ConversationScreen(onBack = { nav.popBackStack() }, startScene = entry.arguments?.getString("sceneId"))
                }
                composable(Routes.SESSION_END) {
                    SessionEndScreen(
                        onClose = { nav.popBackStack() },
                        onMore = { step ->
                            nav.popBackStack()
                            // Straight into the next episode or a conversation; a menu would ask for one more decision.
                            when {
                                step == null -> nav.navigateTopLevel(Routes.GYM)
                                // The diary and the like end where they end: Back is Oggi.
                                step.kind == StepKind.DRILL -> openStep(step)
                                else -> GuidedSessionHolder.start(listOf(step), daily = false)?.let { openStep(it) }
                            }
                        },
                    )
                }
                composable(Routes.PROGRESS) {
                    ProgressScreen(
                        onBack = null,
                        onExamSettings = { nav.navigate(Routes.settingsSection(SettingsSection.PROFILE.id)) { launchSingleTop = true } },
                        onOpenUnit = { nav.navigate(Routes.unit(it)) },
                        onOpenWriting = { nav.navigate(Routes.WRITING) { launchSingleTop = true } },
                        onOpenOral = { nav.navigate(Routes.ORAL) { launchSingleTop = true } },
                        onOpenPapers = { nav.navigate(Routes.PAPERS) { launchSingleTop = true } },
                        onDrillErrors = { nav.navigate(Routes.lesson(Practice.UNIT_ID, Practice.ERRORS_LESSON_ID)) },
                        onOpenRule = { nav.navigate(Routes.grammarTopic(it)) },
                        onOpenConversation = { nav.navigate(Routes.CONVERSATION) { launchSingleTop = true } },
                        onOpenDiary = { nav.navigate(Routes.DIARY) { launchSingleTop = true } },
                        onOpenGrowth = { nav.navigate(Routes.GROWTH) { launchSingleTop = true } },
                        onOpenEarTest = { nav.navigate(Routes.EAR_TEST) { launchSingleTop = true } },
                        onOpenLife = { nav.navigate(Routes.LIFE) { launchSingleTop = true } },
                    )
                }
                composable(Routes.GROWTH) {
                    com.gleaped.italianlearning.ui.progress.GrowthScreen(
                        onBack = { nav.popBackStack() },
                        onOpenDiary = { nav.navigate(Routes.DIARY) { launchSingleTop = true } },
                    )
                }
                composable(Routes.DIARY) {
                    com.gleaped.italianlearning.ui.diary.DiaryScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.DIARY) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.WRITING) {
                    WritingScreen(onBack = { nav.popBackStack() })
                }
                // Pratica, and each of its doors.
                listOf(Routes.GYM, Routes.GYM_DOOR).forEach { practiceRoute ->
                    composable(practiceRoute) { entry ->
                        fun go(route: String) = nav.navigate(route) { launchSingleTop = true }
                        fun lesson(id: String) = nav.navigate(Routes.lesson(Practice.UNIT_ID, id))
                        com.gleaped.italianlearning.ui.practice.PracticeHubScreen(
                            onBack = if (practiceRoute == Routes.GYM_DOOR) { { nav.popBackStack() } } else null,
                            door = PracticeDoor.of(entry.arguments?.getString("door")),
                            onDoor = { go(Routes.practiceDoor(it.id)) },
                            onTexts = { go(Routes.WRITING) },
                            onOpenRule = { nav.navigate(Routes.grammarTopic(it)) },
                            onConversation = { go(Routes.CONVERSATION) },
                            onOralExam = { go(Routes.ORAL_EXAM) },
                            onOral = { go(Routes.ORAL) },
                            onSpeak = { lesson(Practice.SPEAK_LESSON_ID) },
                            onWeak = { lesson(Practice.WEAK_LESSON_ID) },
                            onErrors = { lesson(Practice.ERRORS_LESSON_ID) },
                            onMix = { lesson(Practice.MIX_LESSON_ID) },
                            onProbe = { lesson(Practice.PROBE_LESSON_ID) },
                            onOpenLesson = { u, l -> nav.navigate(Routes.lesson(u, l)) },
                            onPapers = { go(Routes.PAPERS) },
                            onEars = { go(Routes.EARS) },
                            onNumbers = { go(Routes.NUMBERS) },
                            onRadio = { go(Routes.RADIO) },
                            onWalk = { go(Routes.WALK) },
                            onVerbs = { go(Routes.VERBS) },
                            onPronouns = { go(Routes.PRONOUNS) },
                            onPrepositions = { go(Routes.PREPOSITIONS) },
                            onConnectors = { go(Routes.CONNECTORS) },
                            onCollocations = { go(Routes.COLLOCATIONS) },
                            onFamilies = { go(Routes.FAMILIES) },
                            onTraps = { go(Routes.TRAPS) },
                            onDiary = { go(Routes.DIARY) },
                            onFormal = { go(Routes.FORMAL) },
                            // A revisit chain ends back here, on the Palestra.
                            onRevisitAll = { steps -> GuidedSessionHolder.start(steps, daily = false)?.let { openStep(it) } },
                            onFluency = { go(Routes.FLUENCY) },
                            onStories = { go(Routes.STORIES) },
                            onSay = { go(Routes.say()) },
                            onPosta = { go(Routes.posta()) },
                            onADue = { go(Routes.A_DUE) },
                            onPensieri = { go(Routes.PENSIERI) },
                            onFornelli = { go(Routes.FORNELLI) },
                            onBivio = { go(Routes.BIVIO) },
                            onReactions = { go(Routes.REACTIONS) },
                            onAsking = { go(Routes.ASKING) },
                            onDescribe = { go(Routes.DESCRIBE) },
                            onMoves = { go(Routes.MOVES) },
                            onArgue = { go(Routes.ARGUE) },
                            onInterpret = { go(Routes.INTERPRET) },
                            onCall = { go(Routes.CALL) },
                            onRetell = { go(Routes.RETELL) },
                            onCompany = { go(Routes.COMPANY) },
                            onRapid = { go(Routes.RAPID) },
                            onFreeTalk = { go(Routes.FREE_TALK) },
                            onOwnSentence = { go(Routes.OWN_SENTENCE) },
                            onDictogloss = { go(Routes.DICTOGLOSS) },
                            onLive = { go(Routes.LIVE) },
                            onOutside = { go(Routes.OUTSIDE) },
                            onReal = { go(Routes.REAL) },
                            onOverheard = { go(Routes.OVERHEARD) },
                            onWritten = { go(Routes.WRITTEN) },
                            onSmall = { go(Routes.SMALL) },
                            onTable = { go(Routes.TABLE) },
                            onDrama = { go(Routes.DRAMA) },
                            onVoiceNotes = { go(Routes.VOICE_NOTES) },
                            onEarTest = { go(Routes.EAR_TEST) },
                            onNews = { go(Routes.NEWS) },
                            onSpoken = { go(Routes.SPOKEN) },
                            onSigns = { go(Routes.SIGNS) },
                        )
                    }
                }
                composable(Routes.OUTSIDE) {
                    com.gleaped.italianlearning.ui.reading.OutsideScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.OVERHEARD) {
                    com.gleaped.italianlearning.ui.reading.OverheardScreen(onBack = { nav.popBackStack() }, onKept = { nav.navigate(Routes.OUTSIDE) { launchSingleTop = true } })
                }
                composable(Routes.WRITTEN) {
                    com.gleaped.italianlearning.ui.reading.WrittenScreen(onBack = { nav.popBackStack() }, onKept = { nav.navigate(Routes.OUTSIDE) { launchSingleTop = true } })
                }
                composable(Routes.REAL) {
                    com.gleaped.italianlearning.ui.practice.RealScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.VOICE_NOTES) {
                    com.gleaped.italianlearning.ui.practice.VoiceNotesScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.VOICE_NOTES) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.DRAMA) {
                    com.gleaped.italianlearning.ui.practice.DramaScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.DRAMA) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.TABLE) {
                    com.gleaped.italianlearning.ui.practice.TableScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.TABLE) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.NEWS) {
                    com.gleaped.italianlearning.ui.reading.NewsScreen(
                        onBack = { nav.popBackStack() },
                        onArticle = { headline ->
                            com.gleaped.italianlearning.ui.reading.SharedIn.offer(headline.link, headline.title)
                            nav.navigate(Routes.OUTSIDE) { launchSingleTop = true }
                        },
                        onFinished = if (session?.isCurrentDrill(Routes.NEWS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.EAR_TEST) {
                    com.gleaped.italianlearning.ui.practice.EarTestScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.EAR_TEST) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.SPOKEN) {
                    com.gleaped.italianlearning.ui.practice.SpokenScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.SPOKEN) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.SIGNS) {
                    com.gleaped.italianlearning.ui.practice.SignsScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.SIGNS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.SMALL) {
                    com.gleaped.italianlearning.ui.practice.SmallWordsScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.SMALL) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.LIVE) {
                    com.gleaped.italianlearning.ui.practice.LiveScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.LIVE) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.DICTOGLOSS) {
                    com.gleaped.italianlearning.ui.practice.DictoglossScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.DICTOGLOSS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.FLUENCY) {
                    com.gleaped.italianlearning.ui.practice.FluencyScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.FLUENCY) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.ASKING) {
                    com.gleaped.italianlearning.ui.conversation.AskingScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.ASKING) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.FREE_TALK) {
                    com.gleaped.italianlearning.ui.conversation.FreeTalkScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.DESCRIBE) {
                    com.gleaped.italianlearning.ui.conversation.DescribeScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.DESCRIBE) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.COMPANY) {
                    com.gleaped.italianlearning.ui.conversation.CompanyScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.COMPANY) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.RETELL) {
                    com.gleaped.italianlearning.ui.conversation.RetellScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.RETELL) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.CALL) {
                    com.gleaped.italianlearning.ui.conversation.CallScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.CALL) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.CALL_FROM) { entry ->
                    com.gleaped.italianlearning.ui.conversation.CallScreen(
                        onBack = { nav.popBackStack() },
                        answered = entry.arguments?.getString("callId"),
                    )
                }
                composable(Routes.INTERPRET) {
                    com.gleaped.italianlearning.ui.conversation.InterpretScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.INTERPRET) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.ARGUE) {
                    com.gleaped.italianlearning.ui.conversation.ArgueScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.ARGUE) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.MOVES) {
                    com.gleaped.italianlearning.ui.practice.MovesScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.MOVES) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.RAPID) {
                    com.gleaped.italianlearning.ui.practice.RapidScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.RAPID) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.REACTIONS) {
                    com.gleaped.italianlearning.ui.practice.ReactionsScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.REACTIONS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.EVENING) {
                    com.gleaped.italianlearning.ui.practice.EveningWordsScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.OWN_SENTENCE) {
                    com.gleaped.italianlearning.ui.practice.OwnSentenceScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.OWN_SENTENCE) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.FORMAL) {
                    com.gleaped.italianlearning.ui.practice.FormalScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.FORMAL) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.VERBS) {
                    VerbDrillScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.VERBS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.VERB) { entry ->
                    VerbDrillScreen(
                        onBack = { nav.popBackStack() },
                        lemmaId = entry.arguments?.getString("lemmaId")?.toLongOrNull(),
                    )
                }
                composable(Routes.EARS) {
                    SoundDrillScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.EARS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.WALK) {
                    com.gleaped.italianlearning.ui.practice.WalkScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.WALK) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.RADIO) {
                    com.gleaped.italianlearning.ui.practice.RadioScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.RADIO) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.TRAPS) {
                    com.gleaped.italianlearning.ui.practice.TrapsScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.TRAPS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.NUMBERS) {
                    com.gleaped.italianlearning.ui.practice.NumbersScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.NUMBERS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.PRONOUNS) {
                    com.gleaped.italianlearning.ui.practice.PronounsScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.PRONOUNS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.PREPOSITIONS) {
                    com.gleaped.italianlearning.ui.practice.PrepositionsScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.PREPOSITIONS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.CONNECTORS) {
                    com.gleaped.italianlearning.ui.practice.ConnectorsScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.CONNECTORS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.COLLOCATIONS) {
                    com.gleaped.italianlearning.ui.practice.CollocationsScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.COLLOCATIONS) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.FAMILIES) {
                    com.gleaped.italianlearning.ui.practice.FamiliesScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.FAMILIES) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.PAPERS) {
                    PapersScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.ORAL) {
                    OralScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.ORAL) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.VOICE) {
                    VoiceScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.VOICE) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.CONVERSATION) {
                    val step = session?.current?.takeIf { session?.isCurrentDrill(Routes.CONVERSATION) == true }
                    ConversationScreen(
                        onBack = { nav.popBackStack() },
                        startScene = step?.scene,
                        onFinished = if (step != null) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.ORAL_EXAM) {
                    OralExamScreen(
                        onBack = { nav.popBackStack() },
                        onFinished = if (session?.isCurrentDrill(Routes.ORAL_EXAM) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.ORAL_PART) {
                    OralExamScreen(
                        onBack = { nav.popBackStack() },
                        onePart = true,
                        onFinished = if (session?.isCurrentDrill(Routes.ORAL_PART) == true) { { advanceSession() } } else null,
                        finishLabel = nextLabel(),
                    )
                }
                composable(Routes.COURSE) {
                    CourseMapScreen(
                        onOpenGrammar = { nav.navigate(Routes.GRAMMAR) { launchSingleTop = true } },
                        onOpenLevel = { nav.navigate(Routes.level(it)) },
                        onOpenUnit = { nav.navigate(Routes.unit(it)) },
                    )
                }
                composable(Routes.LEVEL) { entry ->
                    LevelScreen(
                        levelId = entry.arguments?.getString("levelId").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onOpenUnit = { nav.navigate(Routes.unit(it)) },
                        onTestOut = { nav.navigate(Routes.lesson(Practice.UNIT_ID, LevelCheck.lessonId(it))) },
                    )
                }
                composable(Routes.GRAMMAR) {
                    GrammarScreen(
                        onOpenTopic = { nav.navigate(Routes.grammarTopic(it)) },
                        onOpenUnit = { nav.navigate(Routes.unit(it)) },
                    )
                }
                composable(Routes.GRAMMAR_TOPIC) { entry ->
                    GrammarTopicScreen(
                        topicId = entry.arguments?.getString("topicId").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onOpenUnit = { nav.navigate(Routes.unit(it)) },
                        onPractise = { nav.navigate(Routes.lesson(Practice.UNIT_ID, com.gleaped.italianlearning.domain.practice.RuleCheck.lessonId(it))) },
                    )
                }
                composable(Routes.LOOKUP) {
                    LookupScreen(
                        onBack = { nav.popBackStack() },
                        onSay = { nav.navigate(Routes.say(it)) { launchSingleTop = true } },
                        onOpenEntry = { id, form -> nav.navigate(if (form == null) Routes.word(id) else Routes.wordForms(id, form)) },
                    )
                }
                composable(
                    Routes.WORD,
                    arguments = listOf(navArgument("form") { nullable = true; defaultValue = null }),
                ) { entry ->
                    WordEntryScreen(
                        lemmaId = entry.arguments?.getString("lemmaId")?.toLongOrNull() ?: -1L,
                        form = entry.arguments?.getString("form"),
                        onBack = { nav.popBackStack() },
                        onOpenEntry = { nav.navigate(Routes.word(it)) },
                        onDrill = { nav.navigate(Routes.verbs(it)) },
                    )
                }
                composable(Routes.REVIEW) {
                    val inSession = session?.onReview == true
                    ReviewScreen(
                        onDone = { if (inSession) advanceSession() else nav.navigateTopLevel(Routes.TODAY) },
                        sessionNextLabel = if (inSession) nextLabel() else null,
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(onOpenSection = { nav.navigate(Routes.settingsSection(it)) { launchSingleTop = true } })
                }
                composable(Routes.SETTINGS_SECTION) { entry ->
                    SettingsScreen(section = entry.arguments?.getString("section"))
                }
                composable(Routes.UNIT) { entry ->
                    val unitId = entry.arguments?.getString("unitId").orEmpty()
                    UnitScreen(
                        unitId = unitId,
                        onBack = { nav.popBackStack() },
                        onStartLesson = { u, l -> nav.navigate(Routes.lesson(u, l)) },
                        onOpenUnit = { nav.navigate(Routes.unit(it)) },
                        onOpenChallenge = { u, t -> nav.navigate(Routes.challenge(u, t)) },
                    )
                }
                composable(Routes.CHALLENGE) { entry ->
                    val unitId = entry.arguments?.getString("unitId").orEmpty()
                    val tipId = entry.arguments?.getString("tipId").orEmpty()
                    ChallengeScreen(
                        unitId = unitId,
                        tipId = tipId,
                        onClose = {
                            if (!nav.popBackStack()) nav.navigateTopLevel(Routes.TODAY)
                        },
                        onOpenLesson = { u, l ->
                            nav.navigate(Routes.lesson(u, l)) {
                                popUpTo(Routes.CHALLENGE) { inclusive = true }
                            }
                        },
                        onOpenUnit = { u ->
                            nav.navigate(Routes.unit(u)) {
                                popUpTo(Routes.CHALLENGE) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.LESSON) { entry ->
                    val unitId = entry.arguments?.getString("unitId").orEmpty()
                    val lessonId = entry.arguments?.getString("lessonId").orEmpty()
                    LessonScreen(
                        unitId = unitId,
                        lessonId = lessonId,
                        onClose = { nav.popBackStack() },
                        onOpenLesson = { u, l ->
                            nav.navigate(Routes.lesson(u, l)) {
                                popUpTo(Routes.LESSON) { inclusive = true }
                            }
                        },
                        onReview = {
                            nav.popBackStack()
                            nav.navigateTopLevel(Routes.REVIEW)
                        },
                        onOpenRule = { nav.navigate(Routes.grammarTopic(it)) },
                        sessionNextLabel = if (session?.isCurrentLesson(unitId, lessonId) == true) nextLabel() else null,
                        onSessionNext = { advanceSession() },
                        onSessionPause = {
                            // The step is done; the session waits on Today for the next one.
                            if (GuidedSessionHolder.advance() == null) {
                                closeSession(GuidedSessionHolder.ended)
                            } else {
                                nav.popBackStack()
                            }
                        },
                    )
                }
            }
            }
            }
          }
            val shared by SharedIn.waiting.collectAsStateWithLifecycle()
            LaunchedEffect(shared) {
                // The screen itself takes the text; a single word is looked up where one is.
                val item = shared?.takeIf { !it.isWord } ?: return@LaunchedEffect
                val screen = if (item.audio != null) Routes.OVERHEARD else if (item.photo != null) Routes.WRITTEN else Routes.OUTSIDE
                LeaveGuards.ask { nav.navigate(screen) { launchSingleTop = true } }
            }
            // After NavHost in the same composition, so the graph is set before navigating.
            LaunchedEffect(deepLink) {
                val link = deepLink ?: return@LaunchedEffect
                // A reminder tapped during an oral exam or a conversation must not throw it away.
                LeaveGuards.ask {
                    when (val target = link.target) {
                        ReminderTarget.Today -> nav.navigateTopLevel(Routes.TODAY)
                        ReminderTarget.Review -> nav.navigateTopLevel(Routes.REVIEW)
                        ReminderTarget.Evening -> nav.navigate(Routes.EVENING) { launchSingleTop = true }
                        ReminderTarget.Overheard -> nav.navigate(Routes.OVERHEARD) { launchSingleTop = true }
                        ReminderTarget.Say -> nav.navigate(Routes.say()) { launchSingleTop = true }
                        ReminderTarget.Lookup -> nav.navigate(Routes.LOOKUP) { launchSingleTop = true }
                        ReminderTarget.Conversations -> nav.navigate(Routes.CONVERSATION) { launchSingleTop = true }
                        is ReminderTarget.Call -> nav.navigate(if (target.callId.isEmpty()) Routes.CALL else "${Routes.CALL}/${target.callId}") {
                            popUpTo(Routes.CALL_FROM) { inclusive = true }
                        }
                        is ReminderTarget.Lesson -> nav.navigate(Routes.lesson(target.unitId, target.lessonId)) {
                            // It takes the place of a lesson left open days ago.
                            popUpTo(Routes.LESSON) { inclusive = true }
                        }
                        is ReminderTarget.Challenge -> nav.navigate(Routes.challenge(target.unitId, target.tipId)) {
                            // A newer challenge replaces one that is still open.
                            popUpTo(Routes.CHALLENGE) { inclusive = true }
                        }
                    }
                }
                onDeepLinkHandled(link)
            }
        }
    }
}
