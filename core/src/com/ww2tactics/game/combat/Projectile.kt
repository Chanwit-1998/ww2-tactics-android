package com.ww2tactics.game.combat

import com.ww2tactics.game.entity.Faction

class Projectile {
    var active: Boolean = false
    var faction: Faction = Faction.ALLIES
    var startX: Float = 0f
    var startY: Float = 0f
    var x: Float = 0f
    var y: Float = 0f
    var targetX: Float = 0f
    var targetY: Float = 0f
    var progress: Float = 0f
    var duration: Float = 0.25f
    var damage: Float = 20f
    var penetration: Float = 10f
    var isExplosive: Boolean = false
    var isArtilleryArc: Boolean = false
    var targetUnitId: Int = -1
}
