package com.ww2tactics.game.combat

enum class EffectKind {
    SMOKE, EXPLOSION_SMALL, EXPLOSION_LARGE, MUZZLE_FLASH, DEBRIS
}

class ParticleEffect {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var life: Float = 0f
    var maxLife: Float = 1f
    var size: Float = 8f
    var isFire: Boolean = false
    var kind: EffectKind = EffectKind.SMOKE
    var angleDeg: Float = 0f
    var isVehicleMuzzle: Boolean = false
}
