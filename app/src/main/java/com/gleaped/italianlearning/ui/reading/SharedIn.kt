package com.gleaped.italianlearning.ui.reading

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.ui.components.LocalWordLookup
import com.gleaped.italianlearning.ui.components.WordLookupRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Text, a voice message or a picture that came from another app, through Share or the menu of a selection, until a screen takes it. */
object SharedIn {
    data class Item(val text: String, val subject: String?, val audio: Uri? = null, val photo: Uri? = null) {
        /** A word or two to look up, not something to read. */
        val isWord: Boolean get() = audio == null && photo == null && subject == null && "://" !in text && text.trim().split(Regex("\\s+")).size <= 3
    }

    private val _waiting = MutableStateFlow<Item?>(null)
    val waiting: StateFlow<Item?> = _waiting.asStateFlow()

    /** Keeps what [intent] shares; false when it is an intent of another kind. */
    fun take(intent: Intent?): Boolean {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") != true) {
            val file = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            if (file != null) {
                _waiting.value = if (intent.type?.startsWith("image/") == true) Item("", null, photo = file) else Item("", null, audio = file)
                return true
            }
        }
        val text = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            else -> return false
        }
        if (!text.isNullOrBlank()) _waiting.value = Item(text.toString(), intent.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() })
        return true
    }

    /** Hands Dal mondo the address of a page, from inside the app. */
    fun offer(address: String, title: String) {
        _waiting.value = Item(address, title)
    }

    fun done(item: Item) {
        _waiting.compareAndSet(item, null)
    }
}

/** Looks up a single word that was shared, over whatever screen is open. */
@Composable
fun SharedWordLookup() {
    val item by SharedIn.waiting.collectAsStateWithLifecycle()
    val lookup = LocalWordLookup.current
    LaunchedEffect(item) {
        val word = item?.takeIf { it.isWord } ?: return@LaunchedEffect
        lookup?.invoke(WordLookupRequest(word.text.trim()))
        SharedIn.done(word)
    }
}
