package com.ratings2k.tracker.ui.screens

import com.ratings2k.tracker.ui.components.PlayerPhoto
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.data.AttributeDef
import com.ratings2k.tracker.data.Era
import com.ratings2k.tracker.data.Player
import com.ratings2k.tracker.ui.Fmt
import com.ratings2k.tracker.ui.MainViewModel
import com.ratings2k.tracker.ui.components.ChangeText
import com.ratings2k.tracker.ui.components.EmptyState
import com.ratings2k.tracker.ui.components.EraTag
import com.ratings2k.tracker.ui.components.RatingBadge
import com.ratings2k.tracker.ui.components.RatingLineChart
import com.ratings2k.tracker.ui.components.SectionCard
import com.ratings2k.tracker.ui.theme.Palette
import com.ratings2k.tracker.ui.theme.tierColor

@Composable
fun PlayerScreen(vm: MainViewModel, era: Era, id: String, onBack: () -> Unit) {
    val player by remember(era, id) { vm.repo.player(era, id) }.collectAsState(initial = null)
    val p = player
    Column(Modifier.fillMaxSize()) {
        BackBar(p?.name ?: "", p?.let { "${it.team} · ${it.positionText}" }, onBack)
        if (p == null) {
            EmptyState("השחקן לא נמצא", null)
            return
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
            Header(p)
            if (p.era == Era.CURRENT) CurrentDetails(vm, p) else RookieCard(p)
        }
    }
}

@Composable
private fun Header(p: Player) {
    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
        PlayerPhoto(p.id, p.name, size = 104.dp, modifier = Modifier.padding(end = 14.dp))
        RatingBadge(p.ovr, size = 80.dp, fontSize = 38.sp)
        Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("OVERALL", color = Palette.TextDim, fontWeight = FontWeight.Black, letterSpacing = 2.sp, fontSize = 12.sp)
            EraTag(p.era)
            if (p.era == Era.CURRENT && p.ovrDiff != null && p.ovrDiff != 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("בעדכון האחרון: ", color = Palette.TextDim, fontSize = 13.sp)
                    ChangeText(p.ovrDiff, 15.sp)
                }
            }
            if (p.potential != null && p.era == Era.CURRENT) {
                Text("\u2066Potential: ${p.potential}\u2069", color = Palette.TextDim, fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurrentDetails(vm: MainViewModel, p: Player) {
    val history by remember(p.id) { vm.repo.history(p.id) }.collectAsState(initial = emptyList())
    val catalog by vm.catalog.collectAsState()

    SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column {
            Text("התקדמות הרייטינג ב-2K27", fontWeight = FontWeight.Black, fontSize = 17.sp)
            Spacer(Modifier.height(10.dp))
            if (history.isEmpty()) {
                Text("אין עדיין היסטוריה לשחקן הזה", color = Palette.TextDim)
            } else {
                RatingLineChart(history.map { Fmt.shortDate(it.updateId) to it.ovr })
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    history.reversed().forEach { h ->
                        Text("\u2066${Fmt.shortDate(h.updateId)}: ${h.ovr}\u2069", color = tierColor(h.ovr),
                            fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }

    if (catalog.isEmpty() || p.attrs.isEmpty()) return
    val byCat = catalog.withIndex().groupBy { it.value.category }
    byCat.forEach { (cat, defs) ->
        AttributeGroup(cat, defs.map { it.value to it.index }, p)
    }
    Text("השינוי לצד כל מדד מתייחס לעדכון האחרון", color = Palette.TextDim, fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
}

@Composable
private fun AttributeGroup(category: String, defs: List<Pair<AttributeDef, Int>>, p: Player) {
    val values = defs.mapNotNull { (_, i) -> p.attrs.getOrNull(i) }
    if (values.isEmpty()) return
    val avg = values.average().toInt()
    SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(category, fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.weight(1f))
                RatingBadge(avg, size = 34.dp, fontSize = 14.sp)
            }
            defs.forEach { (d, i) ->
                val v = p.attrs.getOrNull(i) ?: return@forEach
                val delta = p.deltas?.getOrNull(i) ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.name, modifier = Modifier.weight(1f), fontSize = 15.sp)
                    Column(Modifier.width(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ChangeText(delta, 13.sp)
                    }
                    Text("$v", color = tierColor(v), fontWeight = FontWeight.Black, fontSize = 17.sp,
                        modifier = Modifier.width(36.dp))
                }
            }
        }
    }
}

@Composable
private fun RookieCard(p: Player) {
    SectionCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("רייטינג רוקי", fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text("הרייטינג של השחקן במשחק NBA 2K של שנת הרוקי שלו", color = Palette.TextDim, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            when {
                p.rookieStatus == "ok" && p.rookieRating != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    RatingBadge(p.rookieRating, size = 56.dp, fontSize = 24.sp)
                    Text(p.rookieGame ?: "", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp))
                }
                p.rookieStatus == "none" -> Text("לא קיים", fontWeight = FontWeight.Black, fontSize = 22.sp,
                    color = Palette.TextDim)
                else -> Column {
                    Text("לא זמין", fontWeight = FontWeight.Black, fontSize = 22.sp, color = Palette.TextDim)
                    Text(
                        if (p.rookieGame != null) "המשחק ${p.rookieGame} קיים, אבל אין מקור עם הרייטינג שלו"
                        else "לא נמצא מידע על שנת הרוקי",
                        color = Palette.TextDim, fontSize = 12.sp,
                    )
                }
            }
            if (p.rookieStatus == "none") {
                Text("שנת הרוקי שלו הייתה לפני עידן NBA 2K (1999)", color = Palette.TextDim, fontSize = 12.sp)
            }
        }
    }
}
