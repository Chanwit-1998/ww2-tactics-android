package com.ww2tactics.game.vision

import com.ww2tactics.game.entity.Faction
import com.ww2tactics.game.entity.UnitEntity
import com.ww2tactics.game.map.IsoMap
import kotlin.math.ceil

/**
 * Phase 3: 3-state Fog of War (0 = Unexplored Black, 1 = Explored Shroud, 2 = Active Visible).
 */
class FogOfWarSystem(private val map: IsoMap) {
    companion object {
        const val UNEXPLORED: Byte = 0
        const val SHROUD: Byte = 1
        const val VISIBLE: Byte = 2
    }

    val state: Array<ByteArray> = Array(map.width) { ByteArray(map.height) { UNEXPLORED } }

    fun update(units: List<UnitEntity>) {
        // Downgrade previously visible tiles to explored shroud
        for (x in 0 until map.width) {
            for (y in 0 until map.height) {
                if (state[x][y] == VISIBLE) {
                    state[x][y] = SHROUD
                }
            }
        }

        // Reveal around every living Allied unit
        for (u in units) {
            if (!u.isAlive || u.faction != Faction.ALLIES || u.boardedTransport != null) continue
            val r = u.effectiveSightRange()
            val rSq = r * r
            val minX = (u.gx - ceil(r)).toInt().coerceAtLeast(0)
            val maxX = (u.gx + ceil(r)).toInt().coerceAtMost(map.width - 1)
            val minY = (u.gy - ceil(r)).toInt().coerceAtLeast(0)
            val maxY = (u.gy + ceil(r)).toInt().coerceAtMost(map.height - 1)

            for (x in minX..maxX) {
                for (y in minY..maxY) {
                    val dx = x - u.gx
                    val dy = y - u.gy
                    if (dx * dx + dy * dy <= rSq) {
                        state[x][y] = VISIBLE
                    }
                }
            }
        }
    }

    fun isVisible(gx: Int, gy: Int): Boolean =
        map.inBounds(gx, gy) && state[gx][gy] == VISIBLE

    fun isExplored(gx: Int, gy: Int): Boolean =
        map.inBounds(gx, gy) && state[gx][gy] != UNEXPLORED
}
