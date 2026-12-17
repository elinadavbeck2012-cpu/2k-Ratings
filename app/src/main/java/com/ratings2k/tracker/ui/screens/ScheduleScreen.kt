package com.ratings2k.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.data.ScheduleEntry
import com.ratings2k.tracker.ui.Fmt
import com.ratings2k.tracker.ui.MainViewModel
import com.ratings2k.tracker.ui.components.EmptyState
import com.ratings2k.tracker.ui.components.StatusTag
import com.ratings2k.tracker.ui.theme.Palette

@Composable
fun ScheduleScreen(vm: MainViewModel, openMovers: (String) -> Unit) {
    val schedule by vm.schedule.collectAsState()
    val loaded by vm.loadedUpdates.collectAsState()
    val counts = loaded.associate { it.id to it.moverCount }
    val nextIdx = schedule.firstOrNull { !it.isPast }?.index

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("לוח עדכונים")
        if (schedule.isEmpty()) {
            EmptyState("אין עדיין לוח עדכונים", "הנתונים ייטענו בחיבור הבא לאינטרנט")
            return
        }
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val past = schedule.filter { it.isPast }.reversed()
            val upcoming = schedule.filter { !it.isPast }
            if (upcoming.isNotEmpty()) {
                item { Header("העדכונים הבאים") }
                items(upcoming, key = { "u${it.index}" }) { e -> ScheduleRow(e, null, e.index == nextIdx, null) }
            }
            item { Header("עדכונים שהיו") }
            items(past, key = { "p${it.index}" }) { e ->
                val id = e.date ?: return@items
                ScheduleRow(e, counts[id], false) { openMovers(id) }
            }
        }
    }
}

@Composable
private fun Header(t: String) =
    Text(t, color = Palette.TextDim, fontWeight = FontWeight.Black, fontSize = 13.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))

@Composable
private fun ScheduleRow(e: ScheduleEntry, movers: Int?, highlight: Boolean, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Palette.Surface)
            .border(1.dp, if (highlight) Palette.Accent else Palette.Outline, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (e.isPast) Palette.Accent else Palette.Gold))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(Fmt.date(e.date), fontWeight = FontWeight.Black, fontSize = 18.sp)
            Text(Fmt.eventName(e.label), color = Palette.TextDim, fontSize = 13.sp)
            if (movers != null) Text("$movers שחקנים זזו", color = Palette.TextDim, fontSize = 12.sp)
        }
        if (!e.isPast) StatusTag(e.official)
        if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.TextDim)
    }
}
