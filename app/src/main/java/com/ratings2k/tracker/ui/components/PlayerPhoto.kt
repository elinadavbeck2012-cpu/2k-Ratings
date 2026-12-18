package com.ratings2k.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ratings2k.tracker.ui.theme.Palette

/** player id -> photo URL, provided once at the top of the app. */
val LocalPhotos = staticCompositionLocalOf<Map<String, String>> { emptyMap() }

/** Round player photo (ESPN); the player's initials when there is no photo or it fails to load. */
@Composable
fun PlayerPhoto(id: String, name: String, size: Dp = 42.dp, modifier: Modifier = Modifier) {
    val full = LocalPhotos.current[id]
    var failed by remember(full) { mutableStateOf(false) }
    // lists use ESPN's resized copy (about 12 KB instead of 185 KB)
    val url = if (full != null && size < 80.dp)
        full.replace("https://a.espncdn.com/i/", "https://a.espncdn.com/combiner/i?img=/i/") + "&w=120&h=88"
    else full
    Box(
        modifier.size(size).clip(CircleShape).background(Palette.SurfaceHigh).border(1.dp, Palette.Outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (url == null || failed) {
            val initials = name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }
            Text(initials, color = Palette.TextDim, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.32f).sp)
        } else {
            AsyncImage(
                model = url, contentDescription = null, contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter, modifier = Modifier.size(size),
                onError = { failed = true },
            )
        }
    }
}
