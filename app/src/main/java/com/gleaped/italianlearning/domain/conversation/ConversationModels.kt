package com.gleaped.italianlearning.domain.conversation

import com.gleaped.italianlearning.content.ItEn
import kotlinx.serialization.Serializable

/**
 * A role-play that reacts to what the learner says. Written as JSON in assets/conversations,
 * one scenario per file (see docs/conversation-format.md). The level is any CEFR level from A1
 * to C1, so the same engine serves a first-day learner and an exam candidate.
 */
@Serializable
data class Scenario(
    val id: String,
    val title: String,
    val level: String = "",
    /** The beginner unit that teaches what this scene needs: the day's plan offers the scene once that unit is done. */
    val after: String = "",
    /** One English sentence that sets the scene. */
    val setting: String = "",
    /** What the learner is trying to achieve, in English. */
    val goal: String = "",
    /** The partner's name or role in Italian, shown above their lines. */
    val partner: String = "",
    /** "woman" when the partner is a woman (the woman's recorded voice speaks their lines), else the man's voice. */
    val partnerVoice: String = "man",
    val minutes: Int = 5,
    /** Words the learner may say that the partner remembers and repeats later: slot name to options. */
    val slots: Map<String, List<String>> = emptyMap(),
    /** The id of the state the conversation opens in. */
    val start: String,
    val states: List<ConvState>,
    /** How the partner opens when the two have talked before. They must ask for the same answer as the first state. */
    val again: List<String> = emptyList(),
    /** Questions the learner may ask at any moment, with the partner's answer; the pending question is then asked again. */
    val faq: List<Faq> = emptyList(),
    /** Useful phrases shown at the end. */
    val phrases: List<ItEn> = emptyList(),
    /** What goes differently when the scene is played again. */
    val twists: List<Twist> = emptyList(),
) {
    /** The twist for a learner who has played the scene [times] times: none the first time, then each in turn with the plain scene. */
    fun twistAt(times: Int): Twist? = if (times <= 0) null else twists.getOrNull((times - 1) % (twists.size + 1))

    /** The scene with [twist] in it. */
    fun with(twist: Twist?): Scenario {
        if (twist == null) return this
        val changed = twist.states.associateBy { it.id }
        val known = states.map { it.id }.toSet()
        val all = states.map { changed[it.id] ?: it } + twist.states.filter { it.id !in known }
        // The moments the twist leads around are gone.
        val reached = HashSet<String>()
        fun walk(id: String) {
            if (!reached.add(id)) return
            all.firstOrNull { it.id == id }?.let { s -> s.expect.forEach { walk(it.next) }; s.otherwise?.let(::walk) }
        }
        walk(start)
        return copy(states = all.filter { it.id in reached }, twists = emptyList())
    }
}

/** "The croissants are finished": moments that take the place of the scene's own, or are added to them. */
@Serializable
data class Twist(
    /** One English sentence that says so before the talk begins. */
    val setting: String,
    val states: List<ConvState>,
)

/** A question the learner may ask, and what the partner answers. */
@Serializable
data class Faq(val match: List<String>, val say: List<String>)

/** One moment of the conversation: what the partner says, and what the learner may answer. */
@Serializable
data class ConvState(
    val id: String,
    /** Variants of the partner's line; one is chosen each time. `{slot|default}` is filled from what the learner said. */
    val say: List<String>,
    val expect: List<Branch> = emptyList(),
    /** What the partner says when the answer was not understood. */
    val reprompt: List<String> = emptyList(),
    /** English help shown when the learner is stuck. */
    val hint: String? = null,
    /** A model answer in Italian, shown with the hint. */
    val model: String? = null,
    /** Where the conversation goes when the learner cannot answer after three tries, and after an [open] answer. */
    val otherwise: String? = null,
    /**
     * True when any real answer will do (an opinion, an experience): at least [minContent] words of
     * content in Italian are accepted even if no branch lists them. A shorter one is met once with [followUp].
     */
    val open: Boolean = false,
    val minContent: Int = 3,
    /** True when whatever is said is the answer: a name, a number, a town no list can hold. */
    val anything: Boolean = false,
    /** True when the partner has just invited questions: once one is answered, the scene goes on. */
    val invitesQuestions: Boolean = false,
    /** What the partner asks after a very short answer to an [open] question; empty = a general line. */
    val followUp: List<String> = emptyList(),
    /** True for the last moment: the partner says goodbye and the conversation ends. */
    val end: Boolean = false,
    /** True for the state that means the learner reached the goal of the scene. */
    val goal: Boolean = false,
)

/** One kind of answer the learner may give in a state. */
@Serializable
data class Branch(
    /** Words or short phrases that signal this answer; a phrase counts when all its words were heard, in any order. */
    val match: List<String>,
    val next: String,
    /** The partner's quick reaction before the next state's line. */
    val reply: List<String> = emptyList(),
    /** A slot of the scenario to fill from what the learner said. */
    val capture: String? = null,
)

/** A mistake spotted in what the learner said, with the usual way to say it. */
data class Correction(val id: String, val said: String, val better: String, val note: String)

/** What the engine gives back after a learner turn. */
data class Response(
    /** The partner's lines, in order. */
    val lines: List<String>,
    val kind: Kind,
    /** A gentle correction of something said, if any. */
    val corrections: List<Correction> = emptyList(),
    /** English help and a model answer, when the learner is stuck. */
    val hint: String? = null,
    val model: String? = null,
    val ended: Boolean = false,
    /** True when the partner should speak slowly, as after a request to repeat. */
    val slow: Boolean = false,
    /** The word the learner asked about, for [Kind.HOW_TO_SAY] (English) and [Kind.MEANING] (Italian). */
    val asked: String? = null,
) {
    enum class Kind {
        /** Understood: the conversation goes on. */
        MATCHED,

        /** Understood but very short: the partner asks for more. */
        FOLLOW_UP,

        /** The learner asked something and the partner answered. */
        ANSWERED,

        /** The learner asked for a repeat. */
        REPEAT,

        /** The learner asked for time, or said they do not know. */
        WAIT,

        /** The learner asked how to say [asked] in Italian. */
        HOW_TO_SAY,

        /** The learner asked what [asked] means. */
        MEANING,

        /** Not understood: the partner asks again. */
        REPAIR,

        /** Not understood three times: the partner moves on. */
        MOVED_ON,
    }
}

/** The result of one scene, for the debrief and the progress log. */
data class Debrief(
    /** The goal was reached by the learner's own answers: at least half of what was asked got an answer that fits. */
    val goalReached: Boolean,
    /** Questions answered at the first try. */
    val understood: Int,
    /** Questions that needed another try, help or were passed over. */
    val missed: Int,
    /** Answers beyond what the scene listens for: let through, not counted either way. */
    val uncounted: Int = 0,
    val corrections: List<Correction>,
    /** Model answers of the questions that needed help, to hear again. */
    val practise: List<String> = emptyList(),
    /** Answers to say once more: the ones with a slip first, then the ones that needed help. */
    val secondGoes: List<SecondGo> = emptyList(),
    /** One answer that fitted at the first try, without a slip: the longest. */
    val wellSaid: String? = null,
    val phrases: List<ItEn>,
)
