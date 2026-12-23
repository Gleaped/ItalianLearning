package com.gleaped.italianlearning.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.RectangleShape
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A picture to describe, as in the photo task of the oral exam. The written description stays folded, because it
 * hands over the words the learner should be looking for; TalkBack reads it, and it opens by itself if the picture is missing.
 */
@Composable
fun SceneImage(name: String, description: String, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    var missing by rememberSaveable(name) { mutableStateOf(false) }
    var open by rememberSaveable(name) { mutableStateOf(false) }
    val picture by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            runCatching { assets.open("scenes/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }
        missing = value == null
    }
    Column(modifier.fillMaxWidth()) {
        val frame = Modifier.fillMaxWidth().aspectRatio(1.5f).clip(MaterialTheme.shapes.medium)
        picture?.let { Image(it, contentDescription = description, modifier = frame, contentScale = ContentScale.Crop) }
            ?: if (!missing) Column(frame) {} else Unit
        if (description.isNotBlank()) {
            if (open || missing) {
                LookupText(description, style = MaterialTheme.typography.bodyMedium)
            } else {
                TextButton(onClick = { open = true }, shape = RectangleShape, contentPadding = PaddingValues(0.dp)) { Text("Read a description instead") }
            }
        }
    }
}
