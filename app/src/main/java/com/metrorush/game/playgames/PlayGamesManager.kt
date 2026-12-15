package com.metrorush.game.playgames

import android.app.Activity
import androidx.compose.runtime.mutableStateOf
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import com.metrorush.game.R

object PlayGamesManager {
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
                    PlayGames.getPlayersClient(activity).currentPlayer.addOnSuccessListener { player ->
                        playerName.value = player.displayName
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun submitCommutersScore(activity: Activity, totalCommuters: Long) {
        try {
            if (!isSignedIn.value) return
            val leaderboardsClient = PlayGames.getLeaderboardsClient(activity)
            val leaderboardId = activity.getString(R.string.leaderboard_commuters)
            leaderboardsClient.submitScore(leaderboardId, totalCommuters)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun submitStarsScore(activity: Activity, stars: Long) {
        try {
            if (!isSignedIn.value) return
            val leaderboardsClient = PlayGames.getLeaderboardsClient(activity)
            val leaderboardId = activity.getString(R.string.leaderboard_stars)
            leaderboardsClient.submitScore(leaderboardId, stars)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun showLeaderboards(activity: Activity) {
        try {
            val leaderboardsClient = PlayGames.getLeaderboardsClient(activity)
            leaderboardsClient.allLeaderboardsIntent.addOnSuccessListener { intent ->
                activity.startActivityForResult(intent, 9001)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
