package com.gleaped.italianlearning.data.writing

import android.content.Context
import androidx.core.content.edit

/** The text of a writing task that is not finished yet, so a phone call or a closed app never costs an essay. */
class Drafts(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("drafts", Context.MODE_PRIVATE)

    fun read(exerciseId: String?): String = exerciseId?.let { prefs.getString(it, null) }.orEmpty()

    /** Keeps [text]; an empty one removes the draft. */
    fun keep(exerciseId: String?, text: String) {
        if (exerciseId == null) return
        prefs.edit { if (text.isBlank()) remove(exerciseId) else putString(exerciseId, text) }
    }

    /** Every draft, for a backup. */
    fun all(): Map<String, String> = prefs.all.mapNotNull { (id, text) -> (text as? String)?.let { id to it } }.toMap()

    /** Puts back what [all] saved, in place of what is here. */
    fun replaceAll(drafts: Map<String, String>) = prefs.edit {
        clear()
        drafts.forEach { (id, text) -> putString(id, text) }
    }
}
