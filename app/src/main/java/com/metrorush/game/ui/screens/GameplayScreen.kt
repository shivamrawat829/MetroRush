package com.metrorush.game.ui.screens

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import com.metrorush.game.ads.AdManager
import com.metrorush.game.audio.MetroAudioManager
import com.metrorush.game.model.GamePreferences
import com.metrorush.game.playgames.PlayGamesManager
import com.metrorush.game.playgames.findActivity
import com.metrorush.game.ui.components.TileView
import com.metrorush.game.ui.theme.*
import com.metrorush.game.viewmodel.GameViewModel

@Composable
fun GameplayScreen(viewModel: GameViewModel, onBack: () -> Unit) {
    val level = viewModel.currentLevel.value ?: return
    val grid = viewModel.gridState.value
    val moves = viewModel.remainingMoves.value
    val context = LocalContext.current

    LaunchedEffect(viewModel.isVictory.value) {
        if (viewModel.isVictory.value) {
            context.findActivity()?.let { act ->
                PlayGamesManager.syncScores(act)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceLow)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Top In-Game Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular Cross Button to return to Hub
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SurfaceLowest)
                    .border(1.dp, OutlineVariant, CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Exit Game",
                    tint = OnSurface,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Line & Moves Pill
            Row(
                modifier = Modifier
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(SurfaceLowest)
                    .border(1.dp, OutlineVariant, CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "LINE ${level.lineId}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
                Text(text = "·", color = OutlineVariant)
                Text(
                    text = "$moves",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (moves <= 3) LineCrimson else PrimaryBlue
                )
                Text(
                    text = "MOVES",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSurfaceVariant
                )

                val trainBonus = viewModel.trainBonusMoves.intValue
                val stationBonus = viewModel.stationBonusMoves.intValue
                if (trainBonus > 0 || stationBonus > 0) {
                    val perkColor = GamePreferences.getEquippedTrainInfo().color
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(perkColor.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "+${trainBonus + stationBonus}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = perkColor
                        )
                    }
                }
            }

            // Delivered Commuters, Rush Timer & Sound Toggle Pill Group
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (level.timeLimitSeconds > 0) {
                    val secs = viewModel.remainingTimeSeconds.intValue
                    val isUrgent = secs <= 15
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(if (isUrgent) LineCrimson.copy(alpha = 0.18f) else SurfaceLowest)
                            .border(1.dp, if (isUrgent) LineCrimson else OutlineVariant, CircleShape)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Timer",
                            tint = if (isUrgent) LineCrimson else PrimaryBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = String.format("%02d:%02d", secs / 60, secs % 60),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isUrgent) LineCrimson else OnSurface
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(if (viewModel.isVictory.value) SuccessGreen else PrimaryBlue)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${viewModel.deliveredCommuters.value}/${level.targetCommuters}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SurfaceLowest)
                        .border(1.dp, OutlineVariant, CircleShape)
                        .clickable { MetroAudioManager.toggleMute() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (MetroAudioManager.isMuted.value) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Toggle Audio",
                        tint = if (MetroAudioManager.isMuted.value) OnSurfaceVariant else PrimaryBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // 2. Line Objectives Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val objectives = listOf(
                Triple("Blue", LineCobalt, viewModel.isBlueConnected.value to level.quotaBlue),
                Triple("Orange", LineTangerine, viewModel.isOrangeConnected.value to level.quotaOrange),
                Triple("Green", LineEmerald, viewModel.isGreenConnected.value to level.quotaGreen)
            )

            objectives.forEach { (name, color, pair) ->
                val (isConnected, quota) = pair
                if (quota > 0) {
                    val badgeBg = if (isConnected) color.copy(alpha = 0.15f) else SurfaceLowest
                    val badgeBorder = if (isConnected) color else OutlineVariant
                    val textColor = if (isConnected) color else OnSurface

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(badgeBg)
                            .border(1.dp, badgeBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Text(text = name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                        }
                        Text(
                            text = if (isConnected) "$quota/$quota ✓" else "0/$quota",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isConnected) color else OnSurfaceVariant
                        )
                    }
                }
            }
        }

        // 3. Responsive Board Card with 5x5 Grid
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceLowest)
                .border(1.dp, OutlineVariant, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Card Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (viewModel.isAutoSolving.value)
                            "⚡ Dispatcher auto-solving route solution..."
                        else if (viewModel.isSwapModeActive.value)
                            "Tap 2 tiles to swap positions"
                        else
                            "Tap track tile to rotate 90°",
                        fontSize = 11.sp,
                        fontWeight = if (viewModel.isSwapModeActive.value || viewModel.isAutoSolving.value) FontWeight.Bold else FontWeight.Normal,
                        color = if (viewModel.isAutoSolving.value) LineTangerine else if (viewModel.isSwapModeActive.value) PrimaryBlue else OnSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .height(24.dp)
                            .clip(CircleShape)
                            .background(if (viewModel.isAutoSolving.value) LineTangerine else if (moves <= 3) LineCrimson else SuccessGreen)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (viewModel.isAutoSolving.value) "● Solving" else if (moves <= 3) "● Rush!" else "● On Time",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // Grid Tray - Fixed Outer Container Size (Aspect ratio 1:1)
                // Same size for 25-tile, 30-tile, 35-tile, 42-tile, and 49-tile grids: tiles are compressed to fit inside.
                val isCompact = level.gridHeight > 5 || level.gridWidth > 5
                val gridSpacing = if (level.gridWidth >= 7 || level.gridHeight >= 7) 2.5.dp else if (level.gridWidth >= 6) 3.dp else if (level.gridHeight == 6) 4.dp else 5.dp
                val gridAspect = level.gridWidth.toFloat() / level.gridHeight.toFloat()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceLow)
                        .padding(if (level.gridWidth >= 7 || level.gridHeight >= 7) 5.dp else if (level.gridWidth >= 6) 6.dp else 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(gridAspect),
                        verticalArrangement = Arrangement.spacedBy(gridSpacing)
                    ) {
                        for (y in 0 until level.gridHeight) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(gridSpacing)
                            ) {
                                for (x in 0 until level.gridWidth) {
                                    val tile = grid[x][y]
                                    val isSelected = viewModel.firstSwapCoord.value == Pair(x, y)
                                    val routeColor = viewModel.getTileRouteColor(x, y)
                                    val (crossVert, crossHoriz) = if (tile?.kind == com.metrorush.game.model.TileKind.Cross) {
                                        viewModel.getCrossRouteColors(x, y)
                                    } else {
                                        Pair(null, null)
                                    }
                                    TileView(
                                        tile = tile,
                                        isSelected = isSelected,
                                        routeColor = routeColor,
                                        crossVertColor = crossVert,
                                        crossHorizColor = crossHoriz,
                                        isCompact = isCompact,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    ) {
                                        viewModel.onTileClicked(x, y)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Boosters Bottom Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val boosters = listOf(
                Triple("Swap", Icons.Default.SwapHoriz, viewModel.isSwapModeActive.value),
                Triple("Express", Icons.Default.FastForward, false),
                Triple("+5 Moves", Icons.Default.Add, false)
            )
            val boosterCosts = listOf(
                "${GamePreferences.BOOSTER_SWAP_TOKEN_COST} Token",
                "${GamePreferences.BOOSTER_EXPRESS_COIN_COST} $",
                "${GamePreferences.BOOSTER_MOVES_COIN_COST} $"
            )

            boosters.forEachIndexed { idx, (label, icon, active) ->
                val bgCol = if (active) LineCobalt else SurfaceLowest
                val txtCol = if (active) Color.White else OnSurface

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgCol)
                        .border(1.dp, if (active) Color.Transparent else OutlineVariant, RoundedCornerShape(12.dp))
                        .clickable {
                            val ok = when (idx) {
                                0 -> viewModel.toggleSwapMode()
                                1 -> viewModel.useExpressBooster()
                                else -> viewModel.addMoves(5)
                            }
                            if (!ok) {
                                val msg = if (!viewModel.canUseBoosterQuota()) {
                                    "Booster limit reached (${GamePreferences.MAX_BOOSTERS_PER_MATCH} per match)"
                                } else when (idx) {
                                    0 -> "Need ${GamePreferences.BOOSTER_SWAP_TOKEN_COST} Transit Token to swap"
                                    1 -> if (GamePreferences.canAffordExpressBooster()) "All tiles are already aligned"
                                         else "Need ${GamePreferences.BOOSTER_EXPRESS_COIN_COST} Metro Coins to use Express"
                                    else -> "Need ${GamePreferences.BOOSTER_MOVES_COIN_COST} Metro Coins for +5 Moves"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = txtCol,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = txtCol)
                        Text(text = boosterCosts[idx], fontSize = 9.sp, color = txtCol.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }

    // Victory Dialog
    if (viewModel.isVictory.value) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Line Cleared!", fontWeight = FontWeight.Bold, color = SuccessGreen) },
            text = { Text("All transit routes successfully connected to destination flags!") },
            confirmButton = {
                val act = context.findActivity()
                if (level.lineId < GamePreferences.MAX_LEVEL) {
                    Button(
                        onClick = {
                            MetroAudioManager.playTap()
                            if (act != null) {
                                AdManager.onLevelCleared(act) {
                                    viewModel.loadLevel(level.lineId + 1)
                                }
                            } else {
                                viewModel.loadLevel(level.lineId + 1)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Text("Next Line")
                    }
                } else {
                    Button(onClick = {
                        MetroAudioManager.playTap()
                        if (act != null) {
                            AdManager.onLevelCleared(act) {
                                onBack()
                            }
                        } else {
                            onBack()
                        }
                    }) {
                        Text("Return to Hub")
                    }
                }
            },
            dismissButton = {
                val act = context.findActivity()
                OutlinedButton(onClick = {
                    MetroAudioManager.playTap()
                    if (act != null) {
                        AdManager.onLevelCleared(act) {
                            onBack()
                        }
                    } else {
                        onBack()
                    }
                }) {
                    Text("Map Hub")
                }
            }
        )
    }

    // Game Over Dialog
    if (viewModel.isGameOver.value && !viewModel.isVictory.value && !viewModel.isAutoSolving.value) {
        val isTimedOut = level.timeLimitSeconds > 0 && viewModel.remainingTimeSeconds.intValue <= 0
        val coins = GamePreferences.metroCoins.intValue
        val canAffordSolution = GamePreferences.canAffordSolutionAnimation()
        val canAffordInstant = GamePreferences.canAffordInstantClear()

        AlertDialog(
            onDismissRequest = {},
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = LineCrimson
                    )
                    Text(
                        text = if (isTimedOut) "Time's Up!" else "Out of Moves",
                        fontWeight = FontWeight.Bold,
                        color = LineCrimson
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isTimedOut)
                            "Train departure schedule expired before all transit lines were connected!"
                        else
                            "You ran out of moves before completing the district route."
                    )

                    // Metro Coins Balance Pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceLow)
                            .border(1.dp, OutlineVariant, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MonetizationOn,
                            contentDescription = null,
                            tint = LineTangerine,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Balance: $coins Metro Coins ($)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                    }

                    HorizontalDivider(color = OutlineVariant)

                    Text(
                        text = "Dispatcher Assistance:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OnSurfaceVariant
                    )

                    // Priority 1: Watch Solution Animation
                    Button(
                        onClick = {
                            if (GamePreferences.payForSolutionAnimation()) {
                                MetroAudioManager.playBooster()
                                viewModel.solveLevelWithAnimation()
                            }
                        },
                        enabled = canAffordSolution,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                            disabledContainerColor = SurfaceLow
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Watch Solution (-$${GamePreferences.SOLUTION_ANIMATION_COST})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    // Priority 2: Auto-Complete Level
                    OutlinedButton(
                        onClick = {
                            if (GamePreferences.payForInstantClear()) {
                                MetroAudioManager.playBooster()
                                viewModel.instantCompleteLevel()
                            }
                        },
                        enabled = canAffordInstant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Instant Complete (-$${GamePreferences.INSTANT_CLEAR_COST})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    MetroAudioManager.playTap()
                    viewModel.loadLevel(level.lineId)
                }) {
                    Text("Retry Level")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    MetroAudioManager.playTap()
                    onBack()
                }) {
                    Text("Exit to Map")
                }
            }
        )
    }
}
