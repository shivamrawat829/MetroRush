package com.metrorush.game.playgames

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import com.metrorush.game.R
import com.metrorush.game.model.GamePreferences

fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

object PlayGamesManager {
    private const val TAG = "PlayGamesManager"

    var isSignedIn = mutableStateOf(false)
        private set

    var playerName = mutableStateOf<String?>("Director")
        private set

    private var isInitialized = false

    fun init(activity: Activity) {
        if (isInitialized) return
        try {
            PlayGamesSdk.initialize(activity)
            isInitialized = true

            val gamesSignInClient = PlayGames.getGamesSignInClient(activity)
            gamesSignInClient.isAuthenticated.addOnCompleteListener { task ->
                val authenticated = task.isSuccessful && task.result?.isAuthenticated == true
                isSignedIn.value = authenticated
                if (authenticated) {
                    fetchPlayerName(activity)
                    syncScores(activity)
                } else {
                    Log.w(TAG, "Not signed in after init: ${task.exception?.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Play Games init failed", e)
            e.printStackTrace()
        }
    }

    private fun fetchPlayerName(activity: Activity) {
        try {
            PlayGames.getPlayersClient(activity).currentPlayer.addOnSuccessListener { player ->
                playerName.value = player.displayName
            }.addOnFailureListener { e ->
                Log.w(TAG, "Could not load player name: ${e.message}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not load player name", e)
        }
    }

    fun syncScores(activity: Activity) {
        val stars = GamePreferences.getTotalStars().toLong()
        if (stars > 0) {
            submitStarsScore(activity, stars)
        }
        val commuters = (GamePreferences.clearedLevels.value.size * 24).toLong()
        if (commuters > 0) {
            submitCommutersScore(activity, commuters)
        }
    }

    fun submitCommutersScore(activity: Activity, totalCommuters: Long) {
        try {
            if (!isSignedIn.value) return
            val leaderboardsClient = PlayGames.getLeaderboardsClient(activity)
            val leaderboardId = activity.getString(R.string.leaderboard_commuters)
            leaderboardsClient.submitScore(leaderboardId, totalCommuters)
        } catch (e: Exception) {
            Log.w(TAG, "Submit commuters score failed", e)
        }
    }

    fun submitStarsScore(activity: Activity, stars: Long) {
        try {
            if (!isSignedIn.value) return
            val leaderboardsClient = PlayGames.getLeaderboardsClient(activity)
            val leaderboardId = activity.getString(R.string.leaderboard_stars)
            leaderboardsClient.submitScore(leaderboardId, stars)
        } catch (e: Exception) {
            Log.w(TAG, "Submit stars score failed", e)
        }
    }

    fun showLeaderboards(context: Context) {
        val activity = context.findActivity()
        if (activity == null) {
            Toast.makeText(context, "Cannot open leaderboards: Activity not found", Toast.LENGTH_SHORT).show()
            return
        }

        val projectId = activity.getString(R.string.game_services_project_id)
        if (projectId == "000000000000") {
            Toast.makeText(
                activity,
                "Play Games Leaderboards: Set your project ID in strings.xml & Google Play Console",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        try {
            val signInClient = PlayGames.getGamesSignInClient(activity)
            signInClient.isAuthenticated.addOnCompleteListener { authTask ->
                val authenticated = authTask.isSuccessful && authTask.result?.isAuthenticated == true
                if (authenticated) {
                    isSignedIn.value = true
                    openAllLeaderboards(activity)
                } else {
                    signInClient.signIn().addOnCompleteListener { signInTask ->
                        if (signInTask.isSuccessful && signInTask.result?.isAuthenticated == true) {
                            isSignedIn.value = true
                            fetchPlayerName(activity)
                            syncScores(activity)
                            openAllLeaderboards(activity)
                        } else {
                            val status = (signInTask.exception as? com.google.android.gms.common.api.ApiException)?.statusCode ?: -1
                            Log.e(
                                TAG,
                                "Play Games sign-in failed, status=$status, message=${signInTask.exception?.message}",
                                signInTask.exception
                            )
                            Toast.makeText(
                                activity,
                                "Google Play Games sign-in failed (code $status). Check that this build's SHA-1 is added in Play Console > Play Games Services > Configuration.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not open leaderboards", e)
            Toast.makeText(activity, "Google Play Games is unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAllLeaderboards(activity: Activity) {
        try {
            val leaderboardsClient = PlayGames.getLeaderboardsClient(activity)
            leaderboardsClient.allLeaderboardsIntent
                .addOnSuccessListener { intent ->
                    activity.startActivity(intent)
                }
                .addOnFailureListener { e ->
                    val status = (e as? com.google.android.gms.common.api.ApiException)?.statusCode ?: -1
                    Log.e(TAG, "Could not open leaderboards, status=$status, message=${e.message}", e)
                    Toast.makeText(
                        activity,
                        "Could not open leaderboards (code $status)",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        } catch (e: Exception) {
            Log.e(TAG, "Could not open leaderboards", e)
            Toast.makeText(activity, "Google Play Games is unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }
}
