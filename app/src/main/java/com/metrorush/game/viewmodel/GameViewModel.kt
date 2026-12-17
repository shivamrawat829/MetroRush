package com.metrorush.game.viewmodel

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.metrorush.game.audio.MetroAudioManager
import com.metrorush.game.logic.Pathfinder
import com.metrorush.game.model.GamePreferences
import com.metrorush.game.model.LevelData
import com.metrorush.game.model.LevelDatabase
import com.metrorush.game.model.LineColor
import com.metrorush.game.model.Tile
import com.metrorush.game.model.TileKind
import com.metrorush.game.ui.theme.LineCobalt
import com.metrorush.game.ui.theme.LineEmerald
import com.metrorush.game.ui.theme.LineTangerine

class GameViewModel : ViewModel() {
    var currentLevel = mutableStateOf<LevelData?>(null)
    var gridState = mutableStateOf<Array<Array<Tile?>>>(emptyArray())
    var remainingMoves = mutableStateOf(0)
    var isVictory = mutableStateOf(false)
    var isGameOver = mutableStateOf(false)

    var isSwapModeActive = mutableStateOf(false)
    var firstSwapCoord = mutableStateOf<Pair<Int, Int>?>(null)

    var connectedBlueTiles = mutableStateOf<Set<Pair<Int, Int>>>(emptySet())
    var connectedOrangeTiles = mutableStateOf<Set<Pair<Int, Int>>>(emptySet())
    var connectedGreenTiles = mutableStateOf<Set<Pair<Int, Int>>>(emptySet())

    var isBlueConnected = mutableStateOf(false)
    var isOrangeConnected = mutableStateOf(false)
    var isGreenConnected = mutableStateOf(false)
    var deliveredCommuters = mutableStateOf(0)

    var remainingTimeSeconds = mutableIntStateOf(0)
    var isTimerActive = mutableStateOf(false)
    private var timerJob: Job? = null

    var isAutoSolving = mutableStateOf(false)
        private set
    private var autoSolveJob: Job? = null

    var stationBonusMoves = mutableIntStateOf(0)
        private set
    var trainBonusMoves = mutableIntStateOf(0)
        private set
    var boostersUsedInMatch = mutableIntStateOf(0)
        private set

    fun canUseBoosterQuota(): Boolean = boostersUsedInMatch.intValue < GamePreferences.MAX_BOOSTERS_PER_MATCH

    fun loadLevel(levelId: Int) {
        boostersUsedInMatch.intValue = 0
        val level = LevelDatabase.getLevel(levelId)
        currentLevel.value = level
        val stationMoves = GamePreferences.getStartingBonusMoves()
        val trainMoves = GamePreferences.getTrainBonusMoves()
        stationBonusMoves.intValue = stationMoves
        trainBonusMoves.intValue = trainMoves

        remainingMoves.value = level.maxMoves + stationMoves + trainMoves
        isVictory.value = false
        isGameOver.value = false
        isAutoSolving.value = false
        isSwapModeActive.value = false
        firstSwapCoord.value = null

        autoSolveJob?.cancel()
        timerJob?.cancel()
        val timeBonus = GamePreferences.getTrainTimeBonus() + GamePreferences.getClockBonusTime()
        val totalTime = if (level.timeLimitSeconds > 0) level.timeLimitSeconds + timeBonus else 0
        if (totalTime > 0) {
            remainingTimeSeconds.intValue = totalTime
            isTimerActive.value = true
            timerJob = viewModelScope.launch {
                while (remainingTimeSeconds.intValue > 0 && !isVictory.value && !isGameOver.value) {
                    delay(1000L)
                    remainingTimeSeconds.intValue--
                    if (remainingTimeSeconds.intValue <= 0 && !isVictory.value) {
                        isGameOver.value = true
                        isTimerActive.value = false
                        break
                    }
                }
            }
        } else {
            remainingTimeSeconds.intValue = 0
            isTimerActive.value = false
        }

        val newGrid = Array(level.gridWidth) { arrayOfNulls<Tile>(level.gridHeight) }
        level.tiles.forEach { tile ->
            newGrid[tile.x][tile.y] = tile
        }
        gridState.value = newGrid
        checkWinCondition(playAudio = false)
    }

    fun onTileClicked(x: Int, y: Int) {
        if (isVictory.value || isGameOver.value || isAutoSolving.value) return
        val tile = gridState.value[x][y] ?: return

        if (isSwapModeActive.value) {
            handleSwapClick(x, y)
            return
        }

        // Stations and obstacles cannot be rotated
        if (tile.kind == TileKind.StationDepot || tile.kind == TileKind.StationFlag || tile.kind == TileKind.Obstacle) return

        if (remainingMoves.value <= 0) {
            isGameOver.value = true
            return
        }

        remainingMoves.value -= 1
        MetroAudioManager.playClick()

        val newGrid = gridState.value.map { it.clone() }.toTypedArray()
        newGrid[x][y] = tile.copy(initialRot = tile.initialRot + 90)
        gridState.value = newGrid

        val won = checkWinCondition(playAudio = true)
        if (!won && remainingMoves.value <= 0) {
            isGameOver.value = true
        }
    }

    fun toggleSwapMode(): Boolean {
        if (isSwapModeActive.value) {
            MetroAudioManager.playTap()
            isSwapModeActive.value = false
            firstSwapCoord.value = null
            return true
        }
        if (!canUseBoosterQuota()) return false
        if (!GamePreferences.canAffordSwapBooster()) return false
        MetroAudioManager.playTap()
        isSwapModeActive.value = true
        firstSwapCoord.value = null
        return true
    }

    fun addMoves(count: Int): Boolean {
        if (!canUseBoosterQuota()) return false
        if (!GamePreferences.payForMovesBooster()) return false
        boostersUsedInMatch.intValue += 1
        MetroAudioManager.playBooster()
        remainingMoves.value += count
        if (isGameOver.value && remainingMoves.value > 0) {
            isGameOver.value = false
        }
        return true
    }

    fun solveLevelWithAnimation(
        delayPerStepMs: Long = 220L,
        scope: CoroutineScope = viewModelScope,
        onComplete: () -> Unit = {}
    ): Job? {
        if (isAutoSolving.value || isVictory.value) return null
        val level = currentLevel.value ?: return null

        isGameOver.value = false
        isAutoSolving.value = true
        isSwapModeActive.value = false
        firstSwapCoord.value = null
        timerJob?.cancel()
        isTimerActive.value = false

        autoSolveJob?.cancel()
        val job = scope.launch {
            for (y in 0 until level.gridHeight) {
                for (x in 0 until level.gridWidth) {
                    var tile = gridState.value[x][y] ?: continue
                    if (tile.kind == TileKind.StationDepot || tile.kind == TileKind.StationFlag || tile.kind == TileKind.Obstacle) continue

                    val targetNorm = (((tile.targetRot % 360) + 360) % 360)

                    val clicksNeeded = when (tile.kind) {
                        TileKind.Cross -> 0
                        TileKind.Straight -> {
                            val curNorm = (((tile.initialRot % 360) + 360) % 360)
                            if ((curNorm % 180) == (targetNorm % 180)) 0 else 1
                        }
                        else -> {
                            val curNorm = (((tile.initialRot % 360) + 360) % 360)
                            (((targetNorm - curNorm) % 360) + 360) % 360 / 90
                        }
                    }

                    for (c in 0 until clicksNeeded) {
                        tile = tile.copy(initialRot = tile.initialRot + 90)
                        val newGrid = gridState.value.map { it.clone() }.toTypedArray()
                        newGrid[x][y] = tile
                        gridState.value = newGrid
                        MetroAudioManager.playClick()
                        checkWinCondition(playAudio = false)
                        delay(delayPerStepMs)
                    }
                }
            }

            isAutoSolving.value = false
            checkWinCondition(playAudio = true)
            onComplete()
        }
        autoSolveJob = job
        return job
    }

    fun instantCompleteLevel() {
        val level = currentLevel.value ?: return
        autoSolveJob?.cancel()
        timerJob?.cancel()
        isTimerActive.value = false
        isAutoSolving.value = false
        isGameOver.value = false

        val newGrid = gridState.value.map { it.clone() }.toTypedArray()
        for (x in 0 until level.gridWidth) {
            for (y in 0 until level.gridHeight) {
                val t = newGrid[x][y] ?: continue
                newGrid[x][y] = t.copy(initialRot = t.targetRot)
            }
        }
        gridState.value = newGrid
        checkWinCondition(playAudio = true)
    }

    fun useExpressBooster(): Boolean {
        if (isVictory.value || isGameOver.value) return false
        val level = currentLevel.value ?: return false
        if (!canUseBoosterQuota()) return false
        if (!GamePreferences.canAffordExpressBooster()) return false
        val grid = gridState.value

        // Find a tile that needs rotating to match targetRot
        for (x in 0 until level.gridWidth) {
            for (y in 0 until level.gridHeight) {
                val tile = grid[x][y] ?: continue
                if (tile.kind == TileKind.StationDepot || tile.kind == TileKind.StationFlag || tile.kind == TileKind.Obstacle) continue

                val currentNorm = (((tile.initialRot % 360) + 360) % 360)
                val targetNorm = (((tile.targetRot % 360) + 360) % 360)

                // For straight tracks, 0 and 180, 90 and 270 are equivalent
                val isAlreadyCorrect = if (tile.kind == TileKind.Straight) {
                    (currentNorm % 180) == (targetNorm % 180)
                } else if (tile.kind == TileKind.Cross) {
                    true
                } else {
                    currentNorm == targetNorm
                }

                if (!isAlreadyCorrect) {
                    if (!GamePreferences.payForExpressBooster()) return false
                    boostersUsedInMatch.intValue += 1
                    MetroAudioManager.playBooster()
                    val newGrid = grid.map { it.clone() }.toTypedArray()
                    newGrid[x][y] = tile.copy(initialRot = tile.targetRot)
                    gridState.value = newGrid
                    checkWinCondition(playAudio = true)
                    return true
                }
            }
        }
        return false
    }

    fun getTileRouteColor(x: Int, y: Int): Color? {
        val coord = Pair(x, y)
        return when {
            coord in connectedBlueTiles.value -> LineCobalt
            coord in connectedOrangeTiles.value -> LineTangerine
            coord in connectedGreenTiles.value -> LineEmerald
            else -> null
        }
    }

    fun getCrossRouteColors(x: Int, y: Int): Pair<Color?, Color?> {
        val coord = Pair(x, y)
        val inBlue = coord in connectedBlueTiles.value
        val inOrange = coord in connectedOrangeTiles.value
        val inGreen = coord in connectedGreenTiles.value

        var vertColor: Color? = null
        var horizColor: Color? = null

        listOf(
            Triple(inBlue, connectedBlueTiles.value, LineCobalt),
            Triple(inOrange, connectedOrangeTiles.value, LineTangerine),
            Triple(inGreen, connectedGreenTiles.value, LineEmerald)
        ).forEach { (isActive, routeSet, color) ->
            if (isActive) {
                val hasVert = Pair(x, y - 1) in routeSet || Pair(x, y + 1) in routeSet
                val hasHoriz = Pair(x - 1, y) in routeSet || Pair(x + 1, y) in routeSet

                if (hasVert && !hasHoriz) {
                    vertColor = color
                } else if (hasHoriz && !hasVert) {
                    horizColor = color
                } else {
                    if (horizColor == null) horizColor = color
                    else if (vertColor == null) vertColor = color
                }
            }
        }
        return Pair(vertColor, horizColor)
    }

    private fun handleSwapClick(x: Int, y: Int) {
        val tile = gridState.value[x][y] ?: return
        if (tile.kind == TileKind.StationDepot || tile.kind == TileKind.StationFlag || tile.kind == TileKind.Obstacle) return

        val first = firstSwapCoord.value
        if (first == null) {
            MetroAudioManager.playTap()
            firstSwapCoord.value = Pair(x, y)
        } else {
            if (first == Pair(x, y)) {
                firstSwapCoord.value = null
                return
            }

            if (!canUseBoosterQuota()) {
                isSwapModeActive.value = false
                firstSwapCoord.value = null
                return
            }
            if (!GamePreferences.payForSwapBooster()) {
                isSwapModeActive.value = false
                firstSwapCoord.value = null
                return
            }
            boostersUsedInMatch.intValue += 1
            MetroAudioManager.playBooster()

            // Swap two tiles
            val newGrid = gridState.value.map { it.clone() }.toTypedArray()
            val tileA = newGrid[first.first][first.second]!!
            val tileB = newGrid[x][y]!!

            newGrid[first.first][first.second] = tileB.copy(x = first.first, y = first.second)
            newGrid[x][y] = tileA.copy(x = x, y = y)

            gridState.value = newGrid
            isSwapModeActive.value = false
            firstSwapCoord.value = null

            checkWinCondition(playAudio = true)
        }
    }

    fun checkWinCondition(playAudio: Boolean = false): Boolean {
        val level = currentLevel.value ?: return false
        val g = gridState.value
        val w = level.gridWidth
        val h = level.gridHeight

        val wasBlue = isBlueConnected.value
        val wasOrange = isOrangeConnected.value
        val wasGreen = isGreenConnected.value

        val blueRoute = if (level.quotaBlue > 0) Pathfinder.getConnectedRoute(g, w, h, LineColor.Blue) else emptySet()
        val orangeRoute = if (level.quotaOrange > 0) Pathfinder.getConnectedRoute(g, w, h, LineColor.Orange) else emptySet()
        val greenRoute = if (level.quotaGreen > 0) Pathfinder.getConnectedRoute(g, w, h, LineColor.Green) else emptySet()

        connectedBlueTiles.value = blueRoute.map { Pair(it.x, it.y) }.toSet()
        connectedOrangeTiles.value = orangeRoute.map { Pair(it.x, it.y) }.toSet()
        connectedGreenTiles.value = greenRoute.map { Pair(it.x, it.y) }.toSet()

        val blueOk = level.quotaBlue == 0 || blueRoute.isNotEmpty()
        val orangeOk = level.quotaOrange == 0 || orangeRoute.isNotEmpty()
        val greenOk = level.quotaGreen == 0 || greenRoute.isNotEmpty()

        val nowBlue = (level.quotaBlue > 0 && blueRoute.isNotEmpty())
        val nowOrange = (level.quotaOrange > 0 && orangeRoute.isNotEmpty())
        val nowGreen = (level.quotaGreen > 0 && greenRoute.isNotEmpty())

        isBlueConnected.value = nowBlue
        isOrangeConnected.value = nowOrange
        isGreenConnected.value = nowGreen

        var commuters = 0
        if (nowBlue) commuters += level.quotaBlue
        if (nowOrange) commuters += level.quotaOrange
        if (nowGreen) commuters += level.quotaGreen
        deliveredCommuters.value = commuters

        val allRoutesConnected = blueOk && orangeOk && greenOk

        if (allRoutesConnected && !isVictory.value) {
            timerJob?.cancel()
            isTimerActive.value = false
            GamePreferences.markLevelCleared(level.lineId)
            if (playAudio) {
                MetroAudioManager.playVictory()
            }
        } else if (playAudio) {
            val newlyConnected = (!wasBlue && nowBlue) || (!wasOrange && nowOrange) || (!wasGreen && nowGreen)
            if (newlyConnected) {
                MetroAudioManager.playLineConnected()
            }
        }

        if (allRoutesConnected) {
            timerJob?.cancel()
            isTimerActive.value = false
            isVictory.value = true
            return true
        }
        return false
    }

    override fun onCleared() {
        super.onCleared()
        autoSolveJob?.cancel()
        timerJob?.cancel()
    }
}
