package com.gleaped.italianlearning.ui.lesson

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import com.gleaped.italianlearning.R
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.grading.SpokenAnswer
import com.gleaped.italianlearning.speech.SpeechCapture
import com.gleaped.italianlearning.domain.grading.Freedom
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The learner's choice to answer typed exercises aloud. It lasts while the app is open, so once
 * chosen the microphone is ready on every exercise that takes it.
 */
object SpeakAnswers {
    var preferred by mutableStateOf(false)
}

/**
 * "Say it instead": a microphone under the answer field of a typed exercise. What is heard is
 * turned into an answer ([SpokenAnswer.pick]), put in the field and checked like typing.
 */
@Composable
fun SayInstead(answered: Boolean, accepted: List<String>, allowSlip: Boolean = false, freedom: Freedom = Freedom.NONE, onHeard: (String) -> Unit) {
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    if (answered || settings?.speechNow() != true) return
    var unavailable by remember { mutableStateOf(false) }
    if (unavailable) return
    val scope = rememberCoroutineScope()
    val onAnswer by rememberUpdatedState(onHeard)
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (SpeakAnswers.preferred) {
            SpeechCapture(
                enabled = true,
                onResult = { heard ->
                    scope.launch { withContext(Dispatchers.Default) { SpokenAnswer.pick(heard, accepted, allowSlip, freedom) }?.let { onAnswer(it) } }
                },
                onUnavailable = { unavailable = true },
            )
            TextButton(onClick = { SpeakAnswers.preferred = false }) { Text("Type instead") }
        } else {
            TextButton(onClick = { SpeakAnswers.preferred = true }) {
                Icon(painterResource(R.drawable.ic_mic), contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
                Text("Say it instead")
            }
        }
    }
}
