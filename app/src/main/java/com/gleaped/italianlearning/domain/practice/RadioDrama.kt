package com.gleaped.italianlearning.domain.practice

/**
 * "Radiodramma": two stories in episodes, only to be heard. Wanting to know how it goes on is what brings the ear back
 * the next day, and people one has met before are easier to follow. The episodes come in their order. Pure Kotlin.
 */
object RadioDrama {
    private const val FIRST = "La valigia sbagliata"
    private const val SECOND = "Il quadro che non c'era"

    /** Episodes of the first story; the rest are the second, with the same people. */
    const val FIRST_EPISODES = 12

    /** The story [episode] belongs to; when all are heard, the first. */
    fun title(all: List<TableTalk>, episode: TableTalk?): String = if (episode != null && number(all, episode) > FIRST_EPISODES) SECOND else FIRST

    /** What the ids of its episodes begin with. */
    const val ID = "radio-"

    /** The first episode not heard yet; null when the story is over. */
    fun next(all: List<TableTalk>, heard: Set<String>): TableTalk? = all.firstOrNull { it.id !in heard }

    /** The titles that may be shown: a later one would give the story away. */
    fun open(all: List<TableTalk>, heard: Set<String>): List<TableTalk> = all.filter { it.id in heard }

    fun number(all: List<TableTalk>, episode: TableTalk): Int = all.indexOf(episode) + 1
}
