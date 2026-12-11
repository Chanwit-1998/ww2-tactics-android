package com.ww2tactics.game.mission

import com.ww2tactics.game.entity.Faction
import com.ww2tactics.game.entity.UnitEntity
import com.ww2tactics.game.entity.UnitType
import com.ww2tactics.game.map.IsoMap

/**
 * Phase 4: Mission Script & Radio Log ("Operation Crossroads" - inspired by Sudden Strike 2).
 */
class MissionManager(private val map: IsoMap) {
    val radioLogs = ArrayDeque<String>()
    var objectiveTitle: String = "OBJ 1: Repair damaged Scout Cars with Supply Trucks"
    var reinforcementsCalled = false
    var missionComplete = false
    var missionFailed = false

    fun log(msg: String) {
        if (radioLogs.size >= 7) radioLogs.removeFirst()
        radioLogs.addLast(msg)
    }

    fun setupScenario(units: MutableList<UnitEntity>, nextId: () -> Int) {
        // --- ALLIED STARTING FORCES (South Village & Railway) ---
        // Damaged Scout Cars (just like screenshot 2 & 3!)
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.SCOUT_CAR, 22f, 17f, initialHp = 55f))
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.SCOUT_CAR, 24f, 18f, initialHp = 65f))

        // Supply & Repair Trucks + Engineers
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.SUPPLY_TRUCK, 28f, 14f))
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.SUPPLY_TRUCK, 30f, 14f))
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.ENGINEER, 27f, 15f))
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.ENGINEER, 28f, 16f))

        // Infantry Squad & Medic
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.RIFLEMAN, 20f, 14f))
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.RIFLEMAN, 21f, 13f))
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.AT_SOLDIER, 23f, 13f))
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.MEDIC, 25f, 14f))

        // Sherman Tank & Howitzer Support
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.MEDIUM_TANK, 22f, 11f))
        units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.ARTILLERY, 16f, 11f))

        // --- AXIS DEFENDING FORCES (Bridgehead & Northern Railyard) ---
        units.add(UnitEntity(nextId(), Faction.AXIS, UnitType.RIFLEMAN, 20f, 29f))
        units.add(UnitEntity(nextId(), Faction.AXIS, UnitType.AT_SOLDIER, 25f, 29f))
        units.add(UnitEntity(nextId(), Faction.AXIS, UnitType.SCOUT_CAR, 23f, 31f))
        units.add(UnitEntity(nextId(), Faction.AXIS, UnitType.MEDIUM_TANK, 21f, 34f))
        units.add(UnitEntity(nextId(), Faction.AXIS, UnitType.HEAVY_TANK, 23f, 39f))
        units.add(UnitEntity(nextId(), Faction.AXIS, UnitType.ARTILLERY, 27f, 41f))
        units.add(UnitEntity(nextId(), Faction.AXIS, UnitType.RIFLEMAN, 22f, 37f))
        units.add(UnitEntity(nextId(), Faction.AXIS, UnitType.AT_SOLDIER, 24f, 37f))

        log("HQ: Repair the damaged scout tanks.")
        log("HQ: Do this with the supply trucks or engineers.")
        log("HQ: Garrison mansions or board trucks, then seize the north railyard!")
    }

    fun update(units: MutableList<UnitEntity>, nextId: () -> Int) {
        if (missionComplete || missionFailed) return

        val allies = units.filter { it.isAlive && it.faction == Faction.ALLIES }
        val axis = units.filter { it.isAlive && it.faction == Faction.AXIS }

        if (allies.isEmpty()) {
            missionFailed = true
            objectiveTitle = "MISSION FAILED - All Allied units lost!"
            log("HQ: All forces wiped out. Mission Failed.")
            return
        }

        val scoutsRepaired = allies.filter { it.type == UnitType.SCOUT_CAR }.all { it.hp >= it.type.maxHp * 0.9f }
        if (scoutsRepaired && !reinforcementsCalled) {
            reinforcementsCalled = true
            objectiveTitle = "OBJ 2: Cross the river bridge & neutralize Axis forces"
            log("HQ: Scout cars repaired! Armored reinforcements arriving from South.")
            units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.MEDIUM_TANK, 22f, 4f))
            units.add(UnitEntity(nextId(), Faction.ALLIES, UnitType.HEAVY_TANK, 23f, 3f))
        }

        if (axis.isEmpty()) {
            missionComplete = true
            objectiveTitle = "VICTORY! Sector Secured!"
            log("HQ: Outstanding work, Commander! Sector secured.")
        }
    }
}
