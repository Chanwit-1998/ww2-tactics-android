package com.ww2tactics.game.map

import com.badlogic.gdx.math.GridPoint2
import java.util.PriorityQueue
import kotlin.math.abs

/**
 * Phase 2: 8-directional Isometric A* Pathfinder with terrain & vehicle traversal rules.
 */
object AStarPathfinder {
    private data class Node(
        val x: Int,
        val y: Int,
        val g: Float,
        val f: Float,
        val parent: Node?
    ) : Comparable<Node> {
        override fun compareTo(other: Node): Int = f.compareTo(other.f)
    }

    private val dirs = arrayOf(
        1 to 0, -1 to 0, 0 to 1, 0 to -1,
        1 to 1, 1 to -1, -1 to 1, -1 to -1
    )

    fun findPath(
        map: IsoMap,
        startX: Int,
        startY: Int,
        goalX: Int,
        goalY: Int,
        isVehicle: Boolean,
        maxIterations: Int = 1400
    ): List<GridPoint2> {
        var tx = goalX.coerceIn(0, map.width - 1)
        var ty = goalY.coerceIn(0, map.height - 1)

        // If exact goal is blocked, snap to nearest walkable neighbor
        if (!map.isWalkable(tx, ty, isVehicle)) {
            val alt = findNearestWalkable(map, tx, ty, isVehicle) ?: return emptyList()
            tx = alt.x
            ty = alt.y
        }

        if (startX == tx && startY == ty) return emptyList()

        val open = PriorityQueue<Node>()
        val bestG = HashMap<Int, Float>()
        open.add(Node(startX, startY, 0f, heuristic(startX, startY, tx, ty), null))
        bestG[startY * map.width + startX] = 0f

        var steps = 0
        while (open.isNotEmpty() && steps < maxIterations) {
            steps++
            val current = open.poll()
            if (current.x == tx && current.y == ty) {
                return reconstruct(current)
            }

            for ((dx, dy) in dirs) {
                val nx = current.x + dx
                val ny = current.y + dy
                if (!map.isWalkable(nx, ny, isVehicle)) continue

                // Prevent diagonal corner-cutting across water/buildings
                if (dx != 0 && dy != 0) {
                    if (!map.isWalkable(current.x + dx, current.y, isVehicle) ||
                        !map.isWalkable(current.x, current.y + dy, isVehicle)
                    ) continue
                }

                val tile = map.getTile(nx, ny)
                val terrainCost = if (isVehicle) tile.vehicleMoveCost else tile.infantryMoveCost
                val stepDist = if (dx != 0 && dy != 0) 1.414f else 1.0f
                val newG = current.g + stepDist * terrainCost
                val key = ny * map.width + nx

                if (newG < (bestG[key] ?: Float.MAX_VALUE)) {
                    bestG[key] = newG
                    val h = heuristic(nx, ny, tx, ty)
                    open.add(Node(nx, ny, newG, newG + h, current))
                }
            }
        }
        return emptyList()
    }

    private fun findNearestWalkable(map: IsoMap, gx: Int, gy: Int, isVehicle: Boolean): GridPoint2? {
        for (r in 1..4) {
            for (dy in -r..r) {
                for (dx in -r..r) {
                    val nx = gx + dx
                    val ny = gy + dy
                    if (map.isWalkable(nx, ny, isVehicle)) return GridPoint2(nx, ny)
                }
            }
        }
        return null
    }

    private fun heuristic(x1: Int, y1: Int, x2: Int, y2: Int): Float {
        val dx = abs(x1 - x2).toFloat()
        val dy = abs(y1 - y2).toFloat()
        return (dx + dy) + (1.414f - 2f) * minOf(dx, dy)
    }

    private fun reconstruct(end: Node): List<GridPoint2> {
        val result = ArrayList<GridPoint2>()
        var cur: Node? = end
        while (cur?.parent != null) {
            result.add(GridPoint2(cur.x, cur.y))
            cur = cur.parent
        }
        result.reverse()
        return result
    }
}
