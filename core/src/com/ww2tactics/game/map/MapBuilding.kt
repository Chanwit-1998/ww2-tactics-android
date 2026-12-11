package com.ww2tactics.game.map

import com.ww2tactics.game.entity.UnitEntity

class MapBuilding(
    val id: Int,
    val type: BuildingType,
    val gridX: Int,
    val gridY: Int
) {
    var hp: Float = type.maxHp
    val garrisonedUnits = mutableListOf<UnitEntity>()

    val isDestroyed: Boolean
        get() = hp <= 0f

    fun takeDamage(amount: Float) {
        if (isDestroyed) return
        hp = (hp - amount).coerceAtLeast(0f)
        if (isDestroyed && garrisonedUnits.isNotEmpty()) {
            // Evacuate surviving infantry with 35% blast damage when building collapses
            val survivors = garrisonedUnits.toList()
            garrisonedUnits.clear()
            survivors.forEach { unit ->
                unit.garrisonedBuilding = null
                unit.takeDamage(unit.type.maxHp * 0.35f)
            }
        }
    }
}
