package com.lexicurio.app.games

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import com.google.android.gms.games.leaderboard.LeaderboardVariant
import com.lexicurio.app.R
import com.lexicurio.app.game.DailyPuzzle
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.lang.ref.WeakReference

/**
 * Leaderboards and medals through Google Play Games Services.
 *
 * Play Games daily leaderboards reset at midnight Pacific time and keep no history,
 * but Lexicurio's day runs on UTC (the same day as on iPhone) and medals need
 * yesterday's final standings. So the daily scores use two all-time leaderboards that
 * take turns: "Daily Seven A" on even puzzle numbers and "Daily Seven B" on odd ones.
 * Each submitted value is puzzleNumber * 1000 + score, so a player's latest day always
 * outranks their older days, and yesterday's board stays untouched while today's fills.
 * Reading the top of yesterday's board and keeping entries from yesterday gives the podium.
 *
 * "Best Ever" is an ordinary all-time leaderboard of plain scores.
 */
object PlayGamesManager {
    private const val TAG = "PlayGames"
    private const val DAY_FACTOR = 1000L

    data class Row(val id: String, val rank: Int, val name: String, val score: Int, val isMe: Boolean)
    data class Medal(val day: String, val place: Int, val score: Int)
    enum class Scope { Today, Yesterday, Best }

    var isConfigured by mutableStateOf(false); private set
    var isAuthenticated by mutableStateOf(false); private set
    var playerName by mutableStateOf(""); private set
    var statusText by mutableStateOf("Signing in to Play Games…"); private set
    var podium by mutableStateOf<List<Row>>(emptyList()); private set
    var medals by mutableStateOf<List<Medal>>(emptyList()); private set

    private var playerId: String? = null
    private var activityRef = WeakReference<Activity>(null)
    private lateinit var appContext: Context

    private val dailyA get() = appContext.getString(R.string.leaderboard_daily_a)
    private val dailyB get() = appContext.getString(R.string.leaderboard_daily_b)
    private val bestEver get() = appContext.getString(R.string.leaderboard_best_ever)
    private val medalAchievements get() = listOf(
        appContext.getString(R.string.achievement_gold_medal),
        appContext.getString(R.string.achievement_silver_medal),
        appContext.getString(R.string.achievement_bronze_medal),
    )

    /** Called from Application.onCreate. */
    fun initialize(context: Context) {
        appContext = context.applicationContext
        medals = loadMedals()
        val projectId = appContext.getString(R.string.game_services_project_id)
        isConfigured = projectId.isNotBlank() && projectId.all { it.isDigit() } && projectId.any { it != '0' }
        if (isConfigured) {
            PlayGamesSdk.initialize(appContext)
        } else {
            statusText = "Leaderboards are not available in this build yet. You can still play."
        }
    }

    fun attach(activity: Activity) { activityRef = WeakReference(activity) }

    /** Checks the automatic sign-in that Play Games does at launch. */
    suspend fun refreshSignIn() {
        val activity = activityRef.get() ?: return
        if (!isConfigured) return
        try {
            val result = PlayGames.getGamesSignInClient(activity).isAuthenticated.await()
            onAuthResult(activity, result.isAuthenticated)
        } catch (e: Exception) {
            Log.w(TAG, "Sign-in check failed", e)
            onAuthResult(activity, false)
        }
    }

    /** The player tapped "Sign in to Play Games". */
    suspend fun signIn() {
        val activity = activityRef.get() ?: return
        if (!isConfigured) return
        try {
            val result = PlayGames.getGamesSignInClient(activity).signIn().await()
            onAuthResult(activity, result.isAuthenticated)
        } catch (e: Exception) {
            Log.w(TAG, "Sign-in failed", e)
            onAuthResult(activity, false)
        }
    }

    private suspend fun onAuthResult(activity: Activity, authenticated: Boolean) {
        isAuthenticated = authenticated
        if (authenticated) {
            try {
                val player = PlayGames.getPlayersClient(activity).currentPlayer.await()
                playerName = player.displayName
                playerId = player.playerId
            } catch (e: Exception) {
                Log.w(TAG, "Could not load player", e)
            }
            statusText = ""
            checkMedals()
        } else {
            statusText = "Sign in to Play Games to join the leaderboard. You can still play."
        }
    }

    private fun dailyBoard(puzzleNumber: Int) = if (puzzleNumber % 2 == 0) dailyA else dailyB

    suspend fun submit(score: Int, puzzleNumber: Int = DailyPuzzle.number()) {
        val activity = activityRef.get() ?: return
        if (!isAuthenticated) return
        try {
            val client = PlayGames.getLeaderboardsClient(activity)
            client.submitScoreImmediate(dailyBoard(puzzleNumber), puzzleNumber * DAY_FACTOR + score).await()
            client.submitScoreImmediate(bestEver, score.toLong()).await()
        } catch (e: Exception) {
            Log.w(TAG, "Score submit failed", e)
        }
    }

    suspend fun loadRows(scope: Scope): List<Row> {
        val activity = activityRef.get() ?: return emptyList()
        if (!isAuthenticated) return emptyList()
        val today = DailyPuzzle.number()
        return try {
            when (scope) {
                Scope.Best -> loadBoard(activity, bestEver, puzzleNumber = null)
                Scope.Today -> loadBoard(activity, dailyBoard(today), today)
                Scope.Yesterday -> loadBoard(activity, dailyBoard(today - 1), today - 1)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Leaderboard load failed", e)
            emptyList()
        }
    }

    /**
     * Reads the top 25 of a board. For the daily boards, keeps only entries from
     * [puzzleNumber] and decodes their scores; ranks are recomputed so ties share a place.
     */
    private suspend fun loadBoard(activity: Activity, id: String, puzzleNumber: Int?): List<Row> {
        val data = PlayGames.getLeaderboardsClient(activity)
            .loadTopScores(id, LeaderboardVariant.TIME_SPAN_ALL_TIME, LeaderboardVariant.COLLECTION_PUBLIC, 25, true)
            .await()
        val result = data.get() ?: return emptyList()
        val raw = mutableListOf<Triple<String, String, Long>>()
        try {
            for (s in result.scores) {
                raw += Triple(s.scoreHolder?.playerId ?: s.scoreHolderDisplayName, s.scoreHolderDisplayName, s.rawScore)
            }
        } finally {
            result.release()
        }
        val kept = raw.mapNotNull { (pid, name, value) ->
            if (puzzleNumber == null) Triple(pid, name, value.toInt())
            else if (value / DAY_FACTOR == puzzleNumber.toLong()) Triple(pid, name, (value % DAY_FACTOR).toInt())
            else null
        }
        return kept.map { (pid, name, score) ->
            Row(pid, 1 + kept.count { it.third > score }, name, score, pid == playerId)
        }
    }

    fun showBestEverBoard() {
        val activity = activityRef.get() ?: return
        if (!isAuthenticated) return
        PlayGames.getLeaderboardsClient(activity).getLeaderboardIntent(bestEver)
            .addOnSuccessListener { activity.startActivityForResult(it, 9001) }
    }

    fun showAchievements() {
        val activity = activityRef.get() ?: return
        if (!isAuthenticated) return
        PlayGames.getAchievementsClient(activity).achievementsIntent
            .addOnSuccessListener { activity.startActivityForResult(it, 9002) }
    }

    /** Award a medal for yesterday if the player placed in the top three. */
    suspend fun checkMedals() {
        val activity = activityRef.get() ?: return
        if (!isAuthenticated) return
        val yesterday = DailyPuzzle.number() - 1
        if (yesterday < 1) return
        val rows = try {
            loadBoard(activity, dailyBoard(yesterday), yesterday)
        } catch (e: Exception) {
            Log.w(TAG, "Medal check failed", e)
            return
        }
        podium = rows.filter { it.rank <= 3 }
        val day = DailyPuzzle.dayKey(DailyPuzzle.dayForNumber(yesterday))
        val mine = rows.firstOrNull { it.isMe } ?: return
        if (mine.rank in 1..3 && medals.none { it.day == day }) {
            medals = listOf(Medal(day, mine.rank, mine.score)) + medals
            saveMedals()
            PlayGames.getAchievementsClient(activity).unlock(medalAchievements[mine.rank - 1])
        }
    }

    fun count(place: Int): Int = medals.count { it.place == place }

    private fun loadMedals(): List<Medal> {
        val json = prefs().getString("lx.medals", null) ?: return emptyList()
        return try {
            val a = JSONArray(json)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Medal(o.getString("day"), o.getInt("place"), o.getInt("score"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveMedals() {
        val a = JSONArray()
        medals.forEach { a.put(JSONObject().put("day", it.day).put("place", it.place).put("score", it.score)) }
        prefs().edit().putString("lx.medals", a.toString()).apply()
    }

    private fun prefs() = appContext.getSharedPreferences("lexicurio", Context.MODE_PRIVATE)
}
