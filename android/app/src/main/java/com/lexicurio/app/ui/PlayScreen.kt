package com.lexicurio.app.ui

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lexicurio.app.ads.AdsManager
import com.lexicurio.app.game.DailyPuzzle
import com.lexicurio.app.game.GameModel
import com.lexicurio.app.game.Phase
import com.lexicurio.app.game.Scoring
import com.lexicurio.app.game.WordBank
import com.lexicurio.app.games.PlayGamesManager
import com.lexicurio.app.store.BillingManager
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun PlayScreen(modifier: Modifier = Modifier) {
    val game: GameModel = viewModel()
    val activity = LocalContext.current as Activity
    val scope = rememberCoroutineScope()

    fun advance() {
        if (!game.next()) return
        if (game.ranked) {
            val total = game.total
            scope.launch { PlayGamesManager.submit(total) }
        }
        AdsManager.gameFinished(activity)
    }

    Column(modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Lexicurio") { Caption("No. ${DailyPuzzle.number()}") }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (game.phase != Phase.Intro) Rack(game)
            when (game.phase) {
                Phase.Intro -> IntroCard(game)
                Phase.Round -> RoundCard(game)
                Phase.Result -> ResultCard(game, ::advance)
                Phase.Final -> FinalCard(game)
            }
        }
    }
}

@Composable
private fun Rack(game: GameModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until Scoring.ROUNDS) {
            val a = game.answers.firstOrNull { it.round == i }
            val now = game.phase == Phase.Round && i == game.index
            val border = if (now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Column(
                Modifier.weight(1f).heightIn(min = 56.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(4.dp))
                    .border(if (now) 2.dp else 0.5.dp, border, RoundedCornerShape(4.dp))
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("${i + 1}", fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(a?.guess ?: if (now) game.words[i].word else " ", fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(a?.points?.toString() ?: " ", fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                    color = if (a?.points == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun IntroCard(game: GameModel) {
    Card {
        Text("HOW TO PLAY", style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("1. You get seven common words, the same seven for everyone today.")
            Text("2. Type one synonym for each. Rarer words score more: a stock synonym earns about 10 points, an eclectic one up to 100.")
            Text("3. Your seven scores add up to your final score. The day’s top three win gold, silver and bronze.")
        }
        @Suppress("UNUSED_VARIABLE") val refresh = game.savedVersion
        val score = game.rankedScore(DailyPuzzle.dayKey())
        if (score != null) {
            Footnote("You scored $score in today’s ranked game. Come back tomorrow for new words.")
        } else {
            Button(onClick = game::start) { Text("Start today’s seven") }
        }
        OutlinedButton(onClick = game::startPractice) { Text("Practice round") }
        Footnote("Practice games use random words, don’t count toward the leaderboard, and offer hints.")
        Footnote("New words every day at ${resetTimeText()}.")
    }
}

@Composable
private fun RoundCard(game: GameModel) {
    val entry = game.current ?: return
    val activity = LocalContext.current as Activity
    key(game.index) {
        var text by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        val lockIn = { error = game.submit(text) }

        Card {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Caption("ROUND ${game.index + 1} OF ${Scoring.ROUNDS}${if (game.ranked) "" else " · PRACTICE"}")
                Caption("TOTAL ${game.total}")
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.word, fontSize = 52.sp, fontWeight = FontWeight.Black, lineHeight = 56.sp, maxLines = 1)
                Text(entry.partOfSpeechName, fontFamily = FontFamily.Monospace, fontSize = 15.sp, color = Palette.brass)
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; error = null },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text("A synonym for ${entry.word}") },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { lockIn() }),
            )
            Button(onClick = lockIn) { Text("Lock it in") }
            val err = error
            if (err != null) Footnote(err, MaterialTheme.colorScheme.error)
            else Footnote("One word only. You get one try per round.")

            if (!game.ranked) {
                val hint = game.hint
                when {
                    hint != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lightbulb, null, Modifier.padding(end = 6.dp))
                        Text(hint, style = MaterialTheme.typography.bodySmall)
                    }
                    BillingManager.isAdFree -> TextButton(onClick = game::revealHint) { Text("Show a hint") }
                    else -> {
                        val ready = AdsManager.canShowAds && AdsManager.rewardedReady
                        TextButton(onClick = { AdsManager.showRewarded(activity) { game.revealHint() } }, enabled = ready) {
                            Icon(Icons.Outlined.SmartDisplay, null, Modifier.padding(end = 6.dp))
                            Text("Watch an ad for a hint")
                        }
                        if (!ready) {
                            Footnote(
                                if (AdsManager.canShowAds) "Loading an ad…"
                                else "Ads are unavailable right now. Lexicurio Pro (in Settings) gives free hints."
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(game: GameModel, onNext: () -> Unit) {
    val a = game.lastAnswer ?: return
    val entry = WordBank.find(a.headword) ?: return
    Card {
        Caption("ROUND ${a.round + 1} · ${a.headword.uppercase()}")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("+${a.points}", fontSize = 44.sp, fontWeight = FontWeight.Black,
                color = if (a.points == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (a.points > 0) {
                Text(
                    Scoring.tier(a.points).uppercase(), color = Palette.brass, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.border(1.dp, Palette.brass, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        val z = a.zipf
        if (z != null) {
            RarityScale(z)
            Footnote("“${a.guess}” turns up about ${frequency(z)} in ordinary English.")
        } else if (a.note != null) {
            Footnote(a.note, MaterialTheme.colorScheme.error)
        }
        Footnote("Rarest finds for ${entry.word}: " + entry.rarest(3).joinToString(", ") { "${it.first} (${it.second})" })
        Button(onClick = onNext) { Text(if (a.round == Scoring.ROUNDS - 1) "See final score" else "Next word") }
    }
}

private fun frequency(z: Double): String {
    val perMillion = 10.0.pow(z) / 1000
    if (perMillion >= 1) return "${perMillion.roundToInt()} times per million words"
    val per100M = perMillion * 100
    return if (per100M >= 1) "${per100M.roundToInt()} times per 100 million words" else "less than once per 100 million words"
}

@Composable
private fun RarityScale(zipf: Double) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    val marker = MaterialTheme.colorScheme.onSurface
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            val barH = 8.dp.toPx()
            drawRoundRect(
                Brush.horizontalGradient(listOf(track, accent)),
                topLeft = Offset(0f, (size.height - barH) / 2), size = Size(size.width, barH),
                cornerRadius = CornerRadius(barH / 2),
            )
            val x = size.width * ((6 - zipf) / 5).coerceIn(0.02, 0.98).toFloat()
            val w = 4.dp.toPx()
            drawRoundRect(marker, topLeft = Offset(x - w / 2, 0f), size = Size(w, size.height), cornerRadius = CornerRadius(2.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("everyday", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("eclectic", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FinalCard(game: GameModel) {
    Card {
        Caption(if (game.ranked) "FINAL SCORE · DAILY NO. ${DailyPuzzle.number()}" else "PRACTICE SCORE")
        Text("${game.total}", fontSize = 72.sp, fontWeight = FontWeight.Black, lineHeight = 76.sp)
        Footnote("out of a possible ${Scoring.ROUNDS * Scoring.MAX_PER_ROUND}.")
        val best = game.answers.maxByOrNull { it.points }
        if (best != null && best.points > 0) {
            Text(buildAnnotatedString {
                append("Best word: ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(best.guess) }
                append(" for ${best.points}.")
            })
        }
        Footnote(
            when {
                !game.ranked -> "Practice games are not ranked."
                PlayGamesManager.isAuthenticated -> "Your score is on today’s leaderboard."
                else -> PlayGamesManager.statusText
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = game::startPractice) { Text("Practice round") }
            OutlinedButton(onClick = game::backToIntro) { Text("Done") }
        }
    }
}

