package com.ww2tactics.game.ai

import com.ww2tactics.game.entity.Faction
import com.ww2tactics.game.entity.UnitEntity
import com.ww2tactics.game.map.AStarPathfinder
import com.ww2tactics.game.map.IsoMap

/**
 * Phase 4: Axis Tactical AI (Spotter-Artillery coordination, Defensive Ambush & Counter-Attack).
 */
class EnemyAiController(private val map: IsoMap) {
    private var thinkTimer = 0f

    fun update(dt: Float, units: List<UnitEntity>) {
        thinkTimer += dt
        if (thinkTimer < 1.25f) return
        thinkTimer = 0f

        val allies = units.filter { it.isAlive && it.faction == Faction.ALLIES && !it.isHiddenInside }
        val axis = units.filter { it.isAlive && it.faction == Faction.AXIS && !it.isHiddenInside }

        if (allies.isEmpty()) return

        // Find any Ally spotted by Axis frontline units
        var spottedAlly: UnitEntity? = null
        for (enemy in axis) {
            val seen = allies
                .filter { enemy.distanceTo(it) <= enemy.effectiveSightRange() }
                .minByOrNull { enemy.distanceTo(it) }
            if (seen != null) {
                spottedAlly = seen
                if (enemy.attackTarget == null || !enemy.attackTarget!!.isAlive) {
                    enemy.attackTarget = seen
                }
            }
        }

        // Coordinate Axis Artillery & Reserve Tanks when an Ally is spotted
        if (spottedAlly != null) {
            for (enemy in axis) {
                if (enemy.type.isIndirectArtillery && enemy.distanceTo(spottedAlly) <= enemy.type.attackRange) {
                    enemy.attackTarget = spottedAlly
                } else if (enemy.type.isVehicle && enemy.attackTarget == null && enemy.path.isEmpty()) {
                    if (enemy.distanceTo(spottedAlly) < 16f) {
                        val p = AStarPathfinder.findPath(
                            map, enemy.gridX, enemy.gridY,
                            spottedAlly.gridX, spottedAlly.gridY, true
                        )
                        enemy.setPath(p)
                    }
                }
            }
        }
    }
}
