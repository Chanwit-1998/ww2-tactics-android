package com.ww2tactics.game.entity

import com.badlogic.gdx.math.GridPoint2
import com.badlogic.gdx.math.MathUtils
import com.ww2tactics.game.map.MapBuilding
import kotlin.math.atan2
import kotlin.math.hypot

class UnitEntity(
    val id: Int,
    val faction: Faction,
    val type: UnitType,
    var gx: Float,
    var gy: Float,
    initialHp: Float = type.maxHp
) {
    var hp: Float = initialHp.coerceIn(0f, type.maxHp)
    var ammo: Int = type.maxAmmo
    var facingDeg: Float = if (faction == Faction.ALLIES) 45f else 225f

    // Tactical States (Sudden Strike mechanics)
    var isSelected: Boolean = false
    var isProne: Boolean = false
    var isTracked: Boolean = false // Immobilized tank tracks (must be repaired)
    var holdFire: Boolean = false

    // Transport & Building Garrison
    var boardedTransport: UnitEntity? = null
    var garrisonedBuilding: MapBuilding? = null
    val passengers = mutableListOf<UnitEntity>()

    // Movement & Orders
    val path = ArrayDeque<GridPoint2>()
    var attackTarget: UnitEntity? = null
    var attackGroundTarget: Pair<Float, Float>? = null
    var repairTarget: UnitEntity? = null
    var boardTarget: UnitEntity? = null
    var garrisonTarget: MapBuilding? = null

    var reloadTimer: Float = 0f
    var actionTimer: Float = 0f

    val isAlive: Boolean get() = hp > 0f
    val isHiddenInside: Boolean get() = boardedTransport != null || garrisonedBuilding != null
    val gridX: Int get() = MathUtils.floor(gx)
    val gridY: Int get() = MathUtils.floor(gy)

    fun effectiveSightRange(): Float {
        var bonus = 0f
        if (!type.isVehicle && isProne) bonus += 1.5f
        garrisonedBuilding?.let { bonus += it.type.sightBonus }
        return type.sightRange + bonus
    }

    fun effectiveSpeed(): Float {
        if (isTracked) return 0f
        return if (!type.isVehicle && isProne) type.moveSpeed * 0.45f else type.moveSpeed
    }

    fun clearOrders() {
        path.clear()
        attackTarget = null
        attackGroundTarget = null
        repairTarget = null
        boardTarget = null
        garrisonTarget = null
    }

    fun setPath(newPath: List<GridPoint2>) {
        path.clear()
        newPath.forEach { path.addLast(it) }
    }

    fun faceTowards(tx: Float, ty: Float) {
        val dx = tx - gx
        val dy = ty - gy
        if (dx != 0f || dy != 0f) {
            facingDeg = atan2(dy, dx) * MathUtils.radiansToDegrees
        }
    }

    fun distanceTo(other: UnitEntity): Float = hypot(other.gx - gx, other.gy - gy)
    fun distanceTo(tx: Float, ty: Float): Float = hypot(tx - gx, ty - gy)

    fun takeDamage(amount: Float) {
        if (!isAlive) return
        hp = (hp - amount).coerceAtLeast(0f)
        if (!isAlive) {
            // Spill passengers if transport destroyed
            if (passengers.isNotEmpty()) {
                val spilled = passengers.toList()
                passengers.clear()
                spilled.forEach { p ->
                    p.boardedTransport = null
                    p.gx = gx + MathUtils.random(-0.6f, 0.6f)
                    p.gy = gy + MathUtils.random(-0.6f, 0.6f)
                    p.takeDamage(p.type.maxHp * 0.4f)
                }
            }
        }
    }

    fun repair(amount: Float) {
        if (!isAlive) return
        hp = (hp + amount).coerceAtMost(type.maxHp)
        if (hp > type.maxHp * 0.45f) {
            isTracked = false
        }
    }
}
