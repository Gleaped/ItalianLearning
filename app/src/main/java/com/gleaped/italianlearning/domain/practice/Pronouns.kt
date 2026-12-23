package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.grading.AnswerNormalizer
import kotlin.random.Random

/** Which pronoun skill a round practises. */
enum class PronounLevel(val label: String, val description: String) {
    ONE("Un pronome", "lo, la, li, le, gli, ne: Marta lo dà a Paolo"),
    TWO("Due pronomi", "me lo, te la, glielo, ce li: Marta glielo dà"),
    PAST("Al passato", "With agreement: Marta gliel'ha data, li ha mandati"),
    VERB_END("Attaccati", "On the infinitive and the imperative: vuole darglielo, dammelo!"),
}

data class PronounItem(
    val prompt: String,
    /** What the learner replaces: "il libro, a Paolo". */
    val replace: String,
    val answers: List<String>,
    val why: String,
    /** Right as well, but not what the drill teaches: "Marta dà loro il libro". */
    val also: List<String> = emptyList(),
) {
    val model: String get() = answers.first()
}

/**
 * "Pronomi": sentences built from verbs that take a thing and a person (dare, mandare, spiegare,
 * dire…), to be rewritten with pronouns. Generated, so it never runs out, and every answer is
 * worked out by rule: combined forms, glie-, elision before ha, participle agreement, pronouns
 * on the infinitive and the doubled imperatives (dammelo, dimmelo).
 */
object PronounDrill {
    const val ROUND = 10

    private data class Verb(val inf: String, val third: String, val participle: String, val imperative: String, val objects: List<Obj>)
    private data class Obj(val phrase: String, val masc: Boolean, val plural: Boolean) {
        val pronoun get() = when { masc && !plural -> "lo"; !masc && !plural -> "la"; masc -> "li"; else -> "le" }
        fun agree(participle: String) = participle.dropLast(1) + when { masc && !plural -> "o"; !masc && !plural -> "a"; masc -> "i"; else -> "e" }
    }
    private data class Person(val phrase: String, val single: String, val combined: String, val imperative: Boolean)

    private val THINGS = listOf(
        Obj("il libro", true, false), Obj("la lettera", false, false), Obj("i biglietti", true, true), Obj("le foto", false, true),
        Obj("il pacco", true, false), Obj("la chiave", false, false), Obj("i documenti", true, true), Obj("le chiavi", false, true),
    )
    private val VERBS = listOf(
        Verb("dare", "dà", "dato", "da'", THINGS),
        Verb("mandare", "manda", "mandato", "manda", THINGS),
        Verb("prestare", "presta", "prestato", "presta", listOf(THINGS[0], THINGS[5], THINGS[2], THINGS[7])),
        Verb("portare", "porta", "portato", "porta", THINGS),
        Verb("mostrare", "mostra", "mostrato", "mostra", listOf(THINGS[0], THINGS[1], THINGS[3], THINGS[6])),
        Verb("restituire", "restituisce", "restituito", "restituisci", listOf(THINGS[0], THINGS[5], THINGS[2], THINGS[7])),
        Verb(
            "spiegare", "spiega", "spiegato", "spiega",
            listOf(Obj("il problema", true, false), Obj("la regola", false, false), Obj("gli esercizi", true, true), Obj("le istruzioni", false, true)),
        ),
        Verb(
            "dire", "dice", "detto", "di'",
            listOf(Obj("il segreto", true, false), Obj("la verità", false, false), Obj("i nomi", true, true), Obj("le novità", false, true)),
        ),
    )
    private val PEOPLE = listOf(
        Person("a me", "mi", "me", true),
        Person("a te", "ti", "te", false),
        Person("a noi", "ci", "ce", true),
        Person("a voi", "vi", "ve", false),
        Person("a Paolo", "gli", "glie", true),
        Person("a Giulia", "le", "glie", true),
        Person("ai ragazzi", "gli", "glie", true),
    )
    private val SUBJECTS = listOf("Marta", "Luca", "Il nonno", "La professoressa", "Mio fratello")
    private val NE_ITEMS = listOf(
        Triple("compra", "tre mele", "tre"), Triple("mangia", "due panini", "due"), Triple("beve", "un bicchiere d'acqua", "uno"),
        Triple("legge", "molti libri", "molti"), Triple("ha", "due sorelle", "due"), Triple("vuole", "un po' di pane", "un po'"),
    )

    fun round(level: PronounLevel, random: Random = Random.Default, size: Int = ROUND): List<PronounItem> {
        val seen = mutableSetOf<String>()
        val out = mutableListOf<PronounItem>()
        var tries = 0
        while (out.size < size && tries++ < size * 20) {
            val item = item(level, random)
            if (seen.add(item.prompt)) out += item
        }
        return out
    }

    fun item(level: PronounLevel, random: Random = Random.Default): PronounItem {
        val subject = SUBJECTS.random(random)
        val verb = VERBS.random(random)
        val obj = verb.objects.random(random)
        val person = PEOPLE.random(random)
        return when (level) {
            PronounLevel.ONE -> when (random.nextInt(5)) {
                0, 1 -> PronounItem(
                    "$subject ${verb.third} ${obj.phrase} ${person.phrase}.", obj.phrase,
                    listOf("$subject ${obj.pronoun} ${verb.third} ${person.phrase}."),
                    "${obj.phrase.cap()} → ${obj.pronoun}, before the verb.",
                )
                2, 3 -> PronounItem(
                    "$subject ${verb.third} ${obj.phrase} ${person.phrase}.", person.phrase,
                    listOf("$subject ${person.single} ${verb.third} ${obj.phrase}."),
                    "${person.phrase.cap()} → ${person.single}, before the verb." +
                        if (person.phrase == "ai ragazzi") " (Formal writing also has: ${verb.third} loro ${obj.phrase}.)" else "",
                    if (person.phrase == "ai ragazzi") listOf("$subject ${verb.third} loro ${obj.phrase}.") else emptyList(),
                )
                else -> {
                    val (v, phrase, amount) = NE_ITEMS.random(random)
                    PronounItem(
                        "$subject $v $phrase.", phrase,
                        listOfNotNull("$subject ne $v $amount.", if (amount == "uno") "$subject ne $v un ${phrase.split(' ')[1]}." else null),
                        "A quantity of something is ne, and the quantity stays: ne $v $amount.",
                    )
                }
            }
            PronounLevel.TWO -> {
                val cluster = cluster(person, obj)
                PronounItem(
                    "$subject ${verb.third} ${obj.phrase} ${person.phrase}.", "${obj.phrase}, ${person.phrase}",
                    listOf("$subject $cluster ${verb.third}."),
                    "${person.single} + ${obj.pronoun} → $cluster: the person comes first and its i becomes e" +
                        if (person.combined == "glie") "; gli and le both become glie-, joined in one word." else ".",
                )
            }
            PronounLevel.PAST -> {
                val agreed = obj.agree(verb.participle)
                val both = random.nextBoolean()
                val (main, alt) = if (both) {
                    val c = cluster(person, obj)
                    val elided = if (!obj.plural) c.dropLast(1) + "'ha" else null
                    Pair(elided ?: "$c ha", if (elided != null) "$c ha" else null)
                } else {
                    val elided = if (!obj.plural) "l'ha" else null
                    Pair(elided ?: "${obj.pronoun} ha", if (elided != null) "${obj.pronoun} ha" else null)
                }
                val tail = if (both) "" else " ${person.phrase}"
                val answers = listOfNotNull("$subject $main $agreed$tail.", alt?.let { "$subject $it $agreed$tail." })
                PronounItem(
                    "$subject ha ${verb.participle} ${obj.phrase} ${person.phrase}.",
                    if (both) "${obj.phrase}, ${person.phrase}" else obj.phrase,
                    answers,
                    "With lo, la, li, le before avere the participle agrees: $agreed." +
                        if (!obj.plural) " Lo and la usually elide before ha: l'ha." else "",
                )
            }
            PronounLevel.VERB_END -> if (random.nextBoolean()) {
                val stem = verb.inf.dropLast(1)
                val c = cluster(person, obj)
                val attached = stem + c.replace(" ", "")
                PronounItem(
                    "$subject vuole ${verb.inf} ${obj.phrase} ${person.phrase}.", "${obj.phrase}, ${person.phrase}",
                    listOf("$subject vuole $attached.", "$subject $c vuole ${verb.inf}."),
                    "Pronouns join the end of the infinitive, which drops its e: $attached. They can also go before vuole.",
                )
            } else {
                val p = PEOPLE.filter { it.imperative }.random(random)
                val c = cluster(p, obj).replace(" ", "")
                val imp = verb.imperative
                val joined = if (imp.endsWith("'")) {
                    val base = imp.dropLast(1)
                    // da' and di' double the consonant of the pronoun, except gli: dammelo, diccelo, daglielo.
                    if (c.startsWith("glie")) base + c else base + c.first() + c
                } else imp + c
                PronounItem(
                    "${imp.cap()} ${obj.phrase} ${p.phrase}!", "${obj.phrase}, ${p.phrase}",
                    listOf("${joined.cap()}!"),
                    if (imp.endsWith("'")) "Da' and di' double the pronoun's first consonant (except gli): ${joined}." else "The tu imperative takes the pronouns on the end, as one word: ${joined}.",
                )
            }
        }
    }

    private fun cluster(person: Person, obj: Obj): String =
        if (person.combined == "glie") "glie${obj.pronoun}" else "${person.combined} ${obj.pronoun}"

    private fun String.cap() = replaceFirstChar { it.uppercase() }

    /** Accents are not the point here (da / dà), so they are ignored; apostrophes still count (l'ha / lo ha). */
    private fun norm(s: String) = AnswerNormalizer.stripAccents(AnswerNormalizer.withoutPunctuation(s))

    /** Italian drops the subject freely, so "Glielo dà" counts as much as "Marta glielo dà". */
    private fun withoutSubject(s: String): String = SUBJECTS.firstOrNull { s.startsWith("$it ") }?.let { s.removePrefix("$it ") } ?: s

    fun check(input: String, item: PronounItem): Boolean {
        val typed = norm(input)
        return (item.answers + item.also).any { norm(it) == typed || norm(withoutSubject(it)) == typed }
    }
}
