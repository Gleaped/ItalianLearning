package com.gleaped.italianlearning.speech

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.gleaped.italianlearning.domain.partner.TalkLine
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Google's Gemma 4 (Apache 2.0) in the two sizes made for phones. */
enum class PartnerModel(val label: String, val note: String, val bytes: Long, private val sha: String, private val repo: String) {
    LIGHT(
        "Light", "Short, simple answers. Runs on most recent phones.", 2_481_831_936L,
        "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415", "gemma-4-E2B",
    ),
    FULL(
        "Full", "Livelier and more to the point. For phones with 12 GB of memory or more.", 3_486_040_064L,
        "5fe10535721076d52470ace26f54952b1648fbbaf5e56f707e5432a74dc5bd1d", "gemma-4-E4B",
    );

    internal val fileName = "$repo-it.litertlm"
    internal val url = "https://huggingface.co/litert-community/$repo-it-litert-lm/resolve/main/$fileName"
    internal val sha256 get() = sha
}

data class PartnerState(
    /** Null when the phone can run it, otherwise why not. */
    val unsupportedReason: String? = null,
    val installed: PartnerModel? = null,
    val downloading: PartnerModel? = null,
    val percent: Int = 0,
    val error: String? = null,
)

/**
 * The language model behind "Quattro chiacchiere", run on the phone by LiteRT-LM. Downloaded only when the learner
 * asks for it; after that nothing said in a talk leaves the phone.
 */
class PartnerEngine(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.filesDir, "partner")
    private val memoryBytes: Long = runCatching {
        ActivityManager.MemoryInfo().also { (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }.totalMem
    }.getOrDefault(0L)

    /** The model that fits this phone. */
    val advised: PartnerModel = if (memoryBytes >= FULL_MEMORY_BYTES) PartnerModel.FULL else PartnerModel.LIGHT

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<PartnerState> = _state.asStateFlow()

    private val lock = Mutex()
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    @Volatile private var stopAsked = false

    private fun initialState(): PartnerState {
        PartnerModel.entries.forEach { ResumableDownload.forget(download(it)) }
        val reason = when {
            "arm64-v8a" !in Build.SUPPORTED_ABIS -> "It needs a 64-bit ARM phone."
            memoryBytes in 1 until LEAST_MEMORY_BYTES -> "It needs a phone with at least 6 GB of memory."
            else -> null
        }
        return PartnerState(reason, PartnerModel.entries.firstOrNull { file(it).length() == it.bytes })
    }

    private fun file(model: PartnerModel) = File(dir, model.fileName)
    private fun download(model: PartnerModel) = File(app.filesDir, model.fileName)

    /** Fetches [model], carrying on where a lost connection stopped, and removes the other one afterwards. */
    suspend fun fetch(model: PartnerModel) = withContext(Dispatchers.IO) {
        if (_state.value.downloading != null) return@withContext
        stopAsked = false
        _state.value = _state.value.copy(downloading = model, percent = 0, error = null)
        val arrived = download(model)
        try {
            ResumableDownload(model.url, arrived, spare = 0).run(
                onPercent = { if (it != _state.value.percent) _state.value = _state.value.copy(percent = it) },
                cancelled = { stopAsked },
            )
            if (arrived.length() != model.bytes || sha256(arrived) != model.sha256) {
                arrived.delete()
                error("the file did not arrive whole")
            }
            lock.withLock {
                releaseLocked()
                dir.deleteRecursively()
                dir.mkdirs()
                if (!arrived.renameTo(file(model))) error("the model could not be saved")
            }
            File(app.filesDir, arrived.name + ".etag").delete()
            _state.value = _state.value.copy(downloading = null, installed = model)
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                downloading = null,
                error = if (stopAsked) null else "Could not download it (${e.message ?: "no connection"}). What has arrived is kept: try again on Wi-Fi.",
            )
        }
    }

    /** Stops a download; what has arrived is kept for a fortnight. */
    fun pauseDownload() {
        stopAsked = true
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 20)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun delete() {
        lock.withLock {
            releaseLocked()
            withContext(Dispatchers.IO) { dir.deleteRecursively() }
        }
        _state.value = _state.value.copy(installed = null)
    }

    /** Loads the model and sets the scene. False when it cannot run on this phone after all. */
    suspend fun begin(instructions: String, before: List<TalkLine>): Boolean = withContext(Dispatchers.Default) {
        lock.withLock { beginLocked(instructions, before) }
    }

    /**
     * The partner's answer to [said]; null when the model fails. After a stay in the background the model is gone:
     * then [before] sets the scene again, so the talk goes on as if nothing had happened.
     */
    suspend fun answer(said: String, instructions: String, before: List<TalkLine>): String? = withContext(Dispatchers.Default) {
        lock.withLock {
            if (conversation == null && !beginLocked(instructions, before)) return@withLock null
            generate(said) ?: run {
                closeConversation()
                if (!onGraphicsChip) return@run null
                // It loaded on the graphics chip but cannot answer there: from now on it works without.
                releaseLocked()
                doubt.createNewFile()
                if (beginLocked(instructions, before)) generate(said) else null
            }
        }
    }

    private suspend fun generate(said: String): String? = try {
        val text = StringBuilder()
        conversation!!.sendMessageStream(said).collect { if (it.finishReason == null) text.append(it.toString()) }
        if (onGraphicsChip) doubt.delete()
        text.toString()
    } catch (e: CancellationException) {
        closeConversation()
        throw e
    } catch (e: Exception) {
        null
    }

    /** The talk goes on without the model having the oldest lines in mind any more. */
    suspend fun forget() = lock.withLock { closeConversation() }

    private fun beginLocked(instructions: String, before: List<TalkLine>): Boolean {
        closeConversation()
        val e = engine ?: load() ?: return false
        val config = ConversationConfig(
            systemInstruction = Contents.of(instructions),
            // The model expects the other person to speak first.
            initialMessages = (if (before.firstOrNull()?.byLearner == false) listOf(TalkLine(true, "Ciao!")) + before else before)
                .map { if (it.byLearner) Message.user(it.text) else Message.model(it.text) },
            // At the model's usual temperature it makes words up; much lower and it repeats itself.
            samplerConfig = SamplerConfig(topK = 40, topP = 0.9, temperature = 0.4),
        )
        conversation = runCatching { e.createConversation(config) }.getOrNull()
        return conversation != null
    }

    private val doubt = File(app.filesDir, "partner-without-gpu")
    private var onGraphicsChip = false

    private fun load(): Engine? {
        val model = _state.value.installed ?: return null
        // The graphics chip is several times faster, but not every phone lets an app use it this way.
        // A phone where it once failed there, or took the whole app down with it, does without: [doubt] stays until it has answered.
        val backends = if (doubt.exists()) listOf(Backend.CPU()) else listOf(Backend.GPU(), Backend.CPU())
        for (backend in backends) {
            onGraphicsChip = backend is Backend.GPU
            if (onGraphicsChip) doubt.createNewFile()
            val e = Engine(EngineConfig(modelPath = file(model).absolutePath, backend = backend, maxNumTokens = CONTEXT_TOKENS, cacheDir = app.cacheDir.absolutePath))
            if (runCatching { e.initialize() }.isSuccess) {
                engine = e
                return e
            }
            runCatching { e.close() }
        }
        return null
    }

    /** Frees the memory (two gigabytes and more). Called when a talk ends or the app goes to the background. */
    suspend fun release() = lock.withLock { releaseLocked() }

    private fun closeConversation() {
        runCatching { conversation?.close() }
        conversation = null
    }

    private fun releaseLocked() {
        closeConversation()
        runCatching { engine?.close() }
        // Closed in good order: nothing went wrong on the graphics chip.
        if (engine != null && onGraphicsChip) doubt.delete()
        engine = null
    }

    private companion object {
        const val CONTEXT_TOKENS = 4096
        const val LEAST_MEMORY_BYTES = 5_200_000_000L
        const val FULL_MEMORY_BYTES = 10_500_000_000L
    }
}
