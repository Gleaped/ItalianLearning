package com.gleaped.italianlearning.data.words

import android.content.Context
import android.util.Log
import com.gleaped.italianlearning.data.LearningRepository
import com.gleaped.italianlearning.data.dictionary.DictionaryAvailability
import com.gleaped.italianlearning.data.dictionary.DictionaryRepository
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.data.writing.WritingRepository
import com.gleaped.italianlearning.domain.backup.SideFile
import com.gleaped.italianlearning.domain.dictionary.DictionaryLookup
import com.gleaped.italianlearning.domain.dictionary.WordNormalizer
import com.gleaped.italianlearning.domain.phrases.PhraseUse
import com.gleaped.italianlearning.domain.phrases.Repertoire
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import com.gleaped.italianlearning.domain.srs.WordInSentence
import com.gleaped.italianlearning.domain.words.ActiveWords
import com.gleaped.italianlearning.domain.words.OwnSentence
import com.gleaped.italianlearning.domain.words.WordToUse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Which words come out in the learner's own Italian (see [ActiveWords]), kept in words.txt and in backups.
 * The first time, the texts saved so far are read, so that nobody starts from nothing.
 */
class WordUseRepository(
    context: Context,
    private val dictionary: DictionaryRepository,
    private val writing: WritingRepository,
    private val learning: LearningRepository,
) {
    private val file = File(context.applicationContext.filesDir, FILE)
    private val memory = DrillMemoryRepository.get(context)
    private val mutex = Mutex()
    private var loaded = false
    private val _uses = MutableStateFlow<Map<String, PhraseUse>>(emptyMap())

    /** Empty until [load] has run. */
    val uses: StateFlow<Map<String, PhraseUse>> = _uses.asStateFlow()

    /** Away from the screen's thread, so that nobody waits for a busy screen to let go of the lock. */
    private suspend fun <T> locked(block: suspend () -> T): T = withContext(Dispatchers.Default) { mutex.withLock { block() } }

    suspend fun load() = locked { ensureLoaded() }

    private suspend fun lookup(): DictionaryLookup? = (dictionary.availability() as? DictionaryAvailability.Ready)?.lookup

    private suspend fun ensureLoaded() {
        if (loaded) return
        val saved = withContext(Dispatchers.IO) { SideFile.read(file) }
        if (saved != null) {
            _uses.value = Repertoire.deserialize(saved)
            loaded = true
            return
        }
        // Without the dictionary there is nothing to read the texts with; the next time will do.
        val lookup = lookup() ?: return
        writing.load()
        val zone = ZoneId.systemDefault()
        val before = withContext(Dispatchers.IO) {
            writing.entries.value.sortedBy { it.savedAtMillis }.fold(emptyMap<String, PhraseUse>()) { uses, text ->
                val day = Instant.ofEpochMilli(text.savedAtMillis).atZone(zone).toLocalDate().toEpochDay()
                Repertoire.record(uses, lemmas(text.latest, lookup), day)
            }
        }
        _uses.value = before
        store(before)
        loaded = true
    }

    private fun lemmas(text: String, lookup: DictionaryLookup): Set<String> =
        runCatching { ActiveWords.lemmas(text) { lookup.readings(it) } }.onFailure { Log.w(TAG, "words not counted", it) }.getOrDefault(emptySet())

    private suspend fun store(uses: Map<String, PhraseUse>) = withContext(Dispatchers.IO) { SideFile.write(file, Repertoire.serialize(uses)) }

    /** Counts the words of [text], the learner's own, for today. Returns those never used before. */
    suspend fun record(text: String): List<String> = locked {
        val lookup = lookup() ?: return@locked emptyList()
        ensureLoaded()
        val words = withContext(Dispatchers.IO) { lemmas(text, lookup) }
        val before = _uses.value
        val next = Repertoire.record(before, words, LocalDate.now().toEpochDay())
        if (next != before) {
            _uses.value = next
            store(next)
        }
        words.filter { it !in before }
    }

    /** Known words to start using, for a learner at [level]; empty when there are too few for a round. */
    suspend fun toUse(level: String): List<WordToUse> {
        val lookup = lookup() ?: return emptyList()
        load()
        val today = LocalDate.now().toEpochDay()
        val tried = memory.states(MemoryDrill.OWN_SENTENCE)
        val deck = learning.deckWords()
        return withContext(Dispatchers.IO) {
            runCatching {
                // Every rank in one question: a deck holds thousands of words, and Oggi waits for the answer.
                val norms = deck.mapNotNull { card -> WordInSentence.headword(card.front)?.let(WordNormalizer::normalize) }.distinct()
                val ranks = lookup.bestRanks(norms)
                ActiveWords.toUse(
                    deck, _uses.value, level,
                    rankOf = { head -> ranks[WordNormalizer.normalize(head)] },
                    resting = { id -> tried[id]?.let { it.due > today } == true },
                )
            }.onFailure { Log.w(TAG, "no words to use", it) }.getOrDefault(emptyList())
        }.takeIf { it.size >= OwnSentence.MIN_WORDS }.orEmpty()
    }

    /** What a sentence of the learner's does with [word], and the sentence. */
    suspend fun check(answers: List<String>, word: WordToUse): Pair<String, OwnSentence.Fit> {
        val lookup = lookup()
        return withContext(Dispatchers.IO) { OwnSentence.check(answers, word) { w -> lookup?.readings(w).orEmpty() } }
    }

    /** The word of a card used in a round: it comes back in a few days, until it has been used on enough of them. */
    suspend fun tried(word: WordToUse, used: Boolean) {
        val today = LocalDate.now().toEpochDay()
        memory.record(MemoryDrill.OWN_SENTENCE, word.cardId, used, today)
        if (used) locked {
            ensureLoaded()
            val head = WordInSentence.headword(word.front) ?: return@locked
            // "Mi sono svegliato" was counted under svegliare already.
            if (WordInSentence.names(head).any { _uses.value[it]?.lastDay == today }) return@locked
            val next = Repertoire.record(_uses.value, listOf(head), today)
            _uses.value = next
            store(next)
        }
    }

    companion object {
        const val FILE = "words.txt"
        private const val TAG = "WordUse"
    }
}
