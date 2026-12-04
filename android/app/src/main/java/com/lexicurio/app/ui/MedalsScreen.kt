@file:OptIn(ExperimentalMaterial3Api::class)

package com.lexicurio.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lexicurio.app.games.PlayGamesManager
import kotlinx.coroutines.launch

@Composable
fun MedalsScreen(modifier: Modifier = Modifier) {
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val games = PlayGamesManager

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Medals")
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { scope.launch { refreshing = true; games.checkMedals(); refreshing = false } },
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle("Your cabinet")
                Card {
                    Row(Modifier.fillMaxWidth()) {
                        for (place in 1..3) {
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.MilitaryTech, contentDescription = null,
                                    tint = Palette.medal(place), modifier = Modifier.size(40.dp))
                                Text("${games.count(place)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Footnote(listOf("Gold", "Silver", "Bronze")[place - 1])
                            }
                        }
                    }
                }
                Footnote("The top three scores each day win gold, silver and bronze. Medals are awarded when the day closes at ${resetTimeText()}.")

                SectionTitle("Yesterday’s podium")
                Card {
                    if (games.podium.isEmpty()) {
                        Footnote(if (games.isAuthenticated) "No podium yet." else games.statusText)
                    }
                    games.podium.forEach { ScoreRow(it) }
                }

                if (games.medals.isNotEmpty()) {
                    SectionTitle("Your medals")
                    Card {
                        games.medals.forEach { m ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                RankBadge(m.place)
                                Text(m.day, Modifier.weight(1f), fontFamily = FontFamily.Monospace)
                                Text("${m.score}", fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
                if (games.isAuthenticated) {
                    OutlinedButton(onClick = games::showAchievements) { Text("Achievements in Play Games") }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp))
}
