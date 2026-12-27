package com.gleaped.italianlearning.ui.practice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.practice.DrillMemoryRepository
import com.gleaped.italianlearning.data.traps.TrapRepository
import com.gleaped.italianlearning.domain.practice.DailyDrill
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import java.time.LocalDate

/** The Palestra drill that keeps each remembered drill's items; null for one that is not among the day's short drills. */
val MemoryDrill.daily: DailyDrill?
    get() = when (this) {
        MemoryDrill.PREPOSITIONS -> DailyDrill.PREPOSITIONS
        MemoryDrill.CONNECTORS -> DailyDrill.CONNECTORS
        MemoryDrill.COLLOCATIONS -> DailyDrill.COLLOCATIONS
        MemoryDrill.FAMILIES -> DailyDrill.FAMILIES
        MemoryDrill.FORMAL -> DailyDrill.FORMAL
        MemoryDrill.VERBS -> DailyDrill.VERBS
        MemoryDrill.REACTIONS, MemoryDrill.PEOPLE, MemoryDrill.DESCRIBE, MemoryDrill.MOVES, MemoryDrill.INTERPRET, MemoryDrill.OPINIONS, MemoryDrill.CALLS, MemoryDrill.COMPANY, MemoryDrill.MESSAGES, MemoryDrill.RAPID, MemoryDrill.TABLE, MemoryDrill.DRAMA, MemoryDrill.NOTES, MemoryDrill.OWN_SENTENCE -> null
        MemoryDrill.LIVE -> DailyDrill.LIVE
        MemoryDrill.SMALL -> DailyDrill.SMALL
        MemoryDrill.SPOKEN -> DailyDrill.SPOKEN
        MemoryDrill.SIGNS -> DailyDrill.SIGNS
    }

/**
 * How many items each Palestra drill has due again today: the remembered drills plus Trappole,
 * which keeps its own memory. Recomputed whenever an answer is recorded.
 */
@Composable
fun rememberDrillRevisits(): Map<DailyDrill, Int> = rememberDrillRevisitsWhenRead().orEmpty()

/** The same, but null until what the drills remember has been read. */
@Composable
fun rememberDrillRevisitsWhenRead(): Map<DailyDrill, Int>? {
    val context = LocalContext.current
    val memory = remember { DrillMemoryRepository.get(context) }
    val trapMemory = remember { TrapRepository.get(context) }
    val all by memory.all.collectAsStateWithLifecycle()
    var trapsDue by remember { mutableStateOf<Int?>(null) }
    val today = remember { LocalDate.now().toEpochDay() }
    LaunchedEffect(Unit) {
        memory.load()
        trapsDue = trapMemory.states().values.count { it.due <= today }
    }
    val traps = trapsDue ?: return null
    return buildMap {
        MemoryDrill.entries.forEach { d ->
            val daily = d.daily ?: return@forEach
            val due = DrillMemory.dueCount(DrillMemory.of(d, all), today)
            if (due > 0) put(daily, due)
        }
        if (traps > 0) put(DailyDrill.TRAPS, traps)
    }
}
