package com.ww2tactics.game.map

enum class TileType(
    val infantryMoveCost: Float,
    val vehicleMoveCost: Float,
    val blocksSight: Boolean
) {
    GRASS(1.0f, 1.3f, false),
    DIRT(1.0f, 1.1f, false),
    COBBLESTONE(0.85f, 0.75f, false),
    RAILWAY(1.1f, 1.4f, false),
    WATER(999f, 999f, false),
    BRIDGE(0.9f, 0.9f, false),
    RUINS(1.3f, 2.2f, false)
}
