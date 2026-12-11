package com.ww2tactics.game.screen

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.GridPoint2
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.ww2tactics.game.MainGame
import com.ww2tactics.game.ai.EnemyAiController
import com.ww2tactics.game.combat.CombatSystem
import com.ww2tactics.game.entity.Faction
import com.ww2tactics.game.entity.UnitEntity
import com.ww2tactics.game.entity.UnitType
import com.ww2tactics.game.input.TacticalInputController
import com.ww2tactics.game.map.AStarPathfinder
import com.ww2tactics.game.map.BuildingType
import com.ww2tactics.game.map.IsoMap
import com.ww2tactics.game.map.MapBuilding
import com.ww2tactics.game.mission.MissionManager
import com.ww2tactics.game.ui.TacticalHud
import com.ww2tactics.game.vision.FogOfWarSystem
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class BattleScreen(private val game: MainGame) : ScreenAdapter() {
    private val batch = SpriteBatch()

    // 100% Native Pixel Resolution Viewport (1:1 screen pixels)
    private val worldCamera = OrthographicCamera()
    private val worldViewport = ScreenViewport(worldCamera).apply { unitsPerPixel = 1f }

    private val hudCamera = OrthographicCamera()
    private val hudViewport = ScreenViewport(hudCamera).apply { unitsPerPixel = 1f }

    val map = IsoMap(48, 48)
    val units = mutableListOf<UnitEntity>()
    val combat = CombatSystem(map)
    val fog = FogOfWarSystem(map)
    val ai = EnemyAiController(map)
    val mission = MissionManager(map)
    val hud: TacticalHud
    private val inputController: TacticalInputController

    private var entityIdCounter = 1
    var isPaused = false
    var boxSelectMode = false
    var artilleryGroundMode = false
    var selectedBuilding: MapBuilding? = null
    private var smokeTick = 0f

    init {
        mission.setupScenario(units) { entityIdCounter++ }
        fog.update(units)

        val startPos = map.isoToWorld(23f, 15f)
        worldCamera.position.set(startPos.x, startPos.y, 0f)
        worldCamera.zoom = 0.85f

        hud = TacticalHud(this, game.artFactory, map, worldCamera)
        inputController = TacticalInputController(this, worldCamera)
        Gdx.input.inputProcessor = GestureDetector(inputController)
    }

    override fun resize(width: Int, height: Int) {
        worldViewport.update(width, height, false)
        hudViewport.update(width, height, true)
    }

    override fun render(delta: Float) {
        val dt = delta.coerceAtMost(0.05f)
        if (!isPaused) {
            updateSimulation(dt)
        }

        Gdx.gl.glClearColor(0.05f, 0.06f, 0.05f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        // 1. Render Isometric World (100% Native + Nearest Filtering)
        worldViewport.apply()
        batch.projectionMatrix = worldCamera.combined
        batch.begin()
        renderWorld()
        batch.end()

        // 2. Render HUD & Selection Box Overlay
        hudViewport.apply()
        batch.projectionMatrix = hudCamera.combined
        batch.begin()
        renderSelectionBoxOverlay()
        hud.render(batch, fog)
        batch.end()
    }

    private fun updateSimulation(dt: Float) {
        smokeTick += dt
        for (u in units) {
            if (!u.isAlive) continue
            if (u.reloadTimer > 0f) u.reloadTimer = (u.reloadTimer - dt).coerceAtLeast(0f)
            if (u.actionTimer > 0f) u.actionTimer = (u.actionTimer - dt).coerceAtLeast(0f)
            if (u.fireAnimTimer > 0f) u.fireAnimTimer = (u.fireAnimTimer - dt).coerceAtLeast(0f)
            u.animTime += dt

            // Damaged vehicles emit smoke plumes
            if (u.type.isVehicle && !u.isHiddenInside && u.hp < u.type.maxHp * 0.55f && smokeTick > 0.35f) {
                combat.spawnSmoke(u.gx, u.gy)
            }

            if (u.isHiddenInside) {
                // Keep boarded passengers synced with transport position
                u.boardedTransport?.let { t ->
                    u.gx = t.gx
                    u.gy = t.gy
                }
                // Garrisoned infantry inside Mansions/Bunkers can still fire out!
                u.garrisonedBuilding?.let { b ->
                    u.gx = b.gridX + 0.5f
                    u.gy = b.gridY + 0.5f
                    handleAutoCombat(u)
                }
                continue
            }

            // 1. Execute Movement along A* Path
            if (u.path.isNotEmpty() && !u.isTracked) {
                val next = u.path.first()
                val tx = next.x + 0.5f
                val ty = next.y + 0.5f
                val dx = tx - u.gx
                val dy = ty - u.gy
                val dist = Vector2.len(dx, dy)
                val step = u.effectiveSpeed() * dt
                if (dist <= step) {
                    u.gx = tx
                    u.gy = ty
                    u.path.removeFirst()
                } else {
                    u.faceTowards(tx, ty)
                    u.gx += (dx / dist) * step
                    u.gy += (dy / dist) * step
                }
            }

            // 2. Execute Repair / Resupply Orders (Supply Truck & Engineer)
            u.repairTarget?.let { target ->
                if (!target.isAlive || target.hp >= target.type.maxHp) {
                    u.repairTarget = null
                } else if (u.distanceTo(target) <= 2.2f) {
                    u.path.clear()
                    if (u.actionTimer <= 0f) {
                        u.actionTimer = 0.5f
                        target.repair(18f)
                        target.ammo = target.type.maxAmmo
                        if (target.hp >= target.type.maxHp) {
                            mission.log("${target.type.displayName} fully repaired & resupplied.")
                            u.repairTarget = null
                        }
                    }
                }
            }

            // 3. Execute Board Supply Truck Order
            u.boardTarget?.let { truck ->
                if (!truck.isAlive || truck.passengers.size >= truck.type.cargoCapacity) {
                    u.boardTarget = null
                } else if (u.distanceTo(truck) <= 1.8f) {
                    u.clearOrders()
                    u.isSelected = false
                    u.boardedTransport = truck
                    truck.passengers.add(u)
                    mission.log("${u.type.displayName} boarded ${truck.type.displayName}.")
                }
            }

            // 4. Execute Garrison Mansion / Bunker Order
            u.garrisonTarget?.let { bldg ->
                if (bldg.isDestroyed || bldg.garrisonedUnits.size >= bldg.type.maxGarrisonCapacity) {
                    u.garrisonTarget = null
                } else if (u.distanceTo(bldg.gridX + 0.5f, bldg.gridY + 0.5f) <= 2.1f) {
                    u.clearOrders()
                    u.isSelected = false
                    u.garrisonedBuilding = bldg
                    bldg.garrisonedUnits.add(u)
                    mission.log("${u.type.displayName} garrisoned ${bldg.type.displayName}.")
                }
            }

            // 5. Medic Auto-Heal Nearby Infantry
            if (u.type == UnitType.MEDIC && u.actionTimer <= 0f) {
                val injured = units.firstOrNull {
                    it.isAlive && it.faction == u.faction && !it.type.isVehicle &&
                        it.hp < it.type.maxHp && u.distanceTo(it) <= 2.4f
                }
                if (injured != null) {
                    u.actionTimer = 0.8f
                    injured.repair(10f)
                }
            }

            // 6. Combat Execution
            handleAutoCombat(u)
        }

        if (smokeTick > 0.35f) smokeTick = 0f

        combat.update(dt, units) { msg -> mission.log(msg) }
        ai.update(dt, units)
        fog.update(units)
        mission.update(units) { entityIdCounter++ }
    }

    private fun handleAutoCombat(u: UnitEntity) {
        if (u.type.attackDamage <= 0f || u.ammo <= 0) return

        // Artillery ground fire order
        u.attackGroundTarget?.let { (gx, gy) ->
            if (u.distanceTo(gx, gy) <= u.type.attackRange && u.reloadTimer <= 0f) {
                combat.fireAtGround(u, gx, gy)
                u.attackGroundTarget = null
            }
            return
        }

        // Explicit attack target
        val explicit = u.attackTarget
        if (explicit != null) {
            if (!explicit.isAlive || explicit.isHiddenInside) {
                u.attackTarget = null
            } else if (u.distanceTo(explicit) <= u.type.attackRange) {
                u.path.clear()
                if (u.reloadTimer <= 0f) {
                    combat.fireAtUnit(u, explicit)
                }
                return
            }
        }

        // Auto-engage visible enemies in range if not Hold Fire
        if (!u.holdFire && u.reloadTimer <= 0f) {
            val target = units
                .filter { it.isAlive && !it.isHiddenInside && it.faction != u.faction && u.distanceTo(it) <= u.type.attackRange }
                .minByOrNull { u.distanceTo(it) }
            if (target != null) {
                combat.fireAtUnit(u, target)
            }
        }
    }

    fun handleWorldTap(wx: Float, wy: Float) {
        val (gx, gy) = map.worldToGrid(wx, wy)
        if (!map.inBounds(gx, gy)) return
        val iso = map.worldToIso(wx, wy)
        val selected = units.filter { it.isAlive && it.isSelected }

        // Artillery Barrage Mode
        if (artilleryGroundMode) {
            artilleryGroundMode = false
            selected.filter { it.type.isIndirectArtillery }.forEach { arty ->
                arty.clearOrders()
                arty.attackGroundTarget = iso.x to iso.y
            }
            return
        }

        // 1. Check if tapping a Unit
        val tappedUnit = units
            .filter { it.isAlive && !it.isHiddenInside && it.distanceTo(iso.x, iso.y) <= 1.15f }
            .minByOrNull { it.distanceTo(iso.x, iso.y) }

        if (tappedUnit != null) {
            if (tappedUnit.faction == Faction.ALLIES) {
                // If selected Engineers/Supply Trucks tap a damaged friendly vehicle -> Repair!
                if (selected.isNotEmpty() && selected.any { it.type.canRepair } &&
                    tappedUnit.type.isVehicle && tappedUnit.hp < tappedUnit.type.maxHp
                ) {
                    selected.filter { it.type.canRepair }.forEach { orderRepair(it, tappedUnit) }
                    return
                }
                // If selected Infantry tap a friendly Supply Truck -> Board!
                if (selected.isNotEmpty() && selected.all { !it.type.isVehicle } &&
                    tappedUnit.type.cargoCapacity > tappedUnit.passengers.size
                ) {
                    selected.forEach { orderBoardTruck(it, tappedUnit) }
                    return
                }
                // Otherwise select this friendly unit
                units.forEach { it.isSelected = false }
                selectedBuilding = null
                tappedUnit.isSelected = true
                return
            } else if (fog.isVisible(tappedUnit.gridX, tappedUnit.gridY) && selected.isNotEmpty()) {
                // Attack tapped Axis unit!
                selected.forEach { u ->
                    u.clearOrders()
                    u.attackTarget = tappedUnit
                    if (u.distanceTo(tappedUnit) > u.type.attackRange) {
                        val p = AStarPathfinder.findPath(map, u.gridX, u.gridY, tappedUnit.gridX, tappedUnit.gridY, u.type.isVehicle)
                        u.setPath(p)
                    }
                }
                return
            }
        }

        // 2. Check if tapping an intact Building (Mansion / Bunker)
        val tappedBuilding = map.getBuildingAt(gx, gy)
        if (tappedBuilding != null && tappedBuilding.type.maxGarrisonCapacity > 0) {
            if (selected.isNotEmpty() && selected.all { !it.type.isVehicle }) {
                selected.forEach { orderGarrisonBuilding(it, tappedBuilding) }
            } else {
                units.forEach { it.isSelected = false }
                selectedBuilding = tappedBuilding
            }
            return
        }

        // 3. Move selected units to tapped tile with squad formation spread
        if (selected.isNotEmpty()) {
            selectedBuilding = null
            selected.forEachIndexed { idx, u ->
                u.clearOrders()
                val offsetX = (idx % 3) - 1
                val offsetY = (idx / 3) - 1
                val destX = (gx + offsetX).coerceIn(0, map.width - 1)
                val destY = (gy + offsetY).coerceIn(0, map.height - 1)
                val p = AStarPathfinder.findPath(map, u.gridX, u.gridY, destX, destY, u.type.isVehicle)
                u.setPath(p)
            }
        }
    }

    fun orderRepair(helper: UnitEntity, damaged: UnitEntity) {
        helper.clearOrders()
        helper.repairTarget = damaged
        val p = AStarPathfinder.findPath(map, helper.gridX, helper.gridY, damaged.gridX, damaged.gridY, helper.type.isVehicle)
        helper.setPath(p)
    }

    fun orderBoardTruck(soldier: UnitEntity, truck: UnitEntity) {
        soldier.clearOrders()
        soldier.boardTarget = truck
        val p = AStarPathfinder.findPath(map, soldier.gridX, soldier.gridY, truck.gridX, truck.gridY, false)
        soldier.setPath(p)
    }

    fun orderGarrisonBuilding(soldier: UnitEntity, bldg: MapBuilding) {
        soldier.clearOrders()
        soldier.garrisonTarget = bldg
        val p = AStarPathfinder.findPath(map, soldier.gridX, soldier.gridY, bldg.gridX, bldg.gridY, false)
        soldier.setPath(p)
    }

    fun unloadPassengers(truck: UnitEntity) {
        if (truck.passengers.isEmpty()) return
        val list = truck.passengers.toList()
        truck.passengers.clear()
        list.forEachIndexed { idx, p ->
            p.boardedTransport = null
            p.gx = truck.gx + ((idx % 2) * 0.8f - 0.4f)
            p.gy = truck.gy - 0.9f - (idx / 2) * 0.6f
            p.isSelected = true
        }
        mission.log("Infantry deployed from ${truck.type.displayName}.")
    }

    fun evacuateBuilding(bldg: MapBuilding) {
        if (bldg.garrisonedUnits.isEmpty()) return
        val list = bldg.garrisonedUnits.toList()
        bldg.garrisonedUnits.clear()
        list.forEachIndexed { idx, p ->
            p.garrisonedBuilding = null
            p.gx = bldg.gridX + 0.5f + ((idx % 2) * 0.8f - 0.4f)
            p.gy = bldg.gridY - 0.7f
            p.isSelected = true
        }
        selectedBuilding = null
        mission.log("Squad exited ${bldg.type.displayName}.")
    }

    fun selectUnitsInScreenBox(p1: Vector2, p2: Vector2) {
        val minX = min(p1.x, p2.x)
        val maxX = max(p1.x, p2.x)
        val minY = min(p1.y, p2.y)
        val maxY = max(p1.y, p2.y)

        units.forEach { it.isSelected = false }
        selectedBuilding = null

        val wp = Vector2()
        val sp = Vector3()
        for (u in units) {
            if (!u.isAlive || u.isHiddenInside || u.faction != Faction.ALLIES) continue
            map.isoToWorld(u.gx, u.gy, wp)
            sp.set(wp.x, wp.y, 0f)
            worldCamera.project(sp)
            if (sp.x in minX..maxX && sp.y in minY..maxY) {
                u.isSelected = true
            }
        }
    }

    private fun renderWorld() {
        val art = game.artFactory
        val wp = Vector2()

        // Frustum bounds in world space for fast culling
        val halfViewW = worldCamera.viewportWidth * worldCamera.zoom * 0.65f
        val halfViewH = worldCamera.viewportHeight * worldCamera.zoom * 0.65f
        val minWx = worldCamera.position.x - halfViewW
        val maxWx = worldCamera.position.x + halfViewW
        val minWy = worldCamera.position.y - halfViewH
        val maxWy = worldCamera.position.y + halfViewH

        // Pass 1: Isometric Ground Tiles (Back-to-Front painter's order)
        for (sum in (map.width + map.height - 2) downTo 0) {
            for (gx in 0 until map.width) {
                val gy = sum - gx
                if (gy !in 0 until map.height) continue
                if (!fog.isExplored(gx, gy)) continue

                map.isoToWorld(gx.toFloat(), gy.toFloat(), wp)
                if (wp.x < minWx || wp.x > maxWx || wp.y < minWy || wp.y > maxWy) continue

                val visible = fog.isVisible(gx, gy)
                batch.setColor(if (visible) 1f else 0.48f, if (visible) 1f else 0.48f, if (visible) 1f else 0.54f, 1f)
                val region = art.tileRegions[map.getTile(gx, gy)] ?: continue
                batch.draw(region, wp.x - IsoMap.HALF_W, wp.y - IsoMap.HALF_H, IsoMap.TILE_WIDTH, IsoMap.TILE_HEIGHT)
            }
        }

        // Pass 2: Shell Craters
        batch.setColor(1f, 1f, 1f, 0.85f)
        for (c in combat.craters) {
            if (!fog.isExplored(c.x, c.y)) continue
            map.isoToWorld(c.x + 0.5f, c.y + 0.5f, wp)
            batch.draw(art.craterRegion, wp.x - 18f, wp.y - 9f, 36f, 18f)
        }

        // Pass 3: Depth-Sorted Buildings & Units (Painter's Algorithm by gx + gy descending)
        data class RenderItem(val depth: Float, val draw: () -> Unit)
        val drawables = ArrayList<RenderItem>(map.buildings.size + units.size)

        for (b in map.buildings) {
            if (!fog.isExplored(b.gridX, b.gridY)) continue
            val depth = (b.gridX + b.gridY).toFloat()
            drawables.add(RenderItem(depth) {
                map.isoToWorld(b.gridX + 0.5f, b.gridY + 0.5f, wp)
                val vis = fog.isVisible(b.gridX, b.gridY)
                batch.setColor(if (vis) 1f else 0.5f, if (vis) 1f else 0.5f, if (vis) 1f else 0.55f, 1f)
                val reg = if (b.isDestroyed) art.buildingRuinedRegions[b.type] else art.buildingIntactRegions[b.type]
                if (reg != null) {
                    val rw = reg.regionWidth.toFloat()
                    val rh = reg.regionHeight.toFloat()
                    batch.draw(reg, wp.x - rw * 0.5f, wp.y - 12f, rw, rh)
                }
                // Garrisoned flag indicator
                if (!b.isDestroyed && b.garrisonedUnits.isNotEmpty()) {
                    batch.setColor(Color.GREEN)
                    batch.draw(art.whitePixel, wp.x - 8f, wp.y + 42f, 16f, 4f)
                }
            })
        }

        for (u in units) {
            if (!u.isAlive || u.isHiddenInside) continue
            if (u.faction == Faction.AXIS && !fog.isVisible(u.gridX, u.gridY)) continue

            val depth = u.gx + u.gy
            drawables.add(RenderItem(depth) {
                map.isoToWorld(u.gx, u.gy, wp)

                // Selection Ring
                if (u.isSelected) {
                    batch.setColor(Color.WHITE)
                    batch.draw(art.selectionCircle, wp.x - 22f, wp.y - 11f, 44f, 22f)
                }

                val animReg = art.sprites.getInfantryFrame(u)
                val reg = animReg ?: art.unitRegions[u.faction to u.type]
                if (reg != null) {
                    batch.setColor(Color.WHITE)
                    if (animReg != null) {
                        batch.draw(reg, wp.x - 24f, wp.y - 6f, 48f, 48f)
                    } else {
                        val scaleY = if (!u.type.isVehicle && u.isProne) 0.65f else 1.0f
                        batch.draw(reg, wp.x - 18f, wp.y - 8f, 36f, 36f * scaleY)
                    }
                }

                // Sudden Strike Style Health Bar (Green -> Yellow -> Red)
                val hpRatio = (u.hp / u.type.maxHp).coerceIn(0f, 1f)
                if (u.isSelected || hpRatio < 0.99f) {
                    val barW = if (u.type.isVehicle) 28f else 18f
                    batch.setColor(0.1f, 0.1f, 0.1f, 0.85f)
                    batch.draw(art.whitePixel, wp.x - barW * 0.5f, wp.y + 26f, barW, 4f)
                    batch.setColor(
                        if (hpRatio > 0.5f) Color.GREEN else if (hpRatio > 0.25f) Color.YELLOW else Color.RED
                    )
                    batch.draw(art.whitePixel, wp.x - barW * 0.5f, wp.y + 26f, barW * hpRatio, 4f)
                }
            })
        }

        drawables.sortByDescending { it.depth }
        drawables.forEach { it.draw() }

        // Pass 4: Projectiles & Smoke Particles
        for (p in combat.projectilePool) {
            if (!p.active) continue
            map.isoToWorld(p.x, p.y, wp)
            val arcLift = if (p.isArtilleryArc) MathUtils.sin(p.progress * MathUtils.PI) * 55f else 6f
            batch.setColor(if (p.isExplosive) Color.ORANGE else Color.YELLOW)
            val sz = if (p.isExplosive) 5f else 3f
            batch.draw(art.whitePixel, wp.x - sz * 0.5f, wp.y + arcLift, sz, sz)
        }

        for (pt in combat.particlePool) {
            if (!pt.active) continue
            map.isoToWorld(pt.x, pt.y, wp)
            val progress = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val alpha = (1f - progress).coerceIn(0f, 1f)
            val effReg = art.sprites.getEffectFrame(pt.kind, progress, pt.angleDeg, pt.isVehicleMuzzle)
            if (effReg != null) {
                batch.setColor(1f, 1f, 1f, if (pt.kind == com.ww2tactics.game.combat.EffectKind.SMOKE) alpha * 0.75f else alpha)
                batch.draw(effReg, wp.x - pt.size * 0.5f, wp.y - pt.size * 0.25f, pt.size, pt.size)
            } else {
                if (pt.isFire) batch.setColor(1f, 0.45f, 0.1f, alpha)
                else batch.setColor(0.35f, 0.35f, 0.35f, alpha * 0.65f)
                batch.draw(art.whitePixel, wp.x - pt.size * 0.5f, wp.y + 10f, pt.size, pt.size)
            }
        }

        batch.setColor(Color.WHITE)
    }

    private fun renderSelectionBoxOverlay() {
        if (!inputController.isDraggingBox) return
        val art = game.artFactory
        val p1 = inputController.boxStartScreen
        val p2 = inputController.boxEndScreen
        val x = min(p1.x, p2.x)
        val y = min(p1.y, p2.y)
        val w = abs(p1.x - p2.x)
        val h = abs(p1.y - p2.y)

        batch.setColor(0.2f, 0.9f, 0.2f, 0.18f)
        batch.draw(art.whitePixel, x, y, w, h)
        batch.setColor(0.2f, 0.95f, 0.2f, 0.95f)
        batch.draw(art.whitePixel, x, y, w, 2f)
        batch.draw(art.whitePixel, x, y + h, w, 2f)
        batch.draw(art.whitePixel, x, y, 2f, h)
        batch.draw(art.whitePixel, x + w, y, 2f, h)
        batch.setColor(Color.WHITE)
    }

    override fun dispose() {
        batch.dispose()
    }
}
