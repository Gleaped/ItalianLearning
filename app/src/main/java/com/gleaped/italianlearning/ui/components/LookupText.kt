package com.gleaped.italianlearning.ui.components

import com.gleaped.italianlearning.domain.speech.TextLanguage
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.gleaped.italianlearning.domain.dictionary.WordNormalizer

/** The words worth offering by name: the first few of four letters or more. */
private fun lookupWords(text: String): List<String> =
    Regex("\\p{L}{4,}").findAll(text).map { it.value }.distinctBy { it.lowercase() }.take(8).toList()

/**
 * Long-press word lookup, provided once around every screen (WordLookupHost). When null,
 * [LookupText] is a plain Text.
 */
val LocalWordLookup = staticCompositionLocalOf<((WordLookupRequest) -> Unit)?> { null }

/** A long-pressed word and the sentence it stood in, if there was one worth keeping. */
data class WordLookupRequest(val word: String, val sentence: String? = null)

@Composable
fun LookupText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null,
    textAlign: TextAlign? = null,
) = LookupText(AnnotatedString(text), modifier, style, color, fontWeight, fontStyle, textAlign)

/** [text] marked as Italian where it is, so that a screen reader says it with an Italian voice; anything else is left as it was. */
fun inItalian(text: AnnotatedString): AnnotatedString =
    if (!TextLanguage.isItalian(text.text)) text else buildAnnotatedString {
        withStyle(SpanStyle(localeList = LocaleList("it"))) { append(text) }
    }

fun inItalian(text: String): AnnotatedString = inItalian(AnnotatedString(text))

/**
 * Text whose words can be looked up with a long press (when [LocalWordLookup] is provided).
 * Taps and scrolls pass through untouched: the gesture only consumes events once a long
 * press has been recognised, so parents (cards, scrolling columns) behave as before.
 */
@Composable
fun LookupText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null,
    textAlign: TextAlign? = null,
) {
    val onLookup = LocalWordLookup.current
    val marked = remember(text) { inItalian(text) }
    if (onLookup == null) {
        Text(marked, modifier = modifier, color = color, fontWeight = fontWeight, fontStyle = fontStyle, textAlign = textAlign, style = style)
        return
    }
    val currentLookup by rememberUpdatedState(onLookup)
    val haptics = LocalHapticFeedback.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = marked,
        color = color,
        fontWeight = fontWeight,
        fontStyle = fontStyle,
        textAlign = textAlign,
        style = style,
        onTextLayout = { layout = it },
        modifier = modifier.semantics {
            // A long press on one word is out of reach with TalkBack: offer the longer words by name.
            customActions = lookupWords(text.text).map { word ->
                CustomAccessibilityAction("Look up $word") {
                    currentLookup(WordLookupRequest(word, null))
                    true
                }
            }
        }.pointerInput(text) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                val result = layout ?: return@awaitEachGesture
                val offset = result.getOffsetForPosition(press.position)
                val word = WordNormalizer.wordAt(text.text, offset) ?: return@awaitEachGesture
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                currentLookup(WordLookupRequest(word, WordNormalizer.sentenceAt(text.text, offset)))
                // Swallow the rest of this press so a parent click does not also fire.
                press.consume()
                do {
                    val event = awaitPointerEvent()
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        },
    )
}
