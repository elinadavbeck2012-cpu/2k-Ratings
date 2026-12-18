package com.ratings2k.tracker.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.BuildConfig
import com.ratings2k.tracker.data.SyncState
import com.ratings2k.tracker.ui.MainViewModel
import com.ratings2k.tracker.ui.components.SectionCard
import com.ratings2k.tracker.ui.theme.Palette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val enabled by vm.notificationsEnabled.collectAsState()
    val meta by vm.meta.collectAsState()
    val sync by vm.syncState.collectAsState()
    val ctx = LocalContext.current
    val lastSync = meta["lastSync"]?.toLongOrNull()?.let {
        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(it))
    } ?: "עוד לא"

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("הגדרות")
        SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("התראות על עדכוני רייטינג", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("הודעה בכל פעם שיוצא עדכון רייטינג חדש", color = Palette.TextDim, fontSize = 13.sp)
                }
                Switch(
                    checked = enabled, onCheckedChange = vm::setNotifications,
                    colors = SwitchDefaults.colors(checkedTrackColor = Palette.Accent),
                )
            }
        }
        SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("נתונים", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("רענון אחרון: $lastSync", color = Palette.TextDim, fontSize = 13.sp)
                Text(
                    when (sync) {
                        SyncState.SYNCING -> "מרענן..."
                        SyncState.OK -> "מעודכן"
                        SyncState.OFFLINE -> "אין חיבור, מוצגים נתונים שמורים"
                        SyncState.NOT_CONFIGURED -> "הנתונים עדיין לא פורסמו"
                        SyncState.ERROR -> "הרענון האחרון נכשל"
                        SyncState.IDLE -> ""
                    }, color = Palette.TextDim, fontSize = 13.sp,
                )
                Button(
                    onClick = { vm.refresh(force = true) },
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent),
                ) { Text("רענון מלא עכשיו") }
                Text("מקור: 2kratings.com, ובגיבוי האתר הרשמי nba.2k.com", color = Palette.TextDim, fontSize = 12.sp)
            }
        }
        SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("גרסת האפליקציה ${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                val msg by vm.updateMessage.collectAsState()
                Text("האפליקציה מתעדכנת מכאן, בלי להוריד קובץ. כשיוצאת גרסה חדשה תופיע הודעה.",
                    color = Palette.TextDim, fontSize = 13.sp)
                OutlinedButton(onClick = { vm.checkAppUpdate(manual = true) }) { Text("בדיקה אם יש גרסה חדשה") }
                msg?.let { Text(it, color = Palette.Gold, fontSize = 13.sp) }
            }
        }
        Text(
            "אפליקציה לא רשמית. אין קשר ל-2K, Take-Two או ה-NBA.",
            color = Palette.TextDim, fontSize = 12.sp, modifier = Modifier.padding(20.dp),
        )
    }
}
