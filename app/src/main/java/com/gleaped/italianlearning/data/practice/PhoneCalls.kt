package com.gleaped.italianlearning.data.practice

import android.content.Context
import com.gleaped.italianlearning.domain.conversation.CallEngine
import com.gleaped.italianlearning.domain.conversation.PhoneCall
import com.gleaped.italianlearning.domain.practice.DrillMemory
import com.gleaped.italianlearning.domain.practice.MemoryDrill
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The calls of "Pronto?", for the screen and for a call by surprise. */
class PhoneCalls(private val context: Context, private val level: suspend () -> String) {
    private var calls: List<PhoneCall>? = null

    suspend fun all(): List<PhoneCall> = calls ?: withContext(Dispatchers.IO) {
        runCatching { CallEngine.parse(context.assets.open("practice/calls.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }) }.getOrDefault(emptyList())
    }.also { calls = it }

    /** Who rings next: near the learner's level, somebody not heard yet or due again. Never [not]. */
    suspend fun next(not: PhoneCall? = null): PhoneCall? {
        val memory = DrillMemoryRepository.get(context)
        memory.load()
        return CallEngine.pick(all().filter { it.id != not?.id }, level(), DrillMemory.of(MemoryDrill.CALLS, memory.all.value), LocalDate.now().toEpochDay())
    }
}
