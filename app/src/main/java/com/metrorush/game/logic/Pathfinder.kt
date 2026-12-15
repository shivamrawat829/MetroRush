package com.metrorush.game.logic

import com.metrorush.game.model.LineColor
import com.metrorush.game.model.TileKind

data class GridPos(val x: Int, val y: Int)

object Pathfinder {
    private val Dx = intArrayOf(0, 1, 0, -1)
    private val Dy = intArrayOf(-1, 0, 1, 0)

    private fun opposite(dir: Int): Int = (dir + 2) % 4

    private fun hasPort(kind: TileKind, rotationDegrees: Int, direction: Int): Boolean {
        if (kind == TileKind.Empty || kind == TileKind.Obstacle) return false
        if (kind == TileKind.StationDepot || kind == TileKind.StationFlag || kind == TileKind.Cross) return true

        val rotSteps = (((rotationDegrees % 360) + 360) % 360) / 90
        return when (kind) {
            TileKind.Straight -> direction == (0 + rotSteps) % 4 || direction == (2 + rotSteps) % 4
            TileKind.Curve -> direction == (0 + rotSteps) % 4 || direction == (1 + rotSteps) % 4
            TileKind.Junction -> {
                val unlinkedDir = (3 + rotSteps) % 4
                direction != unlinkedDir
            }
            else -> false
        }
    }

    private fun canConnect(fromKind: TileKind, fromRot: Int, toKind: TileKind, toRot: Int, direction: Int): Boolean {
        if (!hasPort(fromKind, fromRot, direction)) return false
        val opp = opposite(direction)
        if (!hasPort(toKind, toRot, opp)) return false
        return true
    }

    fun getConnectedRoute(
        grid: Array<Array<com.metrorush.game.model.Tile?>>,
        width: Int,
        height: Int,
        color: LineColor
    ): Set<GridPos> {
        var start: GridPos? = null
        var goal: GridPos? = null

        for (x in 0 until width) {
            for (y in 0 until height) {
                val t = grid[x][y] ?: continue
                if (t.kind == TileKind.StationDepot && t.color == color) start = GridPos(x, y)
                else if (t.kind == TileKind.StationFlag && t.color == color) goal = GridPos(x, y)
            }
        }

        if (start == null || goal == null) return emptySet()

        val queue = ArrayDeque<GridPos>()
        val visited = mutableSetOf<GridPos>()
        val parentMap = mutableMapOf<GridPos, GridPos>()

        queue.add(start)
        visited.add(start)

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            if (curr == goal) {
                val path = mutableSetOf<GridPos>()
                var step: GridPos? = goal
                while (step != null) {
                    path.add(step)
                    step = parentMap[step]
                }
                return path
            }

            val currTile = grid[curr.x][curr.y] ?: continue

            for (dir in 0..3) {
                val nx = curr.x + Dx[dir]
                val ny = curr.y + Dy[dir]

                if (nx !in 0 until width || ny !in 0 until height) continue

                val nextPos = GridPos(nx, ny)
                if (visited.contains(nextPos)) continue

                val nextTile = grid[nx][ny] ?: continue
                if (nextTile.kind == TileKind.Obstacle) continue

                val isStation = nextTile.kind == TileKind.StationDepot || nextTile.kind == TileKind.StationFlag
                if (isStation && nextTile.color != color) {
                    continue
                }

                if (canConnect(currTile.kind, currTile.initialRot, nextTile.kind, nextTile.initialRot, dir)) {
                    visited.add(nextPos)
                    parentMap[nextPos] = curr
                    queue.add(nextPos)
                }
            }
        }
        return emptySet()
    }

    fun isRouteConnected(
        grid: Array<Array<com.metrorush.game.model.Tile?>>,
        width: Int,
        height: Int,
        color: LineColor
    ): Boolean {
        return getConnectedRoute(grid, width, height, color).isNotEmpty()
    }
}
