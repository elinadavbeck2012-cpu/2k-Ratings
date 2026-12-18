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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.ratings2k.tracker.data.Player
import com.ratings2k.tracker.ui.MainViewModel
import com.ratings2k.tracker.ui.components.EmptyState
import com.ratings2k.tracker.ui.components.EraTag
import com.ratings2k.tracker.ui.components.RatingBadge
import com.ratings2k.tracker.ui.theme.Palette
import java.text.Normalizer

private fun fold(s: String) =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
        .replace(Regex("[^a-z0-9 ]"), "")

@Composable
fun SearchScreen(vm: MainViewModel, openPlayer: (Era, String) -> Unit) {
    val players by vm.players.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    val index = remember(players) { players.map { fold(it.name) to it } }
    val results = remember(q, index) {
        val fq = fold(q).trim()
        if (fq.length < 2) emptyList() else index.asSequence()
            .filter { (n, _) -> fq in n }
            .sortedWith(compareBy<Pair<String, Player>> { (n, _) ->
                if (n.startsWith(fq) || n.split(' ').any { it.startsWith(fq) }) 0 else 1
            }.thenBy { it.second.era.ordinal }.thenByDescending { it.second.ovr })
            .map { it.second }.take(60).toList()
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("חיפוש שחקן")
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            placeholder = { Text("שם שחקן באנגלית, למשל LeBron") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Filled.Close, "ניקוי") } },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Palette.Accent, unfocusedBorderColor = Palette.Outline,
                focusedContainerColor = Palette.Surface, unfocusedContainerColor = Palette.Surface,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        when {
            players.isEmpty() -> EmptyState("אין עדיין נתונים", "הנתונים ייטענו בחיבור הבא לאינטרנט")
            q.trim().length < 2 -> EmptyState("התחילו להקליד", "חיפוש בשחקני Current, Classic ו-All-Time")
            results.isEmpty() -> EmptyState("לא נמצאו שחקנים", null)
            else -> LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(results, key = { it.era.key + it.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.Surface)
                            .clickable { openPlayer(p.era, p.id) }.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerPhoto(p.id, p.name, modifier = Modifier.padding(end = 10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${p.team} · ${p.positionText}", color = Palette.TextDim, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        EraTag(p.era)
                        androidx.compose.foundation.layout.Box(Modifier.padding(start = 10.dp)) { RatingBadge(p.ovr) }
                    }
                }
            }
        }
    }
}
