package com.ww2tactics.game.entity

enum class UnitType(
    val displayName: String,
    val isVehicle: Boolean,
    val maxHp: Float,
    val moveSpeed: Float,
    val sightRange: Float,
    val attackRange: Float,
    val attackDamage: Float,
    val armorPenetration: Float,
    val frontArmor: Float,
    val sideArmor: Float,
    val rearArmor: Float,
    val reloadTime: Float,
    val maxAmmo: Int,
    val cargoCapacity: Int = 0,
    val canRepair: Boolean = false,
    val isIndirectArtillery: Boolean = false
) {
    RIFLEMAN(
        "Rifle Squad", false, 65f, 2.2f, 7.5f, 5.5f,
        14f, 4f, 0f, 0f, 0f, 1.1f, 120
    ),
    AT_SOLDIER(
        "Anti-Tank Team", false, 60f, 2.0f, 7.0f, 6.5f,
        68f, 55f, 0f, 0f, 0f, 2.8f, 16
    ),
    MEDIC(
        "Combat Medic", false, 60f, 2.3f, 7.5f, 3.5f,
        8f, 2f, 0f, 0f, 0f, 1.4f, 60
    ),
    ENGINEER(
        "Combat Engineer", false, 70f, 2.1f, 7.0f, 4.0f,
        10f, 3f, 0f, 0f, 0f, 1.3f, 80, canRepair = true
    ),
    SCOUT_CAR(
        "M8 Scout Car", true, 160f, 4.0f, 11.0f, 7.0f,
        28f, 22f, 18f, 10f, 6f, 1.5f, 90
    ),
    MEDIUM_TANK(
        "M4 Sherman / Pz.IV", true, 320f, 2.7f, 6.5f, 8.5f,
        75f, 52f, 48f, 28f, 14f, 2.6f, 45
    ),
    HEAVY_TANK(
        "Heavy Tiger Tank", true, 520f, 1.9f, 6.0f, 9.5f,
        115f, 82f, 80f, 48f, 24f, 3.4f, 32
    ),
    ARTILLERY(
        "105mm Howitzer", true, 140f, 1.6f, 5.5f, 16.5f,
        130f, 40f, 8f, 5f, 4f, 4.5f, 24, isIndirectArtillery = true
    ),
    SUPPLY_TRUCK(
        "Supply & Repair Truck", true, 150f, 3.3f, 7.5f, 0f,
        0f, 0f, 6f, 4f, 4f, 1.0f, 500, cargoCapacity = 6, canRepair = true
    )
}
