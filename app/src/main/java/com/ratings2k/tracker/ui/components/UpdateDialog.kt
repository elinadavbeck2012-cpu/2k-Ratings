package com.ratings2k.tracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ratings2k.tracker.ui.MainViewModel
import com.ratings2k.tracker.ui.theme.Palette

/** "New app version" prompt: downloads inside the app, then Android asks to confirm the install. */
@Composable
fun UpdateDialog(vm: MainViewModel) {
    val release by vm.appUpdate.collectAsState()
    val progress by vm.updateProgress.collectAsState()
    val msg by vm.updateMessage.collectAsState()
    val r = release ?: return
    AlertDialog(
        onDismissRequest = { if (progress == null) vm.dismissUpdate() },
        containerColor = Palette.Surface,
        title = { Text("גרסה חדשה של האפליקציה", fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("גרסה \u2066${r.versionName}\u2069 זמינה. העדכון לוקח כמה שניות, וכל הנתונים וההגדרות נשמרים.")
                if (progress != null) {
                    LinearProgressIndicator(progress = { progress ?: 0f }, modifier = Modifier.fillMaxWidth(),
                        color = Palette.Accent, trackColor = Palette.Outline)
                    Text("מוריד... ${((progress ?: 0f) * 100).toInt()}%", color = Palette.TextDim)
                } else {
                    Text("אחרי ההורדה אנדרואיד ישאל אם לעדכן. לחצו \"עדכון\".", color = Palette.TextDim)
                }
                msg?.let { Text(it, color = Palette.Gold) }
            }
        },
        confirmButton = {
            Button(onClick = { vm.installUpdate() }, enabled = progress == null,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent)) { Text("עדכון עכשיו") }
        },
        dismissButton = {
            if (progress == null) TextButton(onClick = { vm.dismissUpdate() }) { Text("אחר כך", color = Palette.TextDim) }
        },
    )
}
