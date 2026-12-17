package com.gleaped.italianlearning.data.phrases

import android.content.Context
import com.gleaped.italianlearning.domain.phrases.Phrase
import com.gleaped.italianlearning.domain.phrases.PhraseUse
import com.gleaped.italianlearning.domain.phrases.Repertoire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/** What a piece of the learner's Italian showed: every bank phrase in it, and which of them were firsts. */
data class PhraseCatch(val found: List<Phrase>, val firsts: List<Phrase>)

/**
 * The phrase bank (assets/phrases/repertoire.json) and the learner's use of it, kept in
 * phrases.txt in private storage.
 */
class PhraseRepository(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "phrases.txt")
    private val mutex = Mutex()
    private var bank: List<Phrase>? = null
    private var loaded = false
    private val _uses = MutableStateFlow<Map<String, PhraseUse>>(emptyMap())
    val uses: StateFlow<Map<String, PhraseUse>> = _uses.asStateFlow()

    suspend fun bank(): List<Phrase> = mutex.withLock { loadBank() }

    private suspend fun loadBank(): List<Phrase> = bank ?: withContext(Dispatchers.IO) {
        runCatching {
            Repertoire.parse(appContext.assets.open(PATH).bufferedReader(Charsets.UTF_8).use { it.readText() })
        }.getOrDefault(emptyList())
    }.also { bank = it }

    suspend fun load() = mutex.withLock { ensureLoaded() }

    private suspend fun ensureLoaded() {
        if (loaded) return
        _uses.value = withContext(Dispatchers.IO) {
            Repertoire.deserialize(runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull())
        }
        loaded = true
    }

    /** Finds the bank phrases in [text] (the learner's own words) and counts them for today. */
    suspend fun record(text: String): PhraseCatch = mutex.withLock {
        ensureLoaded()
        val all = loadBank()
        val ids = Repertoire.found(text, all)
        if (ids.isEmpty()) return@withLock PhraseCatch(emptyList(), emptyList())
        val before = _uses.value
        val next = Repertoire.record(before, ids, LocalDate.now().toEpochDay())
        val firsts = Repertoire.newToday(before, ids).toSet()
        _uses.value = next
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(Repertoire.serialize(next))
                if (!tmp.renameTo(file)) {
                    file.writeText(Repertoire.serialize(next))
                    tmp.delete()
                }
            }
        }
        val byId = all.associateBy { it.id }
        PhraseCatch(ids.mapNotNull { byId[it] }, ids.filter { it in firsts }.mapNotNull { byId[it] })
    }

    private companion object {
        const val PATH = "phrases/repertoire.json"
    }
}
