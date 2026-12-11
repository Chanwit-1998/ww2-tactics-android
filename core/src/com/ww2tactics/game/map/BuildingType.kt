package com.ww2tactics.game.map

enum class BuildingType(
    val displayName: String,
    val maxHp: Float,
    val maxGarrisonCapacity: Int,
    val sightBonus: Float,
    val blocksVehicle: Boolean,
    val blocksSight: Boolean
) {
    MANSION("MANSION", 420f, 6, 3.5f, true, true),
    TREE("PINE TREE", 60f, 0, 0f, true, true),
    BUNKER("SANDBAG BUNKER", 260f, 4, 2.0f, true, false),
    FENCE("WOODEN FENCE", 40f, 0, 0f, false, false)
}
