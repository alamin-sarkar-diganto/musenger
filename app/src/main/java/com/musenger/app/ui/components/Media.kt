package com.musenger.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.musenger.app.Nav
import com.musenger.app.data.Photos
import com.musenger.app.model.Conversation

/** Returns a function that opens the system photo picker; onSaved gets the stored file path. */
@Composable
fun rememberPhotoPicker(onSaved: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val path = Photos.save(context, uri)
            if (path != null) onSaved(path) else Nav.snack("Could not read that photo")
        }
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
fun GroupAvatar(title: String, photo: String?, size: Dp, modifier: Modifier = Modifier) {
    val bitmap = photo?.let { Photos.load(it) }
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), title, modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else Letter(title, size, modifier)
}

@Composable
fun GroupAvatar(c: Conversation, size: Dp) = GroupAvatar(c.title, c.photo, size)
