package com.gleaped.italianlearning.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.domain.backup.BackupCodec
import com.gleaped.italianlearning.domain.profile.LearnerName
import com.gleaped.italianlearning.domain.profile.Placement
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.speech.RecordedVoice
import com.gleaped.italianlearning.domain.speech.RecordedVoices
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.settings.restartApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the learner chose on the three welcome pages. */
data class WelcomeChoices(val name: String, val startLevel: StartLevel, val voiceStyle: String, val downloadVoices: Boolean)

private const val PAGE_NAME = 0
private const val PAGE_LEVEL = 1
private const val PAGE_VOICES = 2

/**
 * First run, three short pages: the learner's name (lesson dialogues use it), where to start, and
 * whose voices to hear. Each can be passed over and changed later in Settings.
 */
@Composable
fun WelcomeScreen(onFinish: (WelcomeChoices) -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(PAGE_NAME) }
    var name by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf<StartLevel?>(null) }
    var style by rememberSaveable { mutableStateOf("") }
    val finish = { download: Boolean -> onFinish(WelcomeChoices(name, level ?: StartLevel.A1, style, download)) }

    BackHandler(enabled = page > PAGE_NAME) { page-- }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val scroll = rememberScrollState()
        LaunchedEffect(page) { scroll.scrollTo(0) }
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (page) {
                PAGE_NAME -> NamePage(name, onName = { name = it }, onNext = { page = PAGE_LEVEL }, onSkip = {
                    name = ""
                    page = PAGE_LEVEL
                })
                PAGE_LEVEL -> LevelPage(level, onLevel = { level = it }, onNext = { page = PAGE_VOICES })
                else -> VoicesPage(style, onStyle = { style = it }, onDownload = { finish(true) }, onLater = { finish(false) })
            }
        }
    }
}

@Composable
private fun PageTitle(italian: String, english: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(italian, style = MaterialTheme.typography.headlineMedium)
        Text(english, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MainButton(italian: String, english: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(italian, style = MaterialTheme.typography.titleMedium)
            Text(english, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun NamePage(name: String, onName: (String) -> Unit, onNext: () -> Unit, onSkip: () -> Unit) {
    val clean = LearnerName.clean(name)
    PageTitle("Ciao!", "Hello! A few calm minutes of Italian a day.")
    Text("Come ti chiami?", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
    OutlinedTextField(
        value = name,
        onValueChange = { onName(it.take(LearnerName.MAX_LENGTH)) },
        label = { Text("What should we call you?") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { if (clean.isNotEmpty()) onNext() }),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        "People in the lessons use it when they talk to you. It stays on this phone.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    MainButton("Avanti", "Next", enabled = clean.isNotEmpty(), onClick = onNext)
    TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text("Skip") }
    RestoreLink()
}

/** "I have a backup": reads a backup file, puts the progress back and ends the welcome. */
@Composable
private fun RestoreLink() {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // Outlives this screen: the settings in the backup end the welcome before the restore is over.
        container.appScope.launch {
            val backup = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }.let(BackupCodec::decode)
                }
            }.getOrNull()
            if (backup == null) {
                message = "That file is not an Italiano backup."
                return@launch
            }
            runCatching { container.backup.restore(backup) }
                .onSuccess { restart ->
                    container.settings.skipWelcome()
                    if (restart) restartApp(context.applicationContext)
                }
                .onFailure { message = "The backup could not be restored. The phone may be full: free some space and try again." }
        }
    }
    TextButton(
        onClick = { open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("I have a backup") }
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun LevelPage(level: StartLevel?, onLevel: (StartLevel) -> Unit, onNext: () -> Unit) {
    var checking by rememberSaveable { mutableStateOf(false) }
    var suggested by rememberSaveable { mutableStateOf(false) }
    if (checking) {
        PlacementCheck(
            onResult = {
                onLevel(it)
                suggested = true
                checking = false
            },
            onStop = { checking = false },
        )
        return
    }
    PageTitle("Quanto italiano sai?", "How much Italian do you know?")
    if (suggested && level != null) {
        Text("From your answers, this looks like a good place to start.", style = MaterialTheme.typography.bodyMedium)
    }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StartLevel.entries.forEach { option ->
            LevelCard(option, selected = option == level, onClick = { onLevel(option) })
        }
    }
    TextButton(onClick = { checking = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Not sure? Answer a few questions")
    }
    Text(
        "You can change this any time in Settings, and every level below stays open.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    MainButton("Avanti", "Next", enabled = level != null, onClick = onNext)
}

@Composable
private fun LevelCard(option: StartLevel, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.primaryContainer else colors.surface,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(option.italian, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(option.english, style = MaterialTheme.typography.bodyMedium)
            Text(option.example, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** The short "not sure" check: one question at a time, no score shown, only where it suggests starting. */
@Composable
private fun PlacementCheck(onResult: (StartLevel) -> Unit, onStop: () -> Unit) {
    var given by rememberSaveable { mutableStateOf("") }
    val answers = given.map { it == '1' }
    val question = Placement.next(answers)
    LaunchedEffect(given) { Placement.result(answers)?.let(onResult) }
    if (question == null) return
    fun answer(right: Boolean) {
        given += if (right) "1" else "0"
    }
    PageTitle("Quale parola?", "Which one fits? There is no score.")
    Text(question.sentence, style = MaterialTheme.typography.titleLarge)
    question.options.forEachIndexed { i, option ->
        OutlinedButton(onClick = { answer(i == question.answer) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(option, style = MaterialTheme.typography.titleMedium)
        }
    }
    TextButton(onClick = { answer(false) }, modifier = Modifier.fillMaxWidth()) { Text("I don't know") }
    TextButton(onClick = onStop, modifier = Modifier.fillMaxWidth()) { Text("I'll choose myself") }
}

@Composable
private fun VoicesPage(style: String, onStyle: (String) -> Unit, onDownload: () -> Unit, onLater: () -> Unit) {
    val container = LocalAppContainer.current
    val choice = RecordedVoices.parse(style)
    PageTitle("Con chi vuoi parlare?", "Whose voices would you like? Tap to listen.")
    VoiceGroup("La voce di lei", "Her voice", RecordedVoices.women, choice.main) {
        onStyle(RecordedVoices.format(choice.copy(main = it.code)))
        container.tts.playSample(it)
    }
    VoiceGroup("La voce di lui", "His voice", RecordedVoices.men, choice.second) {
        onStyle(RecordedVoices.format(choice.copy(second = it.code)))
        container.tts.playSample(it)
    }
    Text(
        "Natural voices made with a speech model. One download of about ${RecordedVoices.megabytes(choice)} MB, best on Wi-Fi, " +
            "then they work offline. You can carry on while it downloads.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    MainButton("Scarica e comincia", "Download and start", onClick = {
        container.tts.stop()
        onDownload()
    })
    TextButton(
        onClick = {
            container.tts.stop()
            onLater()
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Later: use the phone's own voice for now") }
}

@Composable
private fun VoiceGroup(italian: String, english: String, voices: List<RecordedVoice>, chosen: String, onPick: (RecordedVoice) -> Unit) {
    Column(Modifier.selectableGroup()) {
        Text(italian, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(english, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        voices.forEach { voice ->
            Row(
                Modifier.fillMaxWidth().selectable(selected = voice.code == chosen, role = Role.RadioButton) { onPick(voice) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = voice.code == chosen, onClick = null, modifier = Modifier.padding(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(voice.name, style = MaterialTheme.typography.bodyLarge)
                    Text(voice.short, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onPick(voice) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Listen to ${voice.name}")
                }
            }
        }
    }
}
