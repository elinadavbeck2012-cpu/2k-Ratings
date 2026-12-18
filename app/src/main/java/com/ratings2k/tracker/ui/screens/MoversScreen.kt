package com.ratings2k.tracker.ui.screens

import com.ratings2k.tracker.ui.components.PlayerPhoto
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.ratings2k.tracker.domain.MoversSort
import com.ratings2k.tracker.domain.MoversSorter
import com.ratings2k.tracker.ui.Fmt
import com.ratings2k.tracker.ui.MainViewModel
import com.ratings2k.tracker.ui.components.ChangeText
import com.ratings2k.tracker.ui.components.EmptyState
import com.ratings2k.tracker.ui.components.RatingTransition
import com.ratings2k.tracker.ui.theme.Palette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoversScreen(vm: MainViewModel, updateId: String, onBack: () -> Unit, openPlayer: (Era, String) -> Unit) {
    val movers by remember(updateId) { vm.repo.movers(updateId) }.collectAsState(initial = emptyList())
    var mode by rememberSaveable { mutableStateOf(MoversSort.BY_RATING) }
    val sorted = remember(movers, mode) { MoversSorter.sort(movers, mode) }
    val up = movers.count { it.change > 0 }
    val down = movers.count { it.change < 0 }

    Column(Modifier.fillMaxSize()) {
        BackBar("Top Rating Movers", "עדכון ${Fmt.date(updateId)}", onBack)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            listOf(MoversSort.BY_RATING to "לפי רייטינג", MoversSort.BY_CHANGE to "לפי גודל השינוי")
                .forEachIndexed { i, (m, label) ->
                    SegmentedButton(
                        selected = mode == m, onClick = { mode = m },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = Palette.Accent, activeContentColor = Palette.Text,
                            inactiveContainerColor = Palette.Surface, inactiveContentColor = Palette.TextDim,
                        ),
                    ) { Text(label, fontWeight = FontWeight.Bold) }
                }
        }
        if (movers.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("${movers.size} שחקנים", color = Palette.TextDim, fontSize = 13.sp)
                Text("▲ $up עלו", color = Palette.Up, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("▼ $down ירדו", color = Palette.Down, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (sorted.isEmpty()) {
            EmptyState("אין נתוני שינויים לעדכון הזה", "ייתכן שהנתונים עדיין נטענים")
            return
        }
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(sorted, key = { _, m -> m.playerId }) { i, m ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.Surface)
                        .clickable { openPlayer(Era.CURRENT, m.playerId) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${i + 1}", color = Palette.TextDim, fontWeight = FontWeight.Black,
                        fontSize = 15.sp, modifier = Modifier.width(34.dp))
                    PlayerPhoto(m.playerId, m.name, modifier = Modifier.padding(end = 10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${m.team} · ${m.positions.joinToString("/")}", color = Palette.TextDim, fontSize = 12.sp)
                    }
                    RatingTransition(m.oldRating, m.newRating)
                    Column(Modifier.width(44.dp), horizontalAlignment = Alignment.End) { ChangeText(m.change, 16.sp) }
                }
            }
        }
    }
}
