package com.metrorush.game.model

enum class TileKind {
    Empty, Straight, Curve, Cross, Junction, Obstacle, StationDepot, StationFlag
}

enum class LineColor {
    None, Blue, Orange, Green
}

data class Tile(
    val x: Int,
    val y: Int,
    val kind: TileKind,
    val color: LineColor,
    val initialRot: Int,
    val targetRot: Int = 0,
    val icon: String = ""
)

data class LevelData(
    val lineId: Int,
    val lineName: String,
    val districtName: String,
    val gridWidth: Int,
    val gridHeight: Int,
    val maxMoves: Int,
    val targetCommuters: Int,
    val quotaBlue: Int,
    val quotaOrange: Int,
    val quotaGreen: Int,
    val timeLimitSeconds: Int = 0,
    val tiles: List<Tile>
)

data class StationUpgradeInfo(
    val id: String,
    val name: String,
    val perk: String,
    val currentLevel: Int,
    val maxLevel: Int,
    val upgradeCost: Int,
    val isMaxLevel: Boolean
)

data class TrainInfo(
    val id: String,
    val name: String,
    val perk: String,
    val color: androidx.compose.ui.graphics.Color,
    val tokenCost: Int,
    val isUnlocked: Boolean,
    val isEquipped: Boolean
)
