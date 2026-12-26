package com.gleaped.italianlearning.ui.settings

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import com.gleaped.italianlearning.ui.components.ChoiceChip
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.gleaped.italianlearning.ui.components.LARGE_TEXT
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.filled.PlayArrow
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.WhatsNewDialog
import com.gleaped.italianlearning.domain.profile.WhatsNew
import android.content.ContentResolver
import android.net.Uri
import com.gleaped.italianlearning.domain.backup.Backup
import com.gleaped.italianlearning.domain.backup.BackupCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.format.FormatStyle
import java.time.format.DateTimeFormatter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.LaunchedEffect
import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.speech.tts.TextToSpeech
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import com.gleaped.italianlearning.domain.speech.RecordedVoice
import com.gleaped.italianlearning.domain.speech.RecordedVoices
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gleaped.italianlearning.AppContainer
import com.gleaped.italianlearning.data.db.ReminderEntity
import com.gleaped.italianlearning.data.settings.Settings
import com.gleaped.italianlearning.data.settings.TextSize
import com.gleaped.italianlearning.data.settings.ThemeMode
import com.gleaped.italianlearning.data.settings.UiStyle
import com.gleaped.italianlearning.domain.profile.LearnerName
import com.gleaped.italianlearning.domain.profile.OwnGoal
import com.gleaped.italianlearning.domain.srs.CoreDeck
import com.gleaped.italianlearning.reminders.Notifications
import com.gleaped.italianlearning.reminders.toMask
import com.gleaped.italianlearning.reminders.toSpec
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.util.Locale
import com.gleaped.italianlearning.speech.ParakeetEngine
import com.gleaped.italianlearning.speech.WhisperModel
import kotlin.math.roundToInt

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.settings
    private val reminderDao = container.database.reminderDao()

    val settings: StateFlow<Settings?> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val reminders: StateFlow<List<ReminderEntity>> =
        reminderDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun update(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private fun updateReminders(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            container.reminderScheduler.reschedule()
        }
    }

    fun setSpeechRate(v: Float) {
        container.tts.setRate(v)
        update { repo.setSpeechRate(v) }
    }

    fun setAutoPlay(v: Boolean) = update { repo.setAutoPlay(v) }
    fun setSpeechPractice(v: Boolean) = update { repo.setSpeechPractice(v) }
    fun setListenFirst(v: Boolean) = update { repo.setListenFirst(v) }
    fun setHandsFree(v: Boolean) = update { repo.setHandsFree(v) }
    fun setWhisper(v: Boolean) = update { repo.setWhisperEnabled(v) }
    fun setWhisperModel(id: String) = update { repo.setWhisperModel(id) }

    /** Chooses the Italian voice (blank = best installed) and plays a sample of it. */
    fun setVoice(name: String) {
        container.tts.setPreferredVoice(name)
        update { repo.setVoiceName(name) }
        testVoice()
    }
    /**
     * Chooses [voice] as the woman's (main) or the man's (second speaker) recorded voice, keeping
     * the other one, and plays its sample when it is downloaded.
     */
    fun setRecordedVoice(current: String, voice: RecordedVoice, woman: Boolean) {
        val choice = RecordedVoices.parse(current)
        val style = RecordedVoices.format(if (woman) choice.copy(main = voice.code) else choice.copy(second = voice.code))
        update { repo.setVoiceStyle(style) }
        container.tts.voiceStyle = style
        container.tts.playSample(voice)
    }
    fun setDailyNewCards(v: Int) = update { repo.setDailyNewCards(v) }
    fun setAdaptPace(v: Boolean) = update { repo.setAdaptPace(v) }
    fun setDesiredRetention(v: Int) = update { repo.setDesiredRetention(v) }
    fun setExamDate(epochDay: Long) = update { repo.setExamDate(epochDay) }
    fun setOwnGoal(value: String) = update { repo.setOwnGoal(value) }
    fun setCoreWords(v: Int) = update { repo.setCoreWordsPerDay(v) }
    fun setStartLevel(v: StartLevel) = update { repo.setStartLevel(v) }
    fun setUnlockAll(v: Boolean) = update { repo.setUnlockAll(v) }
    fun setUiStyle(v: UiStyle) = update { repo.setUiStyle(v) }
    fun setTheme(v: ThemeMode) = update { repo.setThemeMode(v) }
    fun setTextSize(v: TextSize) = update { repo.setTextSize(v) }
    fun setUserName(v: String) = update { repo.setUserName(v) }
    fun setPaused(v: Boolean) = updateReminders { repo.setRemindersPaused(v) }
    fun setQuietAfterPractice(v: Boolean) = update { repo.setQuietAfterPractice(v) }
    fun setReminderGrammar(v: Boolean) = update { repo.setReminderGrammar(v) }
    fun setReminderReview(v: Boolean) = update { repo.setReminderReview(v) }
    fun setReminderNextLesson(v: Boolean) = update { repo.setReminderNextLesson(v) }

    fun addReminder(hour: Int, minute: Int) = updateReminders {
        reminderDao.insert(ReminderEntity(hour = hour, minute = minute, daysMask = DayOfWeek.entries.toSet().toMask(), enabled = true))
    }

    fun updateReminder(r: ReminderEntity) = updateReminders { reminderDao.update(r) }
    fun deleteReminder(r: ReminderEntity) = updateReminders { reminderDao.delete(r) }

    fun toggleDay(r: ReminderEntity, day: DayOfWeek) {
        val days = r.toSpec().days.toMutableSet()
        if (!days.add(day)) days.remove(day)
        updateReminder(r.copy(daysMask = days.toMask()))
    }

    fun testVoice() = container.tts.speak(RecordedVoices.SAMPLE)

    /** The safety copies on this phone, newest first. */
    private val _copies = MutableStateFlow<List<java.io.File>>(emptyList())
    val copies: StateFlow<List<java.io.File>> = _copies.asStateFlow()

    fun loadCopies() = update { _copies.value = container.snapshots.all() }

    fun readCopy(file: java.io.File) = update {
        val backup = container.snapshots.read(file)
        if (backup == null) _backupMessage.value = "That copy could not be read." else _pendingRestore.value = backup
    }

    private val _working = MutableStateFlow<String?>(null)

    /** Said over the screen while the progress is being replaced; nothing else may be done meanwhile. */
    val working: StateFlow<String?> = _working.asStateFlow()

    /** Runs to its end even when the screen is left: half a restore would be worse than none. */
    private fun replaceProgress(what: String, block: suspend () -> Unit) {
        if (_working.value != null) return
        _working.value = what
        container.appScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _backupMessage.value = "That did not work. What you had before is under \"Safety copies\" below."
            }
            // The dialog stays up until the restart, so that no open store writes its old copy back.
            if (_restartNeeded.value) container.restartSoon() else _working.value = null
        }
    }

    fun resetProgress() = replaceProgress("Resetting…") {
        // One last copy first, in case it was a slip of the thumb.
        if (!container.snapshots.take(beforeChange = true)) {
            _backupMessage.value = "Nothing was reset, because the safety copy could not be saved. Free some space and try again."
            return@replaceProgress
        }
        container.backup.clearFiles()
        container.learning.resetProgress()
        repo.clearLessonCheckpoints()
        repo.clearLearnerData()
        _restartNeeded.value = true
    }

    private val _backupMessage = MutableStateFlow<String?>(null)

    /** What the last backup or restore did, for a line under the buttons. */
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()

    /** A restore wrote files that open stores have cached: the app restarts to load them. */
    private val _restartNeeded = MutableStateFlow(false)

    private val _pendingRestore = MutableStateFlow<Backup?>(null)

    /** A backup file that was read and waits for the learner's confirmation. */
    val pendingRestore: StateFlow<Backup?> = _pendingRestore.asStateFlow()

    fun exportBackup(resolver: ContentResolver, uri: Uri) = update {
        _backupMessage.value = try {
            val backup = container.backup.export(System.currentTimeMillis())
            withContext(Dispatchers.IO) {
                val out = resolver.openOutputStream(uri, "wt") ?: error("no stream")
                out.use { it.write(BackupCodec.encode(backup).toByteArray(Charsets.UTF_8)) }
            }
            "Backup saved: ${BackupCodec.summary(backup)}."
        } catch (e: Exception) {
            "The backup could not be saved. Try another folder."
        }
    }

    fun readBackup(resolver: ContentResolver, uri: Uri) = update {
        val backup = try {
            withContext(Dispatchers.IO) {
                resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }.let(BackupCodec::decode)
            }
        } catch (e: Exception) {
            null
        }
        if (backup == null) {
            _backupMessage.value = "That file is not an Italiano backup, so nothing was changed."
        } else {
            _pendingRestore.value = backup
        }
    }

    fun cancelRestore() {
        _pendingRestore.value = null
    }

    fun confirmRestore() {
        val backup = _pendingRestore.value ?: return
        _pendingRestore.value = null
        replaceProgress("Restoring…") {
            var copied = false
            _backupMessage.value = try {
                check(container.snapshots.take(beforeChange = true)) { "no safety copy" }
                copied = true
                val restart = container.backup.restore(backup)
                _restartNeeded.value = restart
                "Restored: ${BackupCodec.summary(backup)}." + if (restart) " Restarting to load it all…" else ""
            } catch (e: Exception) {
                if (copied) {
                    "The backup could not be restored, so your progress is as it was. The phone may be full: free some space and try again."
                } else {
                    "The backup was not restored. Nothing was changed, because the safety copy could not be saved. Free some space and try again."
                }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container) }
        }
    }
}

private fun formatTime(context: Context, hour: Int, minute: Int): String =
    if (DateFormat.is24HourFormat(context)) {
        String.format(Locale.ROOT, "%02d:%02d", hour, minute)
    } else {
        val h = if (hour % 12 == 0) 12 else hour % 12
        String.format(Locale.ROOT, "%d:%02d %s", h, minute, if (hour < 12) "AM" else "PM")
    }

private fun showTimePicker(context: Context, hour: Int, minute: Int, onPicked: (Int, Int) -> Unit) {
    TimePickerDialog(context, { _, h, m -> onPicked(h, m) }, hour, minute, DateFormat.is24HourFormat(context)).show()
}

/** Relaunches the app in a fresh process, so every store reads the restored files. */
internal fun restartApp(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    val component = launch.component ?: return
    context.startActivity(Intent.makeRestartActivityTask(component))
    Runtime.getRuntime().exit(0)
}

private fun safeStart(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // Nothing to open on this device; the setting simply isn't available.
    }
}

private val DAY_LABELS = mapOf(
    DayOfWeek.MONDAY to "Mon",
    DayOfWeek.TUESDAY to "Tue",
    DayOfWeek.WEDNESDAY to "Wed",
    DayOfWeek.THURSDAY to "Thu",
    DayOfWeek.FRIDAY to "Fri",
    DayOfWeek.SATURDAY to "Sat",
    DayOfWeek.SUNDAY to "Sun",
)

/** The pages of Settings. The first screen lists them, each with a line saying how it is set now. */
enum class SettingsSection(val id: String, val title: String) {
    PROFILE("profile", "Tu e l'esame"),
    REMINDERS("reminders", "Promemoria"),
    AUDIO("audio", "Voci e audio"),
    SPEAKING("speaking", "Parlare"),
    STUDY("study", "Studio"),
    LOOK("look", "Aspetto"),
    DATA("data", "Dati e backup"),
    ;

    companion object {
        fun of(id: String?): SettingsSection? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Settings: a short menu of seven pages instead of one long scroll. [section] is the page to show,
 * or null for the menu; [onOpenSection] opens a page by its id.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(section: String? = null, onOpenSection: (String) -> Unit = {}) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val settingsOrNull by vm.settings.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val settings = settingsOrNull ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (SettingsSection.of(section)) {
            null -> SettingsMenu(settings, reminders, onOpenSection)
            SettingsSection.PROFILE -> ProfileSettings(vm, settings)
            SettingsSection.REMINDERS -> ReminderSettings(vm, settings, reminders)
            SettingsSection.AUDIO -> AudioSettings(vm, settings, container)
            SettingsSection.SPEAKING -> SpeakingSettings(vm, settings, container)
            SettingsSection.STUDY -> StudySettings(vm, settings)
            SettingsSection.LOOK -> LookSettings(vm, settings)
            SettingsSection.DATA -> DataSettings(vm)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** The first screen: one row per page, with how it is set now, then the privacy note and version. */
@Composable
private fun SettingsMenu(settings: Settings, reminders: List<ReminderEntity>, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    fun summary(section: SettingsSection): String = when (section) {
        SettingsSection.PROFILE -> listOf(
            settings.userName.ifBlank { "No name set" },
            if (settings.examDateEpochDay > 0) "exam " + LocalDate.ofEpochDay(settings.examDateEpochDay).format(dateFormat) else "no exam date",
        ).joinToString(" · ")
        SettingsSection.REMINDERS -> {
            val on = reminders.count { it.enabled }
            when {
                reminders.isEmpty() -> "None yet"
                settings.remindersPaused -> "Paused"
                on == 1 -> "1 reminder on"
                else -> "$on reminders on"
            }
        }
        SettingsSection.AUDIO -> "Speed ${(settings.speechRate * 100).roundToInt()}% · recorded voices · playback"
        SettingsSection.SPEAKING -> when {
            !settings.speechPracticeEnabled -> "Microphone off: you type instead"
            settings.whisperEnabled -> "On-device recogniser"
            else -> "Android's recogniser"
        }
        SettingsSection.STUDY -> "From ${settings.startLevel.id} · ${settings.dailyNewCards} new cards a day · remember ${settings.desiredRetentionPercent}%"
        SettingsSection.LOOK -> listOf(
            if (settings.uiStyle == UiStyle.MAJORCA) "Maiolica" else "Classic",
            when (settings.themeMode) {
                ThemeMode.SYSTEM -> "System"
                ThemeMode.LIGHT -> "Light"
                ThemeMode.DARK -> "Dark"
            },
            "text ${settings.textSize.label}",
        ).joinToString(" · ")
        SettingsSection.DATA -> "Save or restore a backup, reset"
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        SettingsSection.entries.forEachIndexed { i, section ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpen(section.id) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(section.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        summary(section),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
    var news by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { news = true }) { Text("Novità: what's new in the app") }
    if (news) WhatsNewDialog(WhatsNew.unseen(0)) { news = false }
    Text(
        "Italiano works fully offline. Nothing leaves your phone: no account, no tracking.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        "Version ${appVersion(context)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ProfileSettings(vm: SettingsViewModel, settings: Settings) {
    SectionTitle("Your name")
    Text(
        "Used when people in the lessons talk to you.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    var nameDraft by remember(settings.userName) { mutableStateOf(settings.userName) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = nameDraft,
            onValueChange = { nameDraft = it.take(LearnerName.MAX_LENGTH) },
            singleLine = true,
            label = { Text("Name") },
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = { vm.setUserName(nameDraft) },
            enabled = LearnerName.clean(nameDraft) != settings.userName,
        ) { Text("Save") }
    }
    SectionTitle("What your Italian is for")
    var goalDraft by remember(settings.ownGoal) { mutableStateOf(settings.ownGoal) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = goalDraft,
            onValueChange = { goalDraft = it.take(OwnGoal.MAX_LENGTH) },
            singleLine = true,
            label = { Text("Shown on Oggi") },
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = { vm.setOwnGoal(goalDraft) },
            enabled = OwnGoal.clean(goalDraft) != settings.ownGoal,
        ) { Text("Save") }
    }
    SectionTitle("CELI 3 exam")
    ExamDateSection(examEpochDay = settings.examDateEpochDay, onChange = vm::setExamDate)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderSettings(vm: SettingsViewModel, settings: Settings, reminders: List<ReminderEntity>) {
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(Notifications.canPost(context)) }

    val addWithPicker = {
        showTimePicker(context, 19, 0) { h, m -> vm.addReminder(h, m) }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = granted && Notifications.canPost(context)
        // Create the reminder either way; a banner explains how to enable notifications.
        addWithPicker()
    }
    val onAddReminder = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.canPost(context)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationsAllowed = Notifications.canPost(context)
            addWithPicker()
        }
    }

    SwitchRow(
        title = "Pause all reminders",
        subtitle = "Keeps your reminders but stops notifications until you switch this off.",
        checked = settings.remindersPaused,
        onChange = vm::setPaused,
    )
    if (reminders.isNotEmpty() && !notificationsAllowed) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(12.dp)) {
                Text("Notifications are turned off for Italiano, so reminders can't appear.")
                TextButton(onClick = {
                    val intent = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    safeStart(context, intent)
                }) { Text("Open notification settings") }
            }
        }
    }
    if (reminders.isEmpty()) {
        Text(
            "No reminders yet. Add one or more gentle nudges at times that suit you.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    reminders.forEach { r ->
        val days = r.toSpec().days
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        showTimePicker(context, r.hour, r.minute) { h, m -> vm.updateReminder(r.copy(hour = h, minute = m)) }
                    }) {
                        Text(formatTime(context, r.hour, r.minute), style = MaterialTheme.typography.headlineSmall)
                    }
                    Spacer(Modifier.weight(1f))
                    Switch(checked = r.enabled, onCheckedChange = { vm.updateReminder(r.copy(enabled = it)) })
                    IconButton(onClick = { vm.deleteReminder(r) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete reminder")
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        ChoiceChip(
                            selected = day in days,
                            onClick = { vm.toggleDay(r, day) },
                            label = { Text(DAY_LABELS.getValue(day)) },
                        )
                    }
                }
                if (days.isEmpty()) {
                    Text("Pick at least one day.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    FilledTonalButton(onClick = onAddReminder, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(Modifier.padding(4.dp))
        Text("Add reminder")
    }
    Text(
        "If you haven't opened the app for a couple of days, reminders come at most once a day, then every third day, then once a week, until you're back.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SwitchRow(
        "Quiet once I've practised",
        "No more reminders on a day when you have already done a lesson or a review.",
        settings.quietAfterPractice,
        vm::setQuietAfterPractice,
    )
    Text("What reminders can be about", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
    SwitchRow(
        "Grammar tips & challenges",
        "A rule from a unit you've started, with a quick challenge to try.",
        settings.reminderGrammar,
        vm::setReminderGrammar,
    )
    SwitchRow(
        "Vocabulary review",
        "When review cards are ready.",
        settings.reminderReview,
        vm::setReminderReview,
    )
    SwitchRow(
        "Next lesson",
        "Your next lesson on the path.",
        settings.reminderNextLesson,
        vm::setReminderNextLesson,
    )
    if (!settings.reminderGrammar && !settings.reminderReview && !settings.reminderNextLesson) {
        Text(
            "With all three off, reminders use a short friendly nudge instead.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

}

@Composable
private fun AudioSettings(vm: SettingsViewModel, settings: Settings, container: AppContainer) {
    val context = LocalContext.current
    // The voices first, then how they play, then the phone's own voice, folded away.
    RecordedVoicesSection(container, settings.voiceStyle) { voice, woman -> vm.setRecordedVoice(settings.voiceStyle, voice, woman) }
    HorizontalDivider()
    SectionTitle("Playback")
    Text("Speech speed: ${(settings.speechRate * 100).roundToInt()}%", style = MaterialTheme.typography.bodyLarge)
    Slider(
        value = settings.speechRate,
        onValueChange = vm::setSpeechRate,
        valueRange = 0.5f..1.3f,
        steps = 7,
    )
    SwitchRow("Play audio automatically", "Listening exercises and role-plays start playing on their own.", settings.autoPlayAudio, vm::setAutoPlay)
    SwitchRow(
        "Listen before reading",
        "In role-plays you hear the other person's line first. Its text appears when you answer, or when you tap Show text.",
        settings.listenFirst,
        vm::setListenFirst,
    )
    HorizontalDivider()
    // The recorded voices cover the course; the phone's own voice is a fallback most people never change.
    MoreOptions("Phone voice") {
        Text(
            "Reads anything the recorded voices do not have.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::testVoice) { Text("Test voice") }
            OutlinedButton(onClick = {
                safeStart(context, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("Install Italian voice") }
        }
        val voices by container.tts.voices.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { container.tts.refreshVoices() }
        if (voices.size > 1) {
            val chosen = voices.firstOrNull { it.name == settings.voiceName }
            VoiceRow("Automatic (best installed)", chosen == null) { vm.setVoice("") }
            voices.forEach { v -> VoiceRow(v.label, chosen == v) { vm.setVoice(v.name) } }
            Text(
                "Tap a voice to hear it. In dialogues the other speaker uses a different voice.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "Only one Italian voice is installed, so in dialogues the other speaker is the same voice at a lower pitch. " +
                    "More voices can be added in Android's text-to-speech settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The microphone and which recogniser hears you. */
@Composable
private fun SpeakingSettings(vm: SettingsViewModel, settings: Settings, container: AppContainer) {
    SwitchRow(
        "Speaking practice",
        "Use the microphone for speaking exercises. Off = type your answers instead.",
        settings.speechPracticeEnabled,
        vm::setSpeechPractice,
    )
    if (settings.speechPracticeEnabled) {
        SwitchRow(
            "Hands-free conversations",
            "In Conversazione the microphone opens by itself after the partner has spoken.",
            settings.handsFree,
            vm::setHandsFree,
        )
        HorizontalDivider()
        WhisperSection(container, settings.whisperEnabled, settings.whisperModel, vm::setWhisper, vm::setWhisperModel)
    }
}

@Composable
private fun StudySettings(vm: SettingsViewModel, settings: Settings) {
    SectionTitle("Starting level")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StartLevel.entries.forEach { level ->
            ChoiceChip(selected = settings.startLevel == level, onClick = { vm.setStartLevel(level) }, label = { Text(level.id) })
        }
    }
    Text(
        "${settings.startLevel.english}: ${settings.startLevel.example.replaceFirstChar { it.lowercase() }.replace("i can", "I can")}. " +
            "Your next lesson comes from here on. Lower levels stay open, and nothing you have done is lost.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text("New review cards per day: ${settings.dailyNewCards}", style = MaterialTheme.typography.bodyLarge)
    Slider(
        value = settings.dailyNewCards.toFloat(),
        onValueChange = { vm.setDailyNewCards(it.roundToInt()) },
        valueRange = 0f..40f,
        steps = 7,
    )
    Text("Remember at least ${settings.desiredRetentionPercent}% when a card comes back", style = MaterialTheme.typography.bodyLarge)
    Slider(
        value = settings.desiredRetentionPercent.toFloat(),
        onValueChange = { vm.setDesiredRetention(it.roundToInt()) },
        valueRange = 80f..95f,
        steps = 14,
    )
    Text(
        "Higher means cards return sooner, so more reviews a day and fewer forgotten words. 90% suits most people; " +
            "go to 93 or 95 in the weeks before an exam.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SwitchRow(
        "Follow my memory",
        "Ripasso learns from your answers how long words really stay with you, and asks sooner or later to fit.",
        settings.adaptPace,
        vm::setAdaptPace,
    )
    Text(
        if (settings.coreWordsPerDay == 0) "Core words: off" else "Core words added each day: ${settings.coreWordsPerDay}",
        style = MaterialTheme.typography.bodyLarge,
    )
    Slider(
        value = settings.coreWordsPerDay.toFloat(),
        onValueChange = { vm.setCoreWords(it.roundToInt()) },
        valueRange = 0f..CoreDeck.MAX_PER_DAY.toFloat(),
        steps = CoreDeck.MAX_PER_DAY - 1,
    )
    Text(
        "Each day the most frequent nouns, verbs, adjectives and adverbs the course has not taught yet join your review cards, " +
            "starting from words you probably know. They are offered within the new cards per day above, so raise that number to meet them sooner.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SwitchRow("Unlock all units", "Skip ahead freely instead of finishing units in order.", settings.unlockAllUnits, vm::setUnlockAll)
}

@Composable
private fun LookSettings(vm: SettingsViewModel, settings: Settings) {
    SectionTitle("Design")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UiStyle.entries.forEach { style ->
            ChoiceChip(
                selected = settings.uiStyle == style,
                onClick = { vm.setUiStyle(style) },
                label = { Text(if (style == UiStyle.MAJORCA) "Maiolica" else "Classic") },
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEach { mode ->
            ChoiceChip(
                selected = settings.themeMode == mode,
                onClick = { vm.setTheme(mode) },
                label = {
                    Text(
                        when (mode) {
                            ThemeMode.SYSTEM -> "System"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        },
                    )
                },
            )
        }
    }

    SectionTitle("Text size")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextSize.entries.forEach { size ->
            ChoiceChip(
                selected = settings.textSize == size,
                onClick = { vm.setTextSize(size) },
                label = { Text(size.label) },
            )
        }
    }
    Text(
        "Esempio: Penso che sia una buona idea.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataSettings(vm: SettingsViewModel) {
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    val backupMessage by vm.backupMessage.collectAsStateWithLifecycle()
    val working by vm.working.collectAsStateWithLifecycle()
    working?.let { what ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(what) },
            text = { Text("One moment, please. The app may start again by itself.") },
            confirmButton = {},
        )
    }
    val pendingRestore by vm.pendingRestore.collectAsStateWithLifecycle()
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(context.contentResolver, uri)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.readBackup(context.contentResolver, uri)
    }
    pendingRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = vm::cancelRestore,
            title = { Text("Restore this backup?") },
            text = {
                Text(
                    "The backup holds ${BackupCodec.summary(backup)}. It replaces the lessons, review cards, streak and " +
                        "saved writing on this phone, and your settings come back with it. What is here now is kept as a safety copy first.",
                )
            },
            confirmButton = { TextButton(onClick = vm::confirmRestore) { Text("Restore") } },
            dismissButton = { TextButton(onClick = vm::cancelRestore) { Text("Cancel") } },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all progress?") },
            text = { Text("This clears completed lessons, review cards, your streak, and the scores and memory of the drills. Your writing, conversations, settings and reminders stay, and a safety copy is kept here first.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    vm.resetProgress()
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
    Text(
        "A backup is one file with your lessons, review cards, streak, saved writing and settings. Keep it somewhere safe, " +
            "or use it to move to a new phone.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            try {
                saveBackup.launch(BackupCodec.fileName(LocalDate.now()))
            } catch (e: ActivityNotFoundException) {
                // No file picker on this device; nothing to do.
            }
        }) { Text("Save a backup") }
        OutlinedButton(onClick = {
            try {
                openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
            } catch (e: ActivityNotFoundException) {
                // No file picker on this device; nothing to do.
            }
        }) { Text("Restore a backup") }
    }
    backupMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    val copies by vm.copies.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadCopies() }
    if (copies.isNotEmpty()) {
        MoreOptions("Safety copies") {
            Text(
                "The app keeps a few copies of its own, one a week. They are on this phone only, so save a backup as well.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            copies.forEach { file ->
                val day = com.gleaped.italianlearning.data.backup.SnapshotStore.dayOf(file)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(day?.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)) ?: file.name, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.readCopy(file) }) { Text("Restore") }
                }
            }
        }
    }
    MoreOptions("Advanced") {
        FlagsSection()
        OutlinedButton(onClick = { confirmReset = true }) { Text("Reset progress…") }
    }
}

@Suppress("DEPRECATION")
private fun appVersion(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
} catch (e: Exception) {
    "?"
}

/** Rarely needed settings, folded away so the first view of Settings stays short. */
@Composable
private fun MoreOptions(title: String, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) {
        Text(if (open) "$title \u25B2" else "$title \u25BC")
    }
    if (open) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
}

@Composable
private fun VoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    // The whole row is the switch, so its name is read with it and it is easy to hit.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * The recorded voices: the woman's voice and the man's voice (who share the lines about evenly) are
 * chosen separately, each row to hear, choose and download a voice. Choosing a voice that is not
 * downloaded yet starts its download; lines it lacks use the default voice, then the phone.
 */
@Composable
private fun RecordedVoicesSection(container: AppContainer, style: String, onSelect: (RecordedVoice, Boolean) -> Unit) {
    val state by container.voicePack.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val choice = RecordedVoices.parse(style)
    SectionTitle("Recorded voices")
    Text(
        if (state.outdated) {
            "New, far more natural voices are available. Download them again to replace the old recordings."
        } else {
            "Natural Italian voices, made with a speech model, for every lesson line, dialogue and role-play. Lines are spoken by a woman or a man, " +
                "about half each, so choose the woman's and the man's voice you like best. Each downloads once on Wi-Fi, then works offline."
        },
        style = MaterialTheme.typography.bodySmall,
        color = if (state.outdated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    fun download(voice: RecordedVoice) {
        scope.launch { if (container.voicePack.download(voice)) container.tts.playSample(voice) }
    }

    @Composable
    fun group(title: String, voices: List<RecordedVoice>, chosen: String, woman: Boolean) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        voices.forEach { voice ->
            val installed = voice.code in state.voices
            val downloading = state.downloading == voice.pack
            val buttons = @Composable {
                IconButton(onClick = { container.tts.playSample(voice) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Listen to ${voice.name}")
                }
                when {
                    downloading -> TextButton(onClick = { container.voicePack.cancelDownload() }) { Text("Stop") }
                    !installed -> TextButton(enabled = state.downloading == null, onClick = { download(voice) }) { Text("Download") }
                    voice.pack in state.updates -> TextButton(enabled = state.downloading == null, onClick = { download(voice) }) { Text("Update") }
                }
            }
            // With large text the buttons go below, or the name gets a column one word wide.
            val largeText = LocalDensity.current.fontScale > LARGE_TEXT
            Row(
                Modifier.fillMaxWidth().selectable(selected = chosen == voice.code, role = Role.RadioButton) {
                    onSelect(voice, woman)
                    if (!installed && state.downloading == null) download(voice)
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = chosen == voice.code, onClick = null, modifier = Modifier.padding(12.dp))
                Column(Modifier.weight(1f)) {
                    // The buttons share the line with the name only, so the description keeps the full width.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(voice.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        if (!largeText) buttons()
                    }
                    Text(voice.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (downloading) {
                        ProgressBar(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                    if (largeText) Row(verticalAlignment = Alignment.CenterVertically) { buttons() }
                }
            }
        }
    }

    LaunchedEffect(state.voices) { container.voicePack.checkUpdates() }
    if (state.updates.isNotEmpty()) {
        Text(
            "New recordings are ready: more of the app now speaks in these voices. An update fetches only what is new.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    group("Woman's voice", RecordedVoices.women, choice.main, woman = true)
    group("Man's voice", RecordedVoices.men, choice.second, woman = false)
    if (state.installed) {
        Text(
            "${state.files} recorded lines, ${state.megabytes} MB.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        var confirmRemove by remember { mutableStateOf(false) }
        var removing by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { confirmRemove = true }, enabled = !removing) { Text(if (removing) "Removing…" else "Remove recorded voices") }
        if (confirmRemove) {
            AlertDialog(
                onDismissRequest = { confirmRemove = false },
                title = { Text("Remove the recorded voices?") },
                text = { Text("This frees ${state.megabytes} MB. The app then speaks with the phone's own voice until you download them again.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmRemove = false
                        removing = true
                        container.tts.stop()
                        container.appScope.launch {
                            withContext(Dispatchers.IO) { container.voicePack.deleteAll() }
                            removing = false
                        }
                    }) { Text("Remove") }
                },
                dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Keep them") } },
            )
        }
    }
    state.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun WhisperSection(
    container: AppContainer,
    enabled: Boolean,
    modelId: String,
    onEnabled: (Boolean) -> Unit,
    onModel: (String) -> Unit,
) {
    val whisperState by container.whisper.state.collectAsStateWithLifecycle()
    val parakeetState by container.parakeet.state.collectAsStateWithLifecycle()
    SwitchRow(
        "On-device speech recognition",
        "A recogniser that runs on this phone, offline, instead of Android's. It needs a one-off model download, " +
            "then your voice never leaves the phone. Off = Android's recogniser.",
        enabled,
        onEnabled,
    )
    if (!whisperState.supported && !parakeetState.supported) {
        Text(
            "On-device recognition isn't available on this phone (it needs a 64-bit ARM phone), so Android's recogniser stays in use.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        return
    }
    if (!enabled) return
    val parakeetChosen = modelId == ParakeetEngine.ID
    val whisperModel = WhisperModel.of(modelId)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        if (whisperState.supported) {
            WhisperModel.entries.forEach { m ->
                ChoiceChip(
                    selected = !parakeetChosen && m == whisperModel,
                    onClick = { onModel(m.id) },
                    label = { Text("Whisper ${m.label} (${m.approxMb} MB)") },
                )
            }
        }
        if (parakeetState.supported) {
            ChoiceChip(
                selected = parakeetChosen,
                onClick = { onModel(ParakeetEngine.ID) },
                label = { Text("${ParakeetEngine.LABEL} (${ParakeetEngine.APPROX_MB} MB)") },
            )
        }
    }
    Text(
        when {
            parakeetChosen -> "Parakeet is the fastest. It guesses the language by itself, so with an accent it can drift into " +
                "English or other languages. If a Whisper model is also downloaded, answers that don't look Italian are " +
                "checked again with Whisper, which always listens for Italian. About 490 MB to download."
            whisperModel == WhisperModel.BASE -> "Whisper Base is a small download and quick, but it mishears more Italian."
            whisperModel == WhisperModel.SMALL -> "Whisper Small is more accurate than Base but slower and uses more memory."
            else -> "Whisper Turbo is the most accurate and always listens for Italian. It is slower than Parakeet " +
                "(a second or two per answer on a recent phone) and needs about 574 MB."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (parakeetChosen) {
        if (!parakeetState.supported) {
            Text(parakeetState.unsupportedReason.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            return
        }
        when {
            parakeetState.downloading -> {
                Text("Downloading and unpacking… ${parakeetState.percent}%", style = MaterialTheme.typography.bodySmall)
                ProgressBar(progress = { parakeetState.percent / 100f }, modifier = Modifier.fillMaxWidth())
            }
            parakeetState.installed -> {
                Text("Ready: Parakeet is installed. Speaking steps now use it.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { container.appScope.launch { container.parakeet.delete() } }) { Text("Remove Parakeet model") }
            }
            else -> {
                Text(
                    "Not active yet: the Parakeet model has to be downloaded first. Android's recogniser is used until then.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { container.appScope.launch { container.parakeet.download() } }) { Text("Download Parakeet model") }
            }
        }
        parakeetState.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        return
    }
    if (!whisperState.supported) {
        Text(
            "Whisper needs a 64-bit ARM processor from about 2018 or later. Choose Parakeet, or Android's recogniser stays in use.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        return
    }
    when {
        whisperState.downloading != null ->
            ProgressBar(progress = { whisperState.percent / 100f }, modifier = Modifier.fillMaxWidth())
        whisperModel in whisperState.installed -> {
            Text("Ready: Whisper ${whisperModel.label} is installed. Speaking steps now use it.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { container.appScope.launch { container.whisper.delete(whisperModel) } }) { Text("Remove Whisper ${whisperModel.label}") }
        }
        else -> {
            Text(
                "Not active yet: the Whisper ${whisperModel.label} model has to be downloaded first. Android's recogniser is used until then.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { container.appScope.launch { container.whisper.download(whisperModel) } }) { Text("Download Whisper ${whisperModel.label}") }
        }
    }
    whisperState.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
}
