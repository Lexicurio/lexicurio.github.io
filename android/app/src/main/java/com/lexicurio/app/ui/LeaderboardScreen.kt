@file:OptIn(ExperimentalMaterial3Api::class)

package com.lexicurio.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lexicurio.app.games.PlayGamesManager
import com.lexicurio.app.games.PlayGamesManager.Scope
import kotlinx.coroutines.launch

@Composable
fun LeaderboardScreen(modifier: Modifier = Modifier) {
    var scope by rememberSaveable { mutableStateOf(Scope.Today) }
    var rows by remember { mutableStateOf<List<PlayGamesManager.Row>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val coroutines = rememberCoroutineScope()
    val signedIn = PlayGamesManager.isAuthenticated

    suspend fun reload() {
        loading = true
        rows = PlayGamesManager.loadRows(scope)
        loading = false
    }
    LaunchedEffect(scope, signedIn) { reload() }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Leaderboard")
        PullToRefreshBox(isRefreshing = loading, onRefresh = { coroutines.launch { reload() } }) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    val options = listOf(Scope.Today to "Today", Scope.Yesterday to "Yesterday", Scope.Best to "Best ever")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        options.forEachIndexed { i, (value, label) ->
                            SegmentedButton(
                                selected = scope == value,
                                onClick = { scope = value },
                                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                            ) { Text(label) }
                        }
                    }
                }
                when {
                    !signedIn -> item {
                        Card {
                            Footnote(PlayGamesManager.statusText)
                            if (PlayGamesManager.isConfigured) {
                                Button(onClick = { coroutines.launch { PlayGamesManager.signIn() } }) {
                                    Text("Sign in to Play Games")
                                }
                            }
                        }
                    }
                    loading && rows.isEmpty() -> item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    rows.isEmpty() -> item {
                        Card {
                            Footnote(
                                if (scope == Scope.Today) "No scores yet today. Play the daily seven to take first place."
                                else "No scores for this period."
                            )
                        }
                    }
                    else -> {
                        item {
                            Card {
                                rows.forEach { r -> ScoreRow(r, medals = scope != Scope.Best) }
                            }
                        }
                        item {
                            Footnote(
                                when (scope) {
                                    Scope.Today -> "Standings lock at ${resetTimeText()}, when the top three receive medals."
                                    Scope.Yesterday -> "Final standings for yesterday."
                                    Scope.Best -> "Each player’s single best daily score."
                                }
                            )
                        }
                    }
                }
                if (signedIn) item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = PlayGamesManager::showBestEverBoard) { Text("Best ever in Play Games") }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoreRow(r: PlayGamesManager.Row, medals: Boolean = true) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RankBadge(r.rank, medals)
        Text(
            r.name + if (r.isMe) " (you)" else "",
            Modifier.weight(1f),
            fontWeight = if (r.isMe) FontWeight.SemiBold else FontWeight.Normal,
        )
        Text("${r.score}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyLarge)
    }
}
