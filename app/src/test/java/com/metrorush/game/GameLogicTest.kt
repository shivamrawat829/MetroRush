package com.metrorush.game

import com.metrorush.game.logic.Pathfinder
import com.metrorush.game.model.GamePreferences
import com.metrorush.game.model.LevelDatabase
import com.metrorush.game.model.LineColor
import com.metrorush.game.model.Tile
import com.metrorush.game.model.TileKind
import com.metrorush.game.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLogicTest {

    @Test
    fun testLevel9TargetRotations() {
        val level = LevelDatabase.getLevel(9)
        val grid = Array(level.gridWidth) { arrayOfNulls<Tile>(level.gridHeight) }
        level.tiles.forEach { tile ->
            grid[tile.x][tile.y] = tile.copy(initialRot = tile.targetRot)
        }

        val blueConnected = Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Blue)
        val orangeConnected = Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Orange)
        val greenConnected = Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Green)

        println("Level 9 with targetRot: Blue=$blueConnected, Orange=$orangeConnected, Green=$greenConnected")
        assertTrue("Blue route should be connected", blueConnected)
        assertTrue("Orange route should be connected", orangeConnected)
        assertTrue("Green route should be connected", greenConnected)
    }

    @Test
    fun testAllLevelsIntegrityAndTargetRotations() {
        for (lvl in 7..16) {
            val level = LevelDatabase.getLevel(lvl)
            assertEquals("Level $lvl should have 25 tiles", 25, level.tiles.size)

            val grid = Array(level.gridWidth) { arrayOfNulls<Tile>(level.gridHeight) }
            var movesNeeded = 0
            level.tiles.forEach { tile ->
                grid[tile.x][tile.y] = tile.copy(initialRot = tile.targetRot)
                if (tile.kind != TileKind.StationDepot && tile.kind != TileKind.StationFlag && tile.kind != TileKind.Obstacle) {
                    val diff = (((tile.targetRot - tile.initialRot) % 360) + 360) % 360
                    movesNeeded += (diff / 90)
                }
            }

            println("Level $lvl: maxMoves=${level.maxMoves}, movesNeeded=$movesNeeded, quotaBlue=${level.quotaBlue}, quotaOrange=${level.quotaOrange}, quotaGreen=${level.quotaGreen}")
            assertTrue("Level $lvl maxMoves (${level.maxMoves}) should be >= movesNeeded ($movesNeeded)", level.maxMoves >= movesNeeded)

            val blue = if (level.quotaBlue > 0) Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Blue) else true
            val orange = if (level.quotaOrange > 0) Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Orange) else true
            val green = if (level.quotaGreen > 0) Pathfinder.isRouteConnected(grid, level.gridWidth, level.gridHeight, LineColor.Green) else true

            assertTrue("Level $lvl Blue route should be connected", blue)
            assertTrue("Level $lvl Orange route should be connected", orange)
            assertTrue("Level $lvl Green route should be connected", green)

            if (level.quotaBlue > 0) {
                val blueRoute = Pathfinder.getConnectedRoute(grid, level.gridWidth, level.gridHeight, LineColor.Blue)
                assertTrue("Level $lvl blue route should have tiles", blueRoute.isNotEmpty())
            }
            if (level.quotaOrange > 0) {
                val orangeRoute = Pathfinder.getConnectedRoute(grid, level.gridWidth, level.gridHeight, LineColor.Orange)
                assertTrue("Level $lvl orange route should have tiles", orangeRoute.isNotEmpty())
            }
            if (level.quotaGreen > 0) {
                val greenRoute = Pathfinder.getConnectedRoute(grid, level.gridWidth, level.gridHeight, LineColor.Green)
                assertTrue("Level $lvl green route should have tiles", greenRoute.isNotEmpty())
            }
        }
    }

    @Test
    fun testGameViewModelLifecycle() {
        val vm = GameViewModel()
        vm.loadLevel(9)

        assertNotNull(vm.currentLevel.value)
        assertEquals(9, vm.currentLevel.value?.lineId)
        val expectedMoves = vm.currentLevel.value!!.maxMoves + GamePreferences.getTrainBonusMoves(8, 8, 8)
        assertEquals(expectedMoves, vm.remainingMoves.value)
        assertFalse(vm.isVictory.value)
        assertFalse(vm.isGameOver.value)

        // Find a rotatable track tile
        val tile = vm.gridState.value[1][0]!!
        val oldRot = tile.initialRot
        val oldMoves = vm.remainingMoves.value

        vm.onTileClicked(1, 0)
        assertEquals(oldMoves - 1, vm.remainingMoves.value)
        assertEquals(oldRot + 90, vm.gridState.value[1][0]!!.initialRot)

        // Test Add Moves booster
        vm.addMoves(5)
        assertEquals(oldMoves + 4, vm.remainingMoves.value)

        // Test Express booster
        vm.useExpressBooster()
        // Check that tile routes and commuters update
        assertNotNull(vm.deliveredCommuters.value)
    }

    @Test
    fun testGameViewModelWinCondition() {
        val vm = GameViewModel()
        vm.loadLevel(9)

        // Rotate all tiles to targetRot
        val level = vm.currentLevel.value!!
        val newGrid = vm.gridState.value.map { it.clone() }.toTypedArray()
        for (x in 0 until level.gridWidth) {
            for (y in 0 until level.gridHeight) {
                val t = newGrid[x][y] ?: continue
                newGrid[x][y] = t.copy(initialRot = t.targetRot)
            }
        }
        vm.gridState.value = newGrid
        val won = vm.checkWinCondition()

        assertTrue("Should win when all target rotations are applied", won)
        assertTrue("isVictory should be true", vm.isVictory.value)
        assertTrue("Blue should be connected", vm.isBlueConnected.value)
        assertTrue("Orange should be connected", vm.isOrangeConnected.value)
        assertTrue("Green should be connected", vm.isGreenConnected.value)
        assertEquals(24, vm.deliveredCommuters.value)
    }

    @Test
    fun testProgressionUnlocking() {
        GamePreferences.resetProgress()

        assertEquals(7, GamePreferences.getCurrentActiveLevel())
        assertTrue(GamePreferences.isLevelUnlocked(7))
        assertFalse(GamePreferences.isLevelUnlocked(8))
        assertFalse(GamePreferences.isLevelCleared(7))
        assertEquals(0, GamePreferences.getTotalStars())

        // Clear level 7
        GamePreferences.markLevelCleared(7)
        assertTrue(GamePreferences.isLevelCleared(7))
        assertTrue(GamePreferences.isLevelUnlocked(8))
        assertFalse(GamePreferences.isLevelUnlocked(9))
        assertEquals(8, GamePreferences.getCurrentActiveLevel())
        assertEquals(3, GamePreferences.getTotalStars())

        // Clear level 8
        GamePreferences.markLevelCleared(8)
        assertTrue(GamePreferences.isLevelCleared(8))
        assertTrue(GamePreferences.isLevelUnlocked(9))
        assertEquals(9, GamePreferences.getCurrentActiveLevel())
        assertEquals(6, GamePreferences.getTotalStars())
    }

    @Test
    fun testStationUpgradesAndCoins() {
        GamePreferences.resetProgress()

        val initialCoins = GamePreferences.metroCoins.intValue
        val upgrades = GamePreferences.getStationUpgrades()
        assertEquals(4, upgrades.size)

        val turnstiles = upgrades.first { it.id == "turnstiles" }
        assertEquals(1, turnstiles.currentLevel)
        assertEquals(300, turnstiles.upgradeCost)
        assertFalse(turnstiles.isMaxLevel)

        // Upgrade turnstiles
        val success = GamePreferences.upgradeStation("turnstiles")
        assertTrue("Should successfully upgrade turnstiles", success)
        assertEquals(initialCoins - 300, GamePreferences.metroCoins.intValue)
        assertEquals(2, GamePreferences.getUpgradeLevel("turnstiles"))
        assertEquals(1.15f, GamePreferences.getCoinMultiplier(), 0.01f)

        // Upgrade signal tower
        assertEquals(0, GamePreferences.getStartingBonusMoves())
        GamePreferences.upgradeStation("signal_tower")
        assertEquals(1, GamePreferences.getStartingBonusMoves())

        // Clear level awards coins and tokens
        val coinsBefore = GamePreferences.metroCoins.intValue
        val tokensBefore = GamePreferences.transitTokens.intValue
        GamePreferences.markLevelCleared(9)
        assertTrue(GamePreferences.metroCoins.intValue > coinsBefore)
        assertEquals(tokensBefore + 1, GamePreferences.transitTokens.intValue)
    }

    @Test
    fun testProgressionBeyondLevel21() {
        GamePreferences.resetProgress()

        // Clear up through level 21
        for (lvl in 7..21) {
            GamePreferences.markLevelCleared(lvl)
        }

        assertTrue("Level 21 should be cleared", GamePreferences.isLevelCleared(21))
        assertTrue("Level 22 should now be unlocked!", GamePreferences.isLevelUnlocked(22))
        assertEquals("Active level should be 22", 22, GamePreferences.getCurrentActiveLevel())

        // Clear levels 22 through 50
        for (lvl in 22..50) {
            assertTrue("Level $lvl should be unlocked", GamePreferences.isLevelUnlocked(lvl))
            GamePreferences.markLevelCleared(lvl)
            assertTrue("Level $lvl should be cleared", GamePreferences.isLevelCleared(lvl))
        }

        assertEquals("Total stars for 44 levels", 44 * 3, GamePreferences.getTotalStars())
        assertEquals(50, GamePreferences.highestUnlockedLevel.intValue)
    }
}
