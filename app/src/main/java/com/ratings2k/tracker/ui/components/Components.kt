package com.ratings2k.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.data.Era
import com.ratings2k.tracker.ui.theme.Palette
import com.ratings2k.tracker.ui.theme.changeColor
import com.ratings2k.tracker.ui.theme.tierBrush

/** Rating in a tier-colored tile (90+ purple-gold, 80s green, 70s blue, below gray). */
@Composable
fun RatingBadge(rating: Int, size: Dp = 40.dp, fontSize: TextUnit = 17.sp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(tierBrush(rating)),
        contentAlignment = Alignment.Center,
    ) {
        Text("$rating", color = Color.White, fontWeight = FontWeight.Black, fontSize = fontSize)
    }
}

/** "+2" green, "-1" red, "0" gray. Numbers are wrapped in LTR marks so the sign stays left. */
@Composable
fun ChangeText(change: Int, fontSize: TextUnit = 14.sp, showZero: Boolean = true) {
    if (change == 0 && !showZero) return
    val txt = when {
        change > 0 -> "+$change"
        change < 0 -> "$change"
        else -> "0"
    }
    Text("\u200E$txt", color = changeColor(change), fontWeight = FontWeight.Black, fontSize = fontSize)
}

@Composable
fun EraTag(era: Era) {
    val color = when (era) {
        Era.CURRENT -> Palette.Accent
        Era.CLASSIC -> Palette.Gold
        Era.ALLTIME -> Palette.Purple
    }
    Text(
        era.label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.border(1.dp, color, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
fun StatusTag(official: Boolean) {
    val color = if (official) Palette.Green else Palette.Gold
    Text(
        if (official) "רשמי" else "צפוי", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** old -> new, the arrow mirrors automatically in RTL. */
@Composable
fun RatingTransition(old: Int, new: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$old", color = Palette.TextDim, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Palette.TextDim, modifier = Modifier.size(14.dp))
        RatingBadge(new, size = 32.dp, fontSize = 14.sp)
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Palette.Surface)
            .border(1.dp, Palette.Outline, RoundedCornerShape(18.dp)).padding(16.dp),
    ) { content() }
}

@Composable
fun EmptyState(title: String, subtitle: String? = null) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.CloudOff, null, tint = Palette.TextDim, modifier = Modifier.size(48.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp))
        if (subtitle != null) Text(subtitle, color = Palette.TextDim, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp))
    }
}
