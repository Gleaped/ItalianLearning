package com.gleaped.italianlearning.data.dictionary

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import com.gleaped.italianlearning.domain.dictionary.DetailParser
import com.gleaped.italianlearning.domain.dictionary.DictionaryInstallPlan
import com.gleaped.italianlearning.domain.dictionary.DictionaryLookup
import com.gleaped.italianlearning.domain.dictionary.DictionarySql
import com.gleaped.italianlearning.domain.dictionary.DictionaryStore
import com.gleaped.italianlearning.domain.dictionary.FormMatch
import com.gleaped.italianlearning.domain.dictionary.InstallAction
import com.gleaped.italianlearning.domain.dictionary.LemmaDetail
import com.gleaped.italianlearning.domain.dictionary.LemmaRow
import com.gleaped.italianlearning.domain.dictionary.LookupGroup
import com.gleaped.italianlearning.domain.grading.AnswerDiff
import com.gleaped.italianlearning.domain.tutor.Correction
import com.gleaped.italianlearning.domain.tutor.MistakeExplainer
import com.gleaped.italianlearning.domain.dictionary.Spelling
import com.gleaped.italianlearning.domain.writing.MissingWord
import com.gleaped.italianlearning.domain.writing.MissingWords
import com.gleaped.italianlearning.domain.writing.SpokenGrammar
import com.gleaped.italianlearning.domain.writing.WritingChecker
import com.gleaped.italianlearning.domain.writing.WritingNote
import com.gleaped.italianlearning.domain.writing.WritingReport
import kotlinx.coroutines.Dispatchers
import com.gleaped.italianlearning.domain.srs.CoreWords
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream

sealed interface DictionaryAvailability {
    data class Ready(val lookup: DictionaryLookup, val meta: Map<String, String>) : DictionaryAvailability {
        val sources: String? get() = meta["sources"]?.takeIf { it.isNotBlank() }
    }
    /** The APK ships no dictionary.db. */
    data object NotInstalled : DictionaryAvailability
    /** The file is there but could not be copied or opened. */
    data object Broken : DictionaryAvailability
}

/**
 * The offline dictionary (assets/dictionary/dictionary.db).
 *
 * SQLite cannot open a file inside the APK, so on first use the database is copied to
 * no-backup storage (it is reproducible, so it stays out of backups). After an app update the
 * asset is copied to a temp file and swapped in only when its meta.version differs; see
 * [DictionaryInstallPlan]. The copy is opened read-only with android.database.sqlite (no Room).
 * Everything runs on [Dispatchers.IO].
 */
class DictionaryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    @Volatile private var availability: DictionaryAvailability? = null
    @Volatile private var triedAt = 0L

    /** Short meanings and sentences for the common words; without them the dictionary's own are shown. */
    private val coreWords: CoreWords by lazy {
        runCatching { CoreWords.parse(appContext.assets.open(CoreWords.ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }) }
            .onFailure { Log.w(TAG, "core words not readable", it) }
            .getOrDefault(CoreWords.NONE)
    }

    suspend fun availability(): DictionaryAvailability {
        availability?.let { known ->
            // A failure is usually a full phone. It is tried again now and then, not on every word: unpacking takes a while.
            if (known !is DictionaryAvailability.Broken || System.currentTimeMillis() - triedAt < RETRY_MILLIS) return known
            availability = null
        }
        return mutex.withLock {
            availability ?: withContext(Dispatchers.IO) { openOrInstall() }.also {
                triedAt = System.currentTimeMillis()
                availability = it
            }
        }
    }

    suspend fun search(query: String, maxGroups: Int = DictionaryLookup.MAX_GROUPS): List<LookupGroup> {
        val ready = availability() as? DictionaryAvailability.Ready ?: return emptyList()
        return withContext(Dispatchers.IO) {
            try {
                ready.lookup.search(query, maxGroups)
            } catch (e: SQLiteException) {
                Log.w(TAG, "lookup failed", e)
                emptyList()
            }
        }
    }

    /** Italian words for an English one. */
    suspend fun fromEnglish(query: String): List<LemmaRow> = withStore { it.fromEnglish(query) }

    /** The one slip worth naming in a spoken answer (see [SpokenGrammar.slip]); null without a dictionary. */
    suspend fun spokenSlip(guesses: List<String>, topics: Set<String>): SpokenGrammar.Slip? {
        val lookup = (availability() as? DictionaryAvailability.Ready)?.lookup ?: return null
        return withContext(Dispatchers.IO) {
            try {
                SpokenGrammar.slip(guesses, topics) { word -> lookup.readings(word) }
            } catch (e: SQLiteException) {
                Log.w(TAG, "spoken check failed", e)
                null
            }
        }
    }

    /** Grammar slips in what was said aloud (see [SpokenGrammar]); empty when the dictionary is not available. */
    suspend fun checkSpoken(answers: List<String>, already: List<String>): List<WritingNote> {
        val lookup = (availability() as? DictionaryAvailability.Ready)?.lookup ?: return emptyList()
        return withContext(Dispatchers.IO) {
            try {
                SpokenGrammar.notes(answers, already) { word -> lookup.readings(word) }
            } catch (e: SQLiteException) {
                Log.w(TAG, "spoken check failed", e)
                emptyList()
            }
        }
    }

    /** English words in [text] with the Italian for them (see [MissingWords]); empty when the dictionary is not available. */
    suspend fun missingWords(text: String): List<MissingWord> {
        val lookup = (availability() as? DictionaryAvailability.Ready)?.lookup ?: return emptyList()
        return withContext(Dispatchers.IO) {
            try {
                MissingWords.find(text, unknown = { lookup.spelling(it).kind == Spelling.UNKNOWN }, fromEnglish = { lookup.fromEnglish(it) })
            } catch (e: SQLiteException) {
                Log.w(TAG, "missing words failed", e)
                emptyList()
            }
        }
    }

    /**
     * Checks a written text (see [WritingChecker]). When the dictionary is not available the
     * report still has the pattern checks, but no spelling notes.
     */
    suspend fun checkWriting(text: String): WritingReport {
        val ready = availability() as? DictionaryAvailability.Ready
        return withContext(Dispatchers.IO) {
            try {
                val lookup = ready?.lookup
                WritingChecker.check(
                    text,
                    spelling = lookup?.let { l -> { word: String -> l.spelling(word) } },
                    readings = lookup?.let { l -> { word: String -> l.readings(word) } },
                )
            } catch (e: SQLiteException) {
                Log.w(TAG, "writing check failed", e)
                WritingChecker.check(text, spelling = null, readings = null)
            }
        }
    }

    /**
     * Why the learner's answer in [diff] was wrong (see [MistakeExplainer]). Without the dictionary
     * the rules that need no word knowledge still apply.
     */
    suspend fun explain(diff: AnswerDiff): List<Correction> {
        val ready = availability() as? DictionaryAvailability.Ready
        return withContext(Dispatchers.IO) {
            try {
                MistakeExplainer { word -> ready?.lookup?.readings(word).orEmpty() }.explain(diff)
            } catch (e: SQLiteException) {
                Log.w(TAG, "explaining failed", e)
                emptyList()
            }
        }
    }

    /** Content words after [afterRank], most frequent first; empty when the dictionary is not available. */
    suspend fun contentWordsAfter(afterRank: Int, limit: Int): List<LemmaRow> = withStore { it.contentWordsAfter(afterRank, limit) }

    /** The most frequent verbs with their forms, for the verb drill. */
    suspend fun verbs(maxRank: Int, limit: Int): List<LemmaRow> = withStore { it.verbsUpTo(maxRank, limit) }

    private suspend fun withStore(block: (DictionaryLookup) -> List<LemmaRow>): List<LemmaRow> {
        val ready = availability() as? DictionaryAvailability.Ready ?: return emptyList()
        return withContext(Dispatchers.IO) {
            try {
                block(ready.lookup)
            } catch (e: SQLiteException) {
                Log.w(TAG, "query failed", e)
                emptyList()
            }
        }
    }

    /** Best frequency rank for each normalised form in [norms] that the dictionary ranks; empty when it is not available. */
    suspend fun ranks(norms: Collection<String>): Map<String, Int> {
        val ready = availability() as? DictionaryAvailability.Ready ?: return emptyMap()
        return withContext(Dispatchers.IO) {
            try {
                ready.lookup.bestRanks(norms)
            } catch (e: SQLiteException) {
                Log.w(TAG, "rank lookup failed", e)
                emptyMap()
            }
        }
    }

    suspend fun entry(id: Long): LemmaRow? {
        val ready = availability() as? DictionaryAvailability.Ready ?: return null
        return withContext(Dispatchers.IO) {
            try {
                ready.lookup.entry(id)
            } catch (e: SQLiteException) {
                Log.w(TAG, "entry $id failed", e)
                null
            }
        }
    }

    /** Pronunciation, every sense, synonyms, etymology and examples of [id]; null when unavailable. */
    suspend fun detail(id: Long): LemmaDetail? {
        val ready = availability() as? DictionaryAvailability.Ready ?: return null
        return withContext(Dispatchers.IO) {
            try {
                ready.lookup.detail(id)
            } catch (e: SQLiteException) {
                Log.w(TAG, "detail $id failed", e)
                null
            }
        }
    }

    suspend fun phrasesWith(id: Long): List<LemmaRow> = withStore { it.phrasesWith(id) }

    /** The entry a word names (a synonym, a base verb); null when the dictionary does not have it. */
    suspend fun entryFor(word: String): LemmaRow? {
        val ready = availability() as? DictionaryAvailability.Ready ?: return null
        return withContext(Dispatchers.IO) {
            try {
                ready.lookup.entryFor(word)
            } catch (e: SQLiteException) {
                Log.w(TAG, "entryFor failed", e)
                null
            }
        }
    }

    // ------------------------------------------------------------ install

    private fun openOrInstall(): DictionaryAvailability {
        if (!assetExists()) return DictionaryAvailability.NotInstalled
        val dir = File(appContext.noBackupFilesDir, "dictionary").apply { mkdirs() }
        val target = File(dir, DB_NAME)
        val stampFile = File(dir, STAMP_NAME)
        return try {
            val installedVersion = if (target.isFile) readVersion(target) else null
            val stamp = apkStamp()
            val installedStamp = if (stampFile.isFile) stampFile.readText().trim() else null
            when (DictionaryInstallPlan.decide(installedVersion, installedStamp, stamp)) {
                InstallAction.USE_INSTALLED -> Unit
                InstallAction.COPY -> {
                    val tmp = copyAsset(dir)
                    if (readVersion(tmp) == null) {
                        tmp.delete()
                        return DictionaryAvailability.Broken
                    }
                    replace(tmp, target)
                    stampFile.writeText(stamp)
                }
                InstallAction.COPY_AND_COMPARE -> {
                    // The version file beside the asset spares unpacking ~170 MB on every app update.
                    if (assetVersionFile() == installedVersion && installedVersion != null) {
                        stampFile.writeText(stamp)
                        return openReady(target)
                    }
                    val tmp = copyAsset(dir)
                    val assetVersion = readVersion(tmp)
                    if (DictionaryInstallPlan.shouldReplace(installedVersion, assetVersion)) {
                        replace(tmp, target)
                    } else {
                        tmp.delete()
                    }
                    stampFile.writeText(stamp)
                }
            }
            openReady(target)
        } catch (e: IOException) {
            Log.w(TAG, "dictionary copy failed", e)
            DictionaryAvailability.Broken
        } catch (e: SQLiteException) {
            Log.w(TAG, "dictionary open failed", e)
            DictionaryAvailability.Broken
        }
    }

    private fun openReady(target: File): DictionaryAvailability {
        val db = SQLiteDatabase.openDatabase(
            target.path,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
        )
        val store = SqliteDictionaryStore(db, coreWords)
        return DictionaryAvailability.Ready(DictionaryLookup(store), store.meta())
    }

    /** The shipped database: gzipped since version 3 (the plain file is too large for the repository). */
    private fun assetName(): String? = try {
        val names = appContext.assets.list(ASSET_DIR).orEmpty()
        when {
            DB_GZ_NAME in names -> DB_GZ_NAME
            DB_NAME in names -> DB_NAME
            else -> null
        }
    } catch (_: IOException) {
        null
    }

    private fun assetExists(): Boolean = assetName() != null

    /** meta.version of the shipped database, from the one-line file beside it; null when absent. */
    private fun assetVersionFile(): String? = try {
        appContext.assets.open("$ASSET_DIR/$VERSION_NAME").bufferedReader().use { it.readLine()?.trim() }
    } catch (_: IOException) {
        null
    }

    /** Changes with every install or update of the APK. */
    /** Different after every update of the app. */
    fun apkStamp(): String {
        val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        return "${PackageInfoCompat.getLongVersionCode(info)}-${info.lastUpdateTime}"
    }

    private fun copyAsset(dir: File): File {
        val tmp = File(dir, "$DB_NAME.tmp")
        val name = assetName() ?: throw IOException("no dictionary asset")
        val raw = appContext.assets.open("$ASSET_DIR/$name")
        val input = if (name.endsWith(".gz")) GZIPInputStream(raw, 64 * 1024) else raw
        input.use { stream ->
            try {
                tmp.outputStream().use { output -> stream.copyTo(output, 64 * 1024) }
            } catch (e: IOException) {
                // Usually a full phone: a half-written copy must not take the last free space too.
                tmp.delete()
                throw e
            }
        }
        return tmp
    }

    private fun replace(tmp: File, target: File) {
        if (target.exists() && !target.delete()) throw IOException("cannot remove old dictionary")
        if (!tmp.renameTo(target)) throw IOException("cannot move dictionary into place")
    }

    /** meta.version of a database file, or null when it cannot be read. */
    private fun readVersion(file: File): String? = try {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
            .use { db ->
                db.rawQuery("SELECT value FROM meta WHERE key = 'version'", null).use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }
    } catch (e: SQLiteException) {
        Log.w(TAG, "cannot read dictionary version", e)
        null
    }

    private companion object {
        const val TAG = "DictionaryRepository"
        const val ASSET_DIR = "dictionary"
        const val DB_NAME = "dictionary.db"
        const val DB_GZ_NAME = "dictionary.db.gz"
        const val VERSION_NAME = "dictionary.version"
        const val STAMP_NAME = "installed.stamp"

        /** How long a failed installation is left alone before the next look-up tries again. */
        const val RETRY_MILLIS = 60_000L
    }
}

/** [DictionaryStore] over a read-only SQLiteDatabase, running the SQL in [DictionarySql]. */
private class SqliteDictionaryStore(private val db: SQLiteDatabase, private val coreWords: CoreWords) : DictionaryStore {

    override fun formsByNorm(norm: String, limit: Int): List<Pair<FormMatch, LemmaRow>> =
        db.rawQuery(DictionarySql.FORMS_BY_NORM, arrayOf(norm, limit.toString())).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val lemma = c.lemmaAt(DictionarySql.FORMS_LEMMA_OFFSET)
                    add(FormMatch(form = c.getString(0).orEmpty(), tags = c.getString(1).orEmpty(), lemmaId = lemma.id) to lemma)
                }
            }
        }

    override fun lemmasInRange(lower: String, upper: String, limit: Int): List<LemmaRow> =
        db.rawQuery(DictionarySql.LEMMAS_IN_RANGE, arrayOf(lower, upper, limit.toString())).use { c ->
            buildList { while (c.moveToNext()) add(c.lemmaAt(0)) }
        }

    override fun contentWordsAfter(afterRank: Int, limit: Int): List<LemmaRow> =
        db.rawQuery(DictionarySql.CONTENT_WORDS_AFTER, arrayOf(afterRank.toString(), limit.toString())).use { c ->
            buildList { while (c.moveToNext()) add(c.lemmaAt(0)) }
        }

    override fun verbsUpTo(maxRank: Int, limit: Int): List<LemmaRow> =
        db.rawQuery(DictionarySql.VERBS_UP_TO, arrayOf(maxRank.toString(), limit.toString())).use { c ->
            buildList { while (c.moveToNext()) add(c.lemmaAt(0)) }
        }

    override fun byMeaning(text: String, limit: Int): List<LemmaRow> {
        val literal = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        fun read(sql: String, vararg args: String): List<LemmaRow> = db.rawQuery(sql, args).use { c ->
            buildList { while (c.moveToNext()) add(c.lemmaAt(0)) }
        }
        val everyday = coreWords.meaning(text).take(MAX_EVERYDAY).flatMap { read(DictionarySql.LEMMA_BY_WORD, it.lemma, it.pos) }
        return everyday +
            read(DictionarySql.BY_MEANING, "%$literal%", limit.toString()) +
            read(DictionarySql.UNRANKED_BY_MEANING, text, "$literal ;%", "$literal,%", MAX_EVERYDAY.toString())
    }

    override fun ranks(norms: Collection<String>): Map<String, Int> = buildMap {
        norms.chunked(DictionarySql.RANKS_AT_ONCE).forEach { some ->
            db.rawQuery(DictionarySql.ranksOf(some.size), some.toTypedArray()).use { c ->
                while (c.moveToNext()) put(c.getString(0), c.getInt(1))
            }
        }
    }

    override fun lemma(id: Long): LemmaRow? =
        db.rawQuery(DictionarySql.LEMMA_BY_ID, arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.lemmaAt(0) else null
        }

    override fun detail(id: Long): LemmaDetail? =
        db.rawQuery(DictionarySql.DETAIL, arrayOf(id.toString())).use { c ->
            if (!c.moveToFirst()) {
                null
            } else {
                DetailParser.parse(c.str(0), c.str(1), c.str(2), c.str(3), c.str(4), c.str(5), c.str(6))
            }
        }

    override fun phrasesWith(id: Long, limit: Int): List<LemmaRow> =
        db.rawQuery(DictionarySql.PHRASES_WITH, arrayOf(id.toString(), limit.toString())).use { c ->
            buildList { while (c.moveToNext()) add(c.lemmaAt(0)) }
        }

    override fun meta(): Map<String, String> =
        db.rawQuery(DictionarySql.META, null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0).orEmpty(), c.getString(1).orEmpty()) }
        }

    private fun Cursor.str(i: Int): String? = if (isNull(i)) null else getString(i)

    /** Reads the lemma columns (in DictionarySql order) starting at column [o]. */
    private fun Cursor.lemmaAt(o: Int) = LemmaRow(
        id = getLong(o),
        lemma = str(o + 1).orEmpty(),
        pos = str(o + 2).orEmpty(),
        gender = str(o + 3),
        glossEn = str(o + 4).orEmpty(),
        glossIt = str(o + 5),
        exampleIt = str(o + 6),
        exampleEn = str(o + 7),
        freqRank = if (isNull(o + 8)) null else getInt(o + 8),
        notes = str(o + 9),
        formsJson = str(o + 10) ?: "{}",
        core = coreWords.find(str(o + 1).orEmpty(), str(o + 2).orEmpty()),
    )

    private companion object {
        const val MAX_EVERYDAY = 40
    }
}
