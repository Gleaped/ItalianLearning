package com.gleaped.italianlearning.ui.reading

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.reading.OutsideRepository
import com.gleaped.italianlearning.domain.reading.OutsideText
import com.gleaped.italianlearning.domain.reading.OutsideTexts
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.lesson.CheckButton
import com.gleaped.italianlearning.ui.practice.DrillScaffold
import com.gleaped.italianlearning.vision.PhotoText
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * "Che c'è scritto?": a photo of a sign, a menu, a letter or a screenshot becomes text to look up, hear and keep.
 * The reading happens on the phone ([PhotoText]); the photo is not kept.
 */
@Composable
fun WrittenScreen(onBack: () -> Unit, onKept: () -> Unit) {
    val context = LocalContext.current
    val tts = LocalAppContainer.current.tts
    val scope = rememberCoroutineScope()
    val repo = remember { OutsideRepository.get(context) }
    var written by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var reading by remember { mutableStateOf<Job?>(null) }
    val shared by SharedIn.waiting.collectAsStateWithLifecycle()

    DisposableEffect(Unit) { onDispose { tts.stop() } }

    fun read(uri: Uri) {
        reading?.cancel()
        tts.stop()
        problem = null
        written = ""
        photo = null
        val job = scope.launch {
            val picture = PhotoText.load(context, uri)
            // The camera's own copy has done its work.
            shotFile(context).delete()
            photo = picture
            if (picture == null) {
                problem = "That picture could not be opened."
                return@launch
            }
            val text = PhotoText.read(context, picture)
            when {
                text == null -> problem = "This phone could not read the picture. Its own camera may do it: copy the words there and paste them in Dal mondo."
                text.isBlank() -> problem = "No writing was found. Go closer, hold the phone still, and mind the light."
                else -> written = text
            }
        }
        reading = job
        job.invokeOnCompletion { if (reading === job) reading = null }
    }

    LaunchedEffect(shared) {
        val item = shared ?: return@LaunchedEffect
        val picture = item.photo ?: return@LaunchedEffect
        SharedIn.done(item)
        read(picture)
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken -> if (taken) read(Uri.fromFile(shotFile(context))) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) read(uri) }

    DrillScaffold("Che c'è scritto?", onBack = { tts.stop(); onBack() }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val busy = reading != null
            if (written.isBlank() && !busy) {
                Text("Un cartello, un menù, una lettera", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Take a photo of anything written in Italian and read it here, with the words you don't know in colour. " +
                        "A screenshot works too: tap Share on it and choose this app. The photo is read on your phone and is not kept.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            photo?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = "Your photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = if (written.isBlank()) 320.dp else 200.dp),
                )
            }
            if (busy) {
                Text("Sto leggendo…", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

            if (written.isNotBlank()) {
                val reckoning = rememberReckoning(written)
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) { PlainText(written, reckoning?.known) }
                }
                LookupHint()
                WorthWords(reckoning?.worth.orEmpty(), written, "Words worth knowing")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { tts.speak(written) }, modifier = Modifier.weight(1f)) { Text("Ascolta") }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val item = OutsideText(UUID.randomUUID().toString(), OutsideTexts.titleOf(written), written, "", System.currentTimeMillis())
                                if (repo.save(item)) {
                                    written = ""
                                    photo = null
                                    onKept()
                                } else {
                                    problem = "This could not be saved. Free some space on the phone and try again."
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Keep it") }
                }
            }
            OutlinedButton(
                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Choose a picture") }
            CheckButton(
                enabled = !busy,
                onClick = {
                    try {
                        val file = shotFile(context)
                        file.parentFile?.mkdirs()
                        camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.photos", file))
                    } catch (_: ActivityNotFoundException) {
                        problem = "This phone has no camera app that can be asked for a photo."
                    }
                },
                label = if (written.isBlank()) "Scatta una foto" else "Un'altra foto",
            )
        }
    }
}

/** Where the camera app puts the photo: one place, so that the next takes the room of the last. */
private fun shotFile(context: Context) = File(context.cacheDir, "photos/shot.jpg")
