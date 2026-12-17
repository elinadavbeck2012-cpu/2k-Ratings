package com.ratings2k.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.data.SyncState
import com.ratings2k.tracker.ui.components.SectionCard
import com.ratings2k.tracker.ui.theme.Palette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackBar(title: String, subtitle: String? = null, onBack: () -> Unit) {
    TopAppBar(
        title = {
            Column {
                Text(title, fontWeight = FontWeight.Black, fontSize = 19.sp)
                if (subtitle != null) Text(subtitle, color = Palette.TextDim, fontSize = 12.sp)
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "חזרה") }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Background),
    )
}

@Composable
fun ScreenTitle(title: String, kicker: String = "NBA 2K27") {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(kicker, color = Palette.Accent, fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 2.sp)
        Text(title, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
fun SyncBanner(state: SyncState, hasData: Boolean) {
    val msg = when (state) {
        SyncState.NOT_CONFIGURED -> "הנתונים עדיין לא פורסמו. אחרי הריצה הראשונה של איסוף הנתונים ב-GitHub הם יופיעו כאן."
        SyncState.OFFLINE -> if (hasData) "אין חיבור לאינטרנט. מוצגים הנתונים השמורים." else "אין חיבור לאינטרנט."
        SyncState.ERROR -> if (hasData) "הרענון נכשל. מוצגים הנתונים השמורים." else "טעינת הנתונים נכשלה. נסו שוב."
        else -> return
    }
    SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("⚠", color = Palette.Gold, fontSize = 18.sp)
            Text(msg, color = Palette.TextDim, fontSize = 13.sp)
        }
    }
}
