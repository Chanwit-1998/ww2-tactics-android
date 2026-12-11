package com.ww2tactics.game.map

import com.badlogic.gdx.math.Vector2
import kotlin.math.floor

/**
 * Phase 1: 48x48 Isometric Battlefield Map (Sudden Strike style crossroads, railway, river bridge, village).
 */
class IsoMap(val width: Int = 48, val height: Int = 48) {
    companion object {
        const val TILE_WIDTH = 64f
        const val TILE_HEIGHT = 32f
        const val HALF_W = TILE_WIDTH * 0.5f
        const val HALF_H = TILE_HEIGHT * 0.5f
    }

    val tiles: Array<Array<TileType>> = Array(width) { Array(height) { TileType.GRASS } }
    val buildings = mutableListOf<MapBuilding>()
    private var nextBuildingId = 1

    init {
        generateCrossroadsScenarioMap()
    }

    fun isoToWorld(gx: Float, gy: Float, out: Vector2 = Vector2()): Vector2 {
        out.x = (gx - gy) * HALF_W
        out.y = (gx + gy) * HALF_H
        return out
    }

    fun worldToIso(wx: Float, wy: Float, out: Vector2 = Vector2()): Vector2 {
        val gx = (wx / HALF_W + wy / HALF_H) * 0.5f
        val gy = (wy / HALF_H - wx / HALF_W) * 0.5f
        out.set(gx, gy)
        return out
    }

    fun worldToGrid(wx: Float, wy: Float): Pair<Int, Int> {
        val iso = worldToIso(wx, wy)
        return floor(iso.x).toInt() to floor(iso.y).toInt()
    }

    fun inBounds(gx: Int, gy: Int): Boolean = gx in 0 until width && gy in 0 until height

    fun getTile(gx: Int, gy: Int): TileType = if (inBounds(gx, gy)) tiles[gx][gy] else TileType.WATER

    fun getBuildingAt(gx: Int, gy: Int): MapBuilding? =
        buildings.firstOrNull { !it.isDestroyed && it.gridX == gx && it.gridY == gy }

    fun isWalkable(gx: Int, gy: Int, isVehicle: Boolean): Boolean {
        if (!inBounds(gx, gy)) return false
        val tile = tiles[gx][gy]
        if (tile == TileType.WATER) return false
        val b = getBuildingAt(gx, gy)
        if (b != null) {
            if (isVehicle && b.type.blocksVehicle) return false
            if (!isVehicle && b.type == BuildingType.MANSION) return false
        }
        return true
    }

    fun destroyBridgeAt(gx: Int, gy: Int) {
        if (inBounds(gx, gy) && tiles[gx][gy] == TileType.BRIDGE) {
            tiles[gx][gy] = TileType.WATER
        }
    }

    private fun addBuilding(type: BuildingType, gx: Int, gy: Int) {
        if (inBounds(gx, gy) && getBuildingAt(gx, gy) == null && tiles[gx][gy] != TileType.WATER) {
            buildings.add(MapBuilding(nextBuildingId++, type, gx, gy))
        }
    }

    private fun generateCrossroadsScenarioMap() {
        // 1. River running East-West around y = 26..28
        for (x in 0 until width) {
            for (y in 26..28) {
                tiles[x][y] = TileType.WATER
            }
        }

        // 2. Main Cobblestone Highway (North-South at x = 22..23) & Bridge across river
        for (y in 0 until height) {
            for (x in 22..23) {
                tiles[x][y] = if (y in 26..28) TileType.BRIDGE else TileType.COBBLESTONE
            }
        }

        // 3. Crossroad Dirt & Cobblestone Avenue at y = 14..15
        for (x in 4 until width - 4) {
            for (y in 14..15) {
                if (tiles[x][y] == TileType.GRASS) {
                    tiles[x][y] = TileType.COBBLESTONE
                }
            }
        }

        // 4. Railway Line running parallel to south crossroads (y = 10)
        for (x in 0 until width) {
            if (tiles[x][10] == TileType.GRASS) {
                tiles[x][10] = TileType.RAILWAY
            }
        }

        // 5. Village Mansions & Houses (matching Sudden Strike 2 town layout)
        val mansionCoords = listOf(
            18 to 12, 20 to 12, 26 to 12, 29 to 12,
            18 to 17, 26 to 17, 31 to 17,
            19 to 31, 26 to 31, 21 to 38, 25 to 38
        )
        mansionCoords.forEach { (mx, my) -> addBuilding(BuildingType.MANSION, mx, my) }

        // 6. Paddock Wooden Fences around the village farmyards
        for (x in 26..34) {
            addBuilding(BuildingType.FENCE, x, 11)
            addBuilding(BuildingType.FENCE, x, 19)
        }

        // 7. Defensive Sandbag Bunkers guarding the Bridge & Northern Railyard
        addBuilding(BuildingType.BUNKER, 20, 29)
        addBuilding(BuildingType.BUNKER, 25, 29)
        addBuilding(BuildingType.BUNKER, 21, 35)
        addBuilding(BuildingType.BUNKER, 24, 35)

        // 8. Trees & Woods for infantry concealment
        val treeCoords = listOf(
            12 to 12, 13 to 13, 14 to 18, 15 to 21, 16 to 23,
            32 to 13, 35 to 16, 33 to 22, 30 to 24,
            14 to 31, 15 to 34, 17 to 36, 30 to 33, 32 to 36, 28 to 40
        )
        treeCoords.forEach { (tx, ty) -> addBuilding(BuildingType.TREE, tx, ty) }
    }
}
