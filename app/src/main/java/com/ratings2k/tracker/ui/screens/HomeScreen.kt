package com.ratings2k.tracker.ui.screens

import com.ratings2k.tracker.ui.components.PlayerPhoto
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.data.Era
import com.ratings2k.tracker.data.SyncState
import com.ratings2k.tracker.ui.Fmt
import com.ratings2k.tracker.ui.MainViewModel
import com.ratings2k.tracker.ui.components.RatingBadge
import com.ratings2k.tracker.ui.components.SectionCard
import com.ratings2k.tracker.ui.components.StatusTag
import com.ratings2k.tracker.ui.theme.Palette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainViewModel, openMovers: (String) -> Unit) {
    val schedule by vm.schedule.collectAsState()
    val meta by vm.meta.collectAsState()
    val sync by vm.syncState.collectAsState()
    val loaded by vm.loadedUpdates.collectAsState()
    val players by vm.players.collectAsState()

    val latest = schedule.lastOrNull { it.isPast }
    val latestId = meta["latestUpdate"]?.takeIf { it.isNotBlank() } ?: latest?.date
    val next = schedule.firstOrNull { !it.isPast }
    val moverCount = loaded.firstOrNull { it.id == latestId }?.moverCount
    val leaders = players.filter { it.era == Era.CURRENT }.sortedByDescending { it.ovr }.take(5)

    PullToRefreshBox(isRefreshing = sync == SyncState.SYNCING, onRefresh = { vm.refresh() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenTitle("מעקב רייטינג")
            SyncBanner(sync, players.isNotEmpty())

            // Latest update: hero card
            Box(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Palette.Accent, Palette.Purple))).padding(20.dp),
            ) {
                Column {
                    Text("העדכון האחרון", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        if (latestId != null) Fmt.date(latestId) else "טרם נטען",
                        fontWeight = FontWeight.Black, fontSize = 34.sp,
                    )
                    if (moverCount != null) Text("$moverCount שחקנים שינו רייטינג", fontSize = 14.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { latestId?.let(openMovers) }, enabled = latestId != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.Background, contentColor = Palette.Text),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.TrendingUp, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Top Rating Movers של העדכון")
                    }
                }
            }

            SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("העדכון הבא", color = Palette.TextDim, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        if (next != null) StatusTag(next.official)
                    }
                    if (next == null) {
                        Text("אין עדכון מתוכנן כרגע", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Text(Fmt.date(next.date), fontWeight = FontWeight.Black, fontSize = 28.sp)
                        Text(Fmt.eventName(next.label), color = Palette.TextDim)
                        Fmt.daysUntil(next.date)?.let { d ->
                            Text(
                                when {
                                    d > 1 -> "בעוד $d ימים"
                                    d == 1L -> "מחר"
                                    d == 0L -> "היום"
                                    else -> "באיחור, ממתינים לעדכון"
                                },
                                color = Palette.Gold, fontWeight = FontWeight.Bold,
                            )
                        }
                        Text("בדרך כלל ביום חמישי, בין 19:00 ל-20:00 (שעון ישראל)",
                            color = Palette.TextDim, fontSize = 12.sp)
                    }
                }
            }

            if (leaders.isNotEmpty()) {
                SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("המובילים כרגע", color = Palette.TextDim, fontWeight = FontWeight.Bold)
                        leaders.forEachIndexed { i, p ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${i + 1}", color = Palette.TextDim, fontWeight = FontWeight.Black,
                                    modifier = Modifier.width(24.dp))
                                PlayerPhoto(p.id, p.name, modifier = Modifier.padding(end = 10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = FontWeight.Bold)
                                    Text("${p.team} · ${p.positionText}", color = Palette.TextDim, fontSize = 12.sp)
                                }
                                RatingBadge(p.ovr)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
