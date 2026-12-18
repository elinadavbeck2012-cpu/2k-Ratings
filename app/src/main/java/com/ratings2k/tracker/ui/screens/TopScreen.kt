package com.ratings2k.tracker.ui.screens

import com.ratings2k.tracker.ui.components.PlayerPhoto
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.data.Era
import com.ratings2k.tracker.ui.MainViewModel
import com.ratings2k.tracker.ui.components.EmptyState
import com.ratings2k.tracker.ui.components.RatingBadge
import com.ratings2k.tracker.ui.theme.Palette

private const val OVERALL = "__overall__"
private val POSITIONS = listOf("All", "PG", "SG", "SF", "PF", "C")

@Composable
fun TopScreen(vm: MainViewModel, openPlayer: (Era, String) -> Unit) {
    val players by vm.players.collectAsState()
    val catalog by vm.catalog.collectAsState()
    var era by rememberSaveable { mutableStateOf(Era.CURRENT) }
    var pos by rememberSaveable { mutableStateOf("All") }
    var stat by rememberSaveable { mutableStateOf(OVERALL) }
    var menu by remember { mutableStateOf(false) }

    val statIndex = catalog.indexOfFirst { it.key == stat }
    val effectiveStat = if (era == Era.CURRENT && statIndex >= 0) statIndex else -1
    val statName = if (effectiveStat >= 0) catalog[effectiveStat].name else "Overall"

    val ranked = remember(players, era, pos, effectiveStat) {
        players.asSequence()
            .filter { it.era == era }
            .filter { pos == "All" || it.positions.firstOrNull() == pos }  // primary position only
            .map { it to (if (effectiveStat >= 0) it.attrs.getOrNull(effectiveStat) else it.ovr) }
            .filter { it.second != null }
            .sortedWith(compareByDescending<Pair<com.ratings2k.tracker.data.Player, Int?>> { it.second }
                .thenByDescending { it.first.ovr }.thenBy { it.first.name })
            .take(100).toList()
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("טופ 100")
        ChipRow(Era.entries.map { it to it.label }, era) { era = it; if (it != Era.CURRENT) stat = OVERALL }
        ChipRow(POSITIONS.map { it to if (it == "All") "הכל" else it }, pos) { pos = it }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("מדד:", color = Palette.TextDim, modifier = Modifier.padding(end = 8.dp))
            Column {
                OutlinedButton(onClick = { menu = true }, enabled = era == Era.CURRENT && catalog.isNotEmpty()) {
                    Text(statName, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.ArrowDropDown, null)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Overall", fontWeight = FontWeight.Bold) },
                        onClick = { stat = OVERALL; menu = false })
                    catalog.groupBy { it.category }.forEach { (cat, defs) ->
                        HorizontalDivider()
                        Text(cat, color = Palette.Accent, fontSize = 12.sp, fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        defs.forEach { d ->
                            DropdownMenuItem(text = { Text(d.name) }, onClick = { stat = d.key; menu = false })
                        }
                    }
                }
            }
        }
        if (era != Era.CURRENT) {
            Text("ב-Classic וב-All-Time מוצג רייטינג Overall בלבד", color = Palette.TextDim, fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (ranked.isEmpty()) {
            EmptyState("אין נתונים להצגה", "נסו מסנן אחר או רעננו את מסך הבית")
            return
        }
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(ranked, key = { _, it -> it.first.era.key + it.first.id }) { i, (p, v) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.Surface)
                        .clickable { openPlayer(p.era, p.id) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${i + 1}", color = if (i < 3) Palette.Gold else Palette.TextDim,
                        fontWeight = FontWeight.Black, modifier = Modifier.width(34.dp))
                    PlayerPhoto(p.id, p.name, modifier = Modifier.padding(end = 10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${p.team} · ${p.positionText}", color = Palette.TextDim, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (effectiveStat >= 0) {
                        Text("OVR ${p.ovr}", color = Palette.TextDim, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
                    }
                    RatingBadge(v ?: 0)
                }
            }
        }
    }
}

@Composable
private fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected, onClick = { onSelect(value) },
                label = { Text(label, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Palette.Accent, selectedLabelColor = Palette.Text,
                    containerColor = Palette.Surface, labelColor = Palette.TextDim,
                ),
            )
        }
    }
}
