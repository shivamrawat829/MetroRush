package com.metrorush.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.metrorush.game.ads.AdManager
import com.metrorush.game.audio.MetroAudioManager
import com.metrorush.game.model.GamePreferences
import com.metrorush.game.playgames.PlayGamesManager
import com.metrorush.game.ui.screens.GameplayScreen
import com.metrorush.game.ui.screens.HubScreen
import com.metrorush.game.ui.theme.MetroRushTheme
import com.metrorush.game.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<GameViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MetroAudioManager.init(this)
        GamePreferences.init(this)
        PlayGamesManager.init(this)
        AdManager.init(this)

        setContent {
            MetroRushTheme {
                AppNavigation(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        MetroAudioManager.resumeMusic()
    }

    override fun onPause() {
        super.onPause()
        MetroAudioManager.pauseMusic()
    }

    override fun onDestroy() {
        super.onDestroy()
        MetroAudioManager.release()
    }
}

@Composable
fun AppNavigation(viewModel: GameViewModel) {
    val currentScreen = rememberSaveable { mutableStateOf("Hub") }

    if (currentScreen.value == "Hub") {
        HubScreen { levelId ->
            MetroAudioManager.playTap()
            viewModel.loadLevel(levelId)
            currentScreen.value = "Game"
        }
    } else {
        BackHandler {
            MetroAudioManager.playTap()
            currentScreen.value = "Hub"
        }
        GameplayScreen(viewModel) {
            MetroAudioManager.playTap()
            currentScreen.value = "Hub"
        }
    }
}
