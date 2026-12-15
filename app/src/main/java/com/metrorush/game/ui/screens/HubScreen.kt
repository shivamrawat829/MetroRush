package com.metrorush.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrorush.game.audio.MetroAudioManager
import com.metrorush.game.model.GamePreferences
import com.metrorush.game.model.LevelDatabase
import com.metrorush.game.playgames.PlayGamesManager
import com.metrorush.game.ui.theme.*

@Composable
fun HubScreen(onPlayLevel: (Int) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceLowest,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { MetroAudioManager.playTap(); selectedTab = 0 },
                    icon = { Icon(Icons.Default.Map, contentDescription = "Map") },
                    label = { Text("Map", fontWeight = FontWeight.Bold) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { MetroAudioManager.playTap(); selectedTab = 1 },
                    icon = { Icon(Icons.Default.Domain, contentDescription = "Stations") },
                    label = { Text("Stations", fontWeight = FontWeight.Bold) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { MetroAudioManager.playTap(); selectedTab = 2 },
                    icon = { Icon(Icons.Default.DirectionsSubway, contentDescription = "Fleet") },
                    label = { Text("Fleet", fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SurfaceLow)
                .padding(innerPadding)
        ) {
            // Top HUD Bar: Tickets, Coins, Tokens
            TopHUD()

            when (selectedTab) {
                0 -> MapTabContent(onPlayLevel = onPlayLevel)
                1 -> StationsTabContent()
                2 -> FleetTabContent()
            }
        }
    }
}

@Composable
fun TopHUD() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceLowest)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Tickets Pill (Commuter Passes)
        HudPill(
            icon = Icons.Default.ConfirmationNumber,
            text = "${GamePreferences.tickets.intValue}/${GamePreferences.maxTickets.intValue}",
            color = LineCobalt
        )
        // Coins Pill (Metro Coins $)
        HudPill(
            icon = Icons.Default.MonetizationOn,
            text = String.format("%,d", GamePreferences.metroCoins.intValue),
            color = LineTangerine
        )
        // Tokens Pill (Transit Tokens)
        HudPill(
            icon = Icons.Default.Token,
            text = "${GamePreferences.transitTokens.intValue}",
            color = LineEmerald
        )

        // Actions Group: Leaderboard & Audio
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val context = LocalContext.current
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(SurfaceLow)
                    .border(1.dp, OutlineVariant, CircleShape)
                    .clickable {
                        MetroAudioManager.playTap()
                        (context as? Activity)?.let { PlayGamesManager.showLeaderboards(it) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Leaderboard,
                    contentDescription = "Leaderboard",
                    tint = LineTangerine,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Audio Mute Toggle Button
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(SurfaceLow)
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
}

@Composable
fun HudPill(icon: ImageVector, text: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(SurfaceLow)
            .border(1.dp, OutlineVariant, CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnSurface)
    }
}

@Composable
fun MapTabContent(onPlayLevel: (Int) -> Unit) {
    val scrollState = rememberScrollState()
    val activeLevelId = GamePreferences.getCurrentActiveLevel()
    val activeLevelData = LevelDatabase.getLevel(activeLevelId)
    val totalStars = GamePreferences.getTotalStars()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Title & District Header
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = "Metro Rush", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = OnSurface)
            Text(text = "Midtown Manhattan Transit Authority", fontSize = 12.sp, color = OnSurfaceVariant)
        }

        // Hero Card: Current Active Level
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceLowest)
                .border(1.dp, OutlineVariant, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeLevelData.lineName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Text(
                        text = "Line $activeLevelId",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                }

                Text(
                    text = "${activeLevelData.districtName} · Connect all transit depots to destination flags across the grid before moves run out.",
                    fontSize = 12.sp,
                    color = OnSurfaceVariant
                )

                Button(
                    onClick = {
                        MetroAudioManager.playTap()
                        onPlayLevel(activeLevelId)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Play Line $activeLevelId", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Route Milestone Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceLowest)
                .border(1.dp, OutlineVariant, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ROUTE MILESTONES",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurfaceVariant
                    )
                    val maxPossibleStars = (GamePreferences.MAX_LEVEL - GamePreferences.FIRST_LEVEL + 1) * 3
                    Text(
                        text = "$totalStars / $maxPossibleStars Stars",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = LineCobalt
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (levelId in GamePreferences.FIRST_LEVEL..GamePreferences.MAX_LEVEL) {
                        val isCleared = GamePreferences.isLevelCleared(levelId)
                        val isUnlocked = GamePreferences.isLevelUnlocked(levelId)
                        val isActive = levelId == activeLevelId

                        val bgCol = when {
                            isActive -> PrimaryBlue
                            isCleared -> Color(0xFFF0FDF4)
                            else -> SurfaceLow
                        }
                        val borderCol = when {
                            isActive -> Color.Transparent
                            isCleared -> SuccessGreen
                            else -> OutlineVariant
                        }
                        val txtCol = when {
                            isActive -> Color.White
                            isCleared -> SuccessGreen
                            else -> OnSurfaceVariant.copy(alpha = 0.40f)
                        }

                        val itemModifier = Modifier
                            .size(width = 68.dp, height = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bgCol)
                            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                            .then(
                                if (isUnlocked) {
                                    Modifier.clickable {
                                        MetroAudioManager.playTap()
                                        onPlayLevel(levelId)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(4.dp)

                        Column(
                            modifier = itemModifier,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "$levelId",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = txtCol
                            )
                            Text(
                                text = when {
                                    isCleared -> "Cleared ✓"
                                    isActive -> "Active"
                                    !isUnlocked -> "Locked"
                                    levelId == GamePreferences.MAX_LEVEL -> "Summit ⏱"
                                    levelId >= 42 -> "Rush 49 ⏱"
                                    levelId >= 37 -> "49 Tiles"
                                    levelId >= 32 -> "42 Tiles ⏱"
                                    levelId >= 27 -> "Rush ⏱"
                                    levelId >= 22 -> "35 Tiles"
                                    else -> "Ready"
                                },
                                fontSize = 8.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = txtCol
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StationsTabContent() {
    val upgrades = GamePreferences.getStationUpgrades()
    val availableCoins = GamePreferences.metroCoins.intValue

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = "Station Landmarks", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = OnSurface)
            Text(
                text = "Upgrade transit facilities using Metro Coins earned from clearing district lines.",
                fontSize = 12.sp,
                color = OnSurfaceVariant
            )
        }

        // Available Funds Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceLowest)
                .border(1.dp, OutlineVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MonetizationOn,
                    contentDescription = null,
                    tint = LineTangerine,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(text = "Available Coins", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OnSurfaceVariant)
                    Text(
                        text = String.format("%,d", availableCoins),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnSurface
                    )
                }
            }

            Text(
                text = "Earn coins by clearing lines!",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = PrimaryBlue
            )
        }

        upgrades.forEach { info ->
            val canAfford = availableCoins >= info.upgradeCost && !info.isMaxLevel
            val levelText = if (info.isMaxLevel) "Max Lv." else "Lv. ${info.currentLevel}/${info.maxLevel}"
            val buttonLabel = when {
                info.isMaxLevel -> "✓ Maxed"
                canAfford -> "Upgrade · ${info.upgradeCost} $"
                else -> "${info.upgradeCost} $"
            }

            StationUpgradeCard(
                title = info.name,
                perk = info.perk,
                level = levelText,
                buttonText = buttonLabel,
                enabled = canAfford,
                completed = info.isMaxLevel,
                onUpgrade = {
                    if (GamePreferences.upgradeStation(info.id)) {
                        MetroAudioManager.playBooster()
                    }
                }
            )
        }
    }
}

@Composable
fun StationUpgradeCard(
    title: String,
    perk: String,
    level: String,
    buttonText: String,
    enabled: Boolean,
    completed: Boolean,
    onUpgrade: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceLowest)
            .border(1.dp, OutlineVariant, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceLow)
                .border(1.dp, OutlineVariant, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Domain, contentDescription = null, tint = LineCobalt, modifier = Modifier.size(24.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(text = "$title · $level", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnSurface)
            Text(text = perk, fontSize = 11.sp, color = OnSurfaceVariant)
        }

        Button(
            onClick = onUpgrade,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryBlue,
                disabledContainerColor = if (completed) SuccessGreen else SurfaceContainer,
                disabledContentColor = if (completed) Color.White else OnSurfaceVariant
            ),
            shape = CircleShape,
            modifier = Modifier.height(38.dp)
        ) {
            Text(text = buttonText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun FleetTabContent() {
    val trains = GamePreferences.getTrains()
    val availableTokens = GamePreferences.transitTokens.intValue

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = "Transit Fleet", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = OnSurface)
            Text(
                text = "Unlock and equip high-speed trains using Transit Tokens earned from completing routes.",
                fontSize = 12.sp,
                color = OnSurfaceVariant
            )
        }

        // Available Tokens Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceLowest)
                .border(1.dp, OutlineVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Token,
                    contentDescription = null,
                    tint = LineEmerald,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(text = "Available Tokens", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OnSurfaceVariant)
                    Text(
                        text = "$availableTokens Tokens",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnSurface
                    )
                }
            }

            Text(
                text = "Earned on line clears!",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = LineEmerald
            )
        }

        trains.forEach { train ->
            val buttonText = when {
                train.isEquipped -> "✓ Active"
                train.isUnlocked -> "Equip"
                availableTokens >= train.tokenCost -> "Unlock · ${train.tokenCost} 🪙"
                else -> "${train.tokenCost} Tokens"
            }

            val isActionEnabled = when {
                train.isEquipped -> false
                train.isUnlocked -> true
                else -> availableTokens >= train.tokenCost
            }

            TrainCard(
                name = train.name,
                perk = train.perk,
                color = train.color,
                buttonText = buttonText,
                isEquipped = train.isEquipped,
                isUnlocked = train.isUnlocked,
                isActionEnabled = isActionEnabled,
                onAction = {
                    if (train.isUnlocked) {
                        MetroAudioManager.playTap()
                        GamePreferences.equipTrain(train.id)
                    } else {
                        if (GamePreferences.unlockTrain(train.id)) {
                            MetroAudioManager.playBooster()
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun TrainCard(
    name: String,
    perk: String,
    color: Color,
    buttonText: String,
    isEquipped: Boolean,
    isUnlocked: Boolean,
    isActionEnabled: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceLowest)
            .border(
                width = if (isEquipped) 2.dp else 1.dp,
                color = if (isEquipped) color else OutlineVariant,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.12f))
                .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.DirectionsSubway, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(text = name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnSurface)
            Text(text = perk, fontSize = 11.sp, color = OnSurfaceVariant)
        }

        Button(
            onClick = onAction,
            enabled = isActionEnabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (!isUnlocked) LineTangerine else PrimaryBlue,
                disabledContainerColor = if (isEquipped) SuccessGreen else SurfaceContainer,
                disabledContentColor = if (isEquipped) Color.White else OnSurfaceVariant
            ),
            shape = CircleShape,
            modifier = Modifier.height(38.dp)
        ) {
            Text(text = buttonText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
