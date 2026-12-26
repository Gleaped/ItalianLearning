package com.gleaped.italianlearning.domain.practice

/** Something to listen to, watch or hear read aloud outside the app. [link] is blank for a series, which is looked for by its title. */
data class RealSource(
    val id: String,
    val level: String,
    val kind: RealKind,
    val title: String,
    val link: String,
    val about: String,
    val ear: String,
    val how: String,
) {
    /** Where a tap leads: its own page, or a search that finds where it can be watched today. */
    val address: String
        get() = link.ifBlank { "https://www.google.com/search?q=" + "$title streaming".trim().replace(' ', '+') }
}

enum class RealKind(val code: String, val italian: String) {
    PODCAST("podcast", "Podcast"),
    VIDEO("video", "Video"),
    SERIES("serie", "Serie"),
    RADIO("radio", "Radio"),
    BOOK("libro", "Libro letto"),
    ;

    companion object {
        fun of(code: String): RealKind? = entries.firstOrNull { it.code == code }
    }
}

/** How much of it the learner followed, in their own judgement. */
enum class Followed(val italian: String, val english: String) {
    LITTLE("Quasi niente", "Almost nothing"),
    GIST("L'idea generale", "What it was about"),
    MOST("Gran parte", "Most of it"),
    ALL("Quasi tutto", "Nearly all of it"),
}

data class RealSession(val day: Long, val source: String, val minutes: Int, val followed: Followed)

/** A source opened at [since] (milliseconds), until the learner says how it went. */
data class RealOpen(val source: String, val since: Long) {
    fun encode(): String = "$source:$since"

    companion object {
        fun decode(text: String): RealOpen? {
            val since = text.substringAfter(':', "").toLongOrNull() ?: return null
            return RealOpen(text.substringBefore(':'), since)
        }
    }
}

/** All the [minutes] ever, and the last sessions, oldest first. */
data class RealLog(val minutes: Int = 0, val sessions: List<RealSession> = emptyList()) {
    fun plus(session: RealSession) = RealLog(minutes + session.minutes, (sessions + session).takeLast(KEPT))

    fun week(today: Long): Int = sessions.filter { it.day > today - 7 }.sumOf { it.minutes }

    fun encode(): String = (listOf("$minutes") + sessions.map { "${it.day};${it.source};${it.minutes};${it.followed.ordinal}" }).joinToString("|")

    companion object {
        const val KEPT = 200

        fun decode(text: String): RealLog {
            val parts = text.split('|')
            val sessions = parts.drop(1).mapNotNull { row ->
                val f = row.split(';').takeIf { it.size == 4 } ?: return@mapNotNull null
                RealSession(
                    f[0].toLongOrNull() ?: return@mapNotNull null,
                    f[1],
                    f[2].toIntOrNull() ?: return@mapNotNull null,
                    Followed.entries.getOrNull(f[3].toIntOrNull() ?: -1) ?: return@mapNotNull null,
                )
            }
            return RealLog(parts.first().toIntOrNull() ?: 0, sessions)
        }
    }
}

/**
 * "Italiano vero": the way from the app to Italian as Italians make it for one another. It suggests what the learner can
 * nearly follow, stays with one voice while it still teaches, and moves on as more is understood. Pure Kotlin.
 */
object RealItalian {
    /** A listening the learner did on something that is not in the list. */
    const val OTHER = "altro"
    val LEVELS = listOf("A1", "A2", "B1", "B2", "C1")
    const val SUGGESTED = 3

    /** How many of the last sessions say whether it is time for something harder. */
    private const val LOOK_BACK = 3
    private const val LONGEST = 180

    fun parse(text: String): List<RealSource> {
        val out = ArrayList<RealSource>()
        var head: List<String>? = null
        var about = ""
        var ear = ""
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val rest = line.drop(1).trim()
            when (line[0]) {
                '@' -> head = rest.split('|').map { it.trim() }
                '+' -> about = rest
                '!' -> ear = rest
                '>' -> {
                    val h = head?.takeIf { it.size == 5 } ?: continue
                    out += RealSource(h[0], h[1], RealKind.of(h[2]) ?: continue, h[3], h[4], about, ear, rest)
                }
            }
        }
        return out
    }

    /** The level to look for: the learner's own, one higher when the last things from the list were easy, one lower when they were lost. */
    fun aim(level: String, log: RealLog, all: List<RealSource>): String {
        val own = LEVELS.indexOf(level).coerceAtLeast(0)
        val byId = all.associateBy { it.id }
        val last = log.sessions.filter { it.source in byId }.takeLast(LOOK_BACK)
        if (last.size < 2) return LEVELS[own]
        // Judged against what was heard: easy at A2 says little about B2.
        val heard = last.map { LEVELS.indexOf(byId.getValue(it.source).level) }.average()
        val followed = last.map { it.followed.ordinal }.average()
        val step = when {
            followed >= 2.5 -> 1.0
            followed < 0.8 -> -1.0
            else -> 0.0
        }
        return LEVELS[Math.round(heard + step).toInt().coerceIn(own - 1, own + 1).coerceIn(LEVELS.indices)]
    }

    /** A few to choose from: first the one the learner is getting used to, then new ones at the right level, of different kinds. */
    fun suggest(all: List<RealSource>, level: String, log: RealLog): List<RealSource> {
        val aim = LEVELS.indexOf(aim(level, log, all))
        val last = log.sessions.lastOrNull { s -> all.any { it.id == s.source } }
        val going = last?.takeIf { it.followed == Followed.GIST || it.followed == Followed.MOST }?.let { s -> all.first { it.id == s.source } }
        val lastUse = log.sessions.withIndex().associate { (i, s) -> s.source to i }
        val lost = log.sessions.filter { it.followed == Followed.LITTLE }.map { it.source }.toSet()
        val rest = (all - listOfNotNull(going).toSet())
            .sortedWith(compareBy({ Math.abs(LEVELS.indexOf(it.level) - aim) }, { it.id == last?.source && it.id in lost }, { lastUse[it.id] ?: -1 }))
        val picked = ArrayList<RealSource>()
        going?.let { picked += it }
        for (s in rest) {
            if (picked.size == SUGGESTED) break
            if (picked.none { it.kind == s.kind }) picked += s
        }
        rest.filter { it !in picked }.take((SUGGESTED - picked.size).coerceAtLeast(0)).let { picked += it }
        return picked
    }

    /** What to do next time, from how it went. */
    fun advice(followed: Followed): String = when (followed) {
        Followed.LITTLE -> "It counts all the same. Next time switch on Italian subtitles or read the text first, or choose something easier."
        Followed.GIST -> "That is how it starts. Hear the same one again tomorrow: the second time you will catch much more."
        Followed.MOST -> "Just right: this is where the ear grows fastest. Stay with this voice for a while."
        Followed.ALL -> "Then it is time for something harder. Keep this one for tired evenings."
    }

    /** Minutes since something was opened, in fives: a first guess for the learner to correct. */
    fun guess(open: RealOpen, now: Long): Int {
        val minutes = ((now - open.since) / 60_000).coerceIn(0, LONGEST.toLong()).toInt()
        // Opened hours ago: the listening was some of that time, nobody knows how much.
        if (minutes == LONGEST) return 20
        return ((minutes + 2) / 5 * 5).coerceAtLeast(5)
    }

    fun hours(minutes: Int): String = if (minutes < 60) "$minutes min" else "${minutes / 60} h" + (minutes % 60).let { if (it == 0) "" else " $it min" }
}
