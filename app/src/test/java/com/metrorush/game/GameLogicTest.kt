package com.metrorush.game

import com.metrorush.game.logic.Pathfinder
import com.metrorush.game.model.GamePreferences
import com.metrorush.game.model.LevelDatabase
import com.metrorush.game.model.LineColor
import com.metrorush.game.model.Tile
import com.metrorush.game.model.TileKind
import com.metrorush.game.viewmodel.GameViewModel
import kotlinx.coroutines.runBlocking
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

            println("Level $lvl: maxMoves=${level.maxMoves}, movesNeeded=$movesNeeded, quotaBlue=${level.quotaBlue}, quotaOrange=${level.quotaOrange}, quotaGreen=${level.quotaGreen}")
            assertTrue("Level $lvl maxMoves (${level.maxMoves}) should be >= movesNeeded ($movesNeeded)", level.maxMoves >= movesNeeded)
            assertTrue("Level $lvl maxMoves (${level.maxMoves}) should be challenging and tightly balanced (movesNeeded=$movesNeeded)", level.maxMoves <= movesNeeded + 4)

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
    fun testTrainPerksAndEquip() {
        GamePreferences.resetProgress()

        // Cobalt default gives 0 bonus moves
        assertEquals(0, GamePreferences.getTrainBonusMoves())

        // Unlock and equip Orange Sprinter
        GamePreferences.transitTokens.intValue = 20
        assertTrue(GamePreferences.unlockTrain("orange"))
        assertEquals(2, GamePreferences.getTrainBonusMoves())

        val vm = GameViewModel()
        vm.loadLevel(9)
        assertEquals(vm.currentLevel.value!!.maxMoves + 2, vm.remainingMoves.value)
        assertEquals(2, vm.trainBonusMoves.intValue)

        // Unlock and equip Golden Metro Master
        assertTrue(GamePreferences.unlockTrain("golden"))
        assertEquals(4, GamePreferences.getTrainBonusMoves())
        assertEquals(1.40f, GamePreferences.getTrainCoinBonus(), 0.01f)

        vm.loadLevel(9)
        assertEquals(vm.currentLevel.value!!.maxMoves + 4, vm.remainingMoves.value)
        assertEquals(4, vm.trainBonusMoves.intValue)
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

        assertEquals(0, GamePreferences.metroCoins.intValue)
        assertEquals(0, GamePreferences.transitTokens.intValue)

        val upgrades = GamePreferences.getStationUpgrades()
        assertEquals(4, upgrades.size)

        val turnstiles = upgrades.first { it.id == "turnstiles" }
        assertEquals(1, turnstiles.currentLevel)
        assertEquals(300, turnstiles.upgradeCost)
        assertFalse(turnstiles.isMaxLevel)

        // Cannot afford with 0 coins
        assertFalse("Should fail upgrade with 0 coins", GamePreferences.upgradeStation("turnstiles"))

        // Add coins to test upgrade
        GamePreferences.metroCoins.intValue = 1000
        val success = GamePreferences.upgradeStation("turnstiles")
        assertTrue("Should successfully upgrade turnstiles", success)
        assertEquals(700, GamePreferences.metroCoins.intValue)
        assertEquals(2, GamePreferences.getUpgradeLevel("turnstiles"))
        assertEquals(1.15f, GamePreferences.getCoinMultiplier(), 0.01f)

        // Upgrade signal tower
        assertEquals(0, GamePreferences.getStartingBonusMoves())
        GamePreferences.upgradeStation("signal_tower")
        assertEquals(1, GamePreferences.getStartingBonusMoves())

        // Upgrade concourse clock
        assertEquals(0, GamePreferences.getClockBonusTime())
        GamePreferences.metroCoins.intValue = 1000
        GamePreferences.upgradeStation("concourse_clock")
        assertEquals(5, GamePreferences.getClockBonusTime())

        // Upgrade canopy roof
        assertEquals(5, GamePreferences.maxTickets.intValue)
        GamePreferences.upgradeStation("canopy_roof")
        assertEquals(6, GamePreferences.maxTickets.intValue)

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

    @Test
    fun testTightMoveBalancingAcrossAllLevels() {
        for (lvl in 7..50) {
            val level = LevelDatabase.getLevel(lvl)
            var minMovesNeeded = 0
            level.tiles.forEach { tile ->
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
                    minMovesNeeded += tileMoves
                }
            }

            val surplus = level.maxMoves - minMovesNeeded
            assertTrue("Level $lvl must be solvable (maxMoves=${level.maxMoves} >= minMoves=$minMovesNeeded)", level.maxMoves >= minMovesNeeded)
            assertTrue("Level $lvl should have a tight, challenging buffer between 4 and 6 moves (was $surplus)", surplus in 4..6)
        }
    }

    @Test
    fun testLines24And25WindingRoutesAndCrossovers() {
        for (lvl in listOf(24, 25)) {
            val level = LevelDatabase.getLevel(lvl)
            val grid = Array(level.gridWidth) { arrayOfNulls<Tile>(level.gridHeight) }
            level.tiles.forEach { tile ->
                grid[tile.x][tile.y] = tile.copy(initialRot = tile.targetRot)
            }

            val blueRoute = Pathfinder.getConnectedRoute(grid, level.gridWidth, level.gridHeight, LineColor.Blue)
            val orangeRoute = Pathfinder.getConnectedRoute(grid, level.gridWidth, level.gridHeight, LineColor.Orange)
            val greenRoute = Pathfinder.getConnectedRoute(grid, level.gridWidth, level.gridHeight, LineColor.Green)

            assertTrue("Level $lvl blue route should connect", blueRoute.isNotEmpty())
            assertTrue("Level $lvl orange route should connect", orangeRoute.isNotEmpty())
            assertTrue("Level $lvl green route should connect", greenRoute.isNotEmpty())

            // Verify none of the routes are in a single straight row or column
            val blueX = blueRoute.map { it.x }.toSet()
            val blueY = blueRoute.map { it.y }.toSet()
            assertTrue("Level $lvl Blue route should wind across multiple rows and columns (not straight)", blueX.size > 1 && blueY.size > 1)

            val orangeX = orangeRoute.map { it.x }.toSet()
            val orangeY = orangeRoute.map { it.y }.toSet()
            assertTrue("Level $lvl Orange route should wind across multiple rows and columns (not straight)", orangeX.size > 1 && orangeY.size > 1)

            val greenX = greenRoute.map { it.x }.toSet()
            val greenY = greenRoute.map { it.y }.toSet()
            assertTrue("Level $lvl Green route should wind across multiple rows and columns (not straight)", greenX.size > 1 && greenY.size > 1)

            // Verify there are Cross crossover intersections where routes intersect
            val crossCount = level.tiles.count { it.kind == TileKind.Cross }
            assertTrue("Level $lvl should feature multi-route Cross intersections (found $crossCount)", crossCount >= 2)

            // Verify obstacles exist to shape path navigation
            val obstacleCount = level.tiles.count { it.kind == TileKind.Obstacle }
            assertTrue("Level $lvl should have obstacles shaping the path (found $obstacleCount)", obstacleCount >= 6)
        }
    }

    @Test
    fun testSolutionAnimationAndInstantClearFeatures() = runBlocking {
        GamePreferences.resetProgress()

        // 1. Currency deduction checks
        GamePreferences.metroCoins.intValue = 100
        assertFalse("Cannot afford solution animation with 100 coins", GamePreferences.canAffordSolutionAnimation())
        assertFalse("Cannot afford instant clear with 100 coins", GamePreferences.canAffordInstantClear())
        assertFalse(GamePreferences.payForSolutionAnimation())
        assertFalse(GamePreferences.payForInstantClear())
        assertEquals(100, GamePreferences.metroCoins.intValue)

        GamePreferences.metroCoins.intValue = 1000
        assertTrue("Can afford solution with 1000 coins", GamePreferences.canAffordSolutionAnimation())
        assertTrue("Can afford instant clear with 1000 coins", GamePreferences.canAffordInstantClear())

        assertTrue(GamePreferences.payForSolutionAnimation())
        assertEquals(1000 - GamePreferences.SOLUTION_ANIMATION_COST, GamePreferences.metroCoins.intValue)

        assertTrue(GamePreferences.payForInstantClear())
        assertEquals(1000 - GamePreferences.SOLUTION_ANIMATION_COST - GamePreferences.INSTANT_CLEAR_COST, GamePreferences.metroCoins.intValue)

        // 2. Test Instant Complete functionality on Level 24
        val vm = GameViewModel()
        vm.loadLevel(24)
        assertFalse("Level 24 should not be cleared initially", vm.isVictory.value)
        vm.instantCompleteLevel()
        assertTrue("Instant complete should mark victory", vm.isVictory.value)
        assertTrue("Blue route should be connected", vm.isBlueConnected.value)
        assertTrue("Orange route should be connected", vm.isOrangeConnected.value)
        assertTrue("Green route should be connected", vm.isGreenConnected.value)
        assertTrue("Level 24 should be marked cleared in preferences", GamePreferences.isLevelCleared(24))

        // 3. Test Auto-Solve Animation functionality on Level 25
        vm.loadLevel(25)
        assertFalse("Level 25 should not be cleared initially", vm.isVictory.value)
        var animationFinished = false
        val job = vm.solveLevelWithAnimation(delayPerStepMs = 0L, scope = this) {
            animationFinished = true
        }
        job?.join()
        assertTrue("Animation callback should be called", animationFinished)
        assertFalse("isAutoSolving should be false upon completion", vm.isAutoSolving.value)
        assertTrue("Victory should be achieved upon auto-solve completion", vm.isVictory.value)
        assertTrue("Blue route should be connected", vm.isBlueConnected.value)
        assertTrue("Orange route should be connected", vm.isOrangeConnected.value)
        assertTrue("Green route should be connected", vm.isGreenConnected.value)
        assertTrue("Level 25 should be marked cleared in preferences", GamePreferences.isLevelCleared(25))
    }
}
