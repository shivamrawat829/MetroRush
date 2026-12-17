package com.metrorush.game

import com.metrorush.game.logic.Pathfinder
import com.metrorush.game.model.LevelDatabase
import com.metrorush.game.model.LineColor
import com.metrorush.game.model.Tile
import com.metrorush.game.model.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteInspectionTest {

    @Test
    fun testColoredTilesInAllLevels() {
        for (lvl in 7..50) {
            val level = LevelDatabase.getLevel(lvl)

            if (lvl in 17..21) {
                assertEquals("Level $lvl must have exactly 30 tiles", 30, level.tiles.size)
                assertEquals(5, level.gridWidth)
                assertEquals(6, level.gridHeight)
            } else if (lvl in 22..31) {
                assertEquals("Level $lvl must have exactly 35 tiles", 35, level.tiles.size)
                assertEquals(5, level.gridWidth)
                assertEquals(7, level.gridHeight)
            } else if (lvl in 32..36) {
                assertEquals("Level $lvl must have exactly 42 tiles", 42, level.tiles.size)
                assertEquals(6, level.gridWidth)
                assertEquals(7, level.gridHeight)
            } else if (lvl >= 37) {
                assertEquals("Level $lvl must have exactly 49 tiles", 49, level.tiles.size)
                assertEquals(7, level.gridWidth)
                assertEquals(7, level.gridHeight)
            }

            if (lvl in 27..36 || lvl >= 42) {
                assertTrue("Level $lvl should have active time limit", level.timeLimitSeconds > 0)
            } else {
                assertEquals("Level $lvl should not have time limit", 0, level.timeLimitSeconds)
            }

            val blueCount = level.tiles.count { it.color == LineColor.Blue }
            val orangeCount = level.tiles.count { it.color == LineColor.Orange }
            val greenCount = level.tiles.count { it.color == LineColor.Green }

            println("Level $lvl (${level.gridWidth}x${level.gridHeight}=${level.tiles.size} tiles, timer=${level.timeLimitSeconds}s) colors: Blue=$blueCount, Orange=$orangeCount, Green=$greenCount")

            if (level.quotaBlue > 0) {
                assertTrue("Level $lvl should have blue tiles", blueCount > 0)
            }
            if (level.quotaOrange > 0) {
                assertTrue("Level $lvl should have orange tiles", orangeCount > 0)
            }
            if (level.quotaGreen > 0) {
                assertTrue("Level $lvl should have green tiles", greenCount > 0)
            }

            // Test connectivity with these colored tiles at targetRot
            val grid = Array(level.gridWidth) { arrayOfNulls<Tile>(level.gridHeight) }
            var movesNeeded = 0
            level.tiles.forEach { tile ->
                grid[tile.x][tile.y] = tile.copy(initialRot = tile.targetRot)
                if (tile.kind != TileKind.StationDepot && tile.kind != TileKind.StationFlag && tile.kind != TileKind.Obstacle) {
                    val tileMoves = when (tile.kind) {
                        TileKind.Cross -> 0
                        TileKind.Straight -> {
                            val c1 = (((tile.targetRot - tile.initialRot) % 360) + 360) % 360 / 90
                            val c2 = ((((tile.targetRot + 180) - tile.initialRot) % 360) + 360) % 360 / 90
                            minOf(c1, c2)
                        }
                        else -> (((tile.targetRot - tile.initialRot) % 360) + 360) % 360 / 90
                    }
                    movesNeeded += tileMoves
                }
            }

            assertTrue("Level $lvl maxMoves (${level.maxMoves}) should be >= movesNeeded ($movesNeeded)", level.maxMoves >= movesNeeded)
            assertTrue("Level $lvl maxMoves (${level.maxMoves}) should be challenging and tightly balanced (movesNeeded=$movesNeeded)", level.maxMoves <= movesNeeded + 6)

            val blueOk = if (level.quotaBlue > 0) Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Blue) else true
            val orangeOk = if (level.quotaOrange > 0) Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Orange) else true
            val greenOk = if (level.quotaGreen > 0) Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Green) else true

            assertTrue("Level $lvl Blue route connects", blueOk)
            assertTrue("Level $lvl Orange route connects", orangeOk)
            assertTrue("Level $lvl Green route connects", greenOk)
        }
    }
}
