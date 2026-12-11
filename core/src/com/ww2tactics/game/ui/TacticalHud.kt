package com.ww2tactics.game.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.ww2tactics.game.entity.Faction
import com.ww2tactics.game.map.IsoMap
import com.ww2tactics.game.map.TileType
import com.ww2tactics.game.render.PixelArtFactory
import com.ww2tactics.game.screen.BattleScreen
import com.ww2tactics.game.vision.FogOfWarSystem

/**
 * Phase 4: Sudden Strike 2 HUD (Bottom-Left Diamond Minimap, 3x3 Command Grid, Active Pause & Radio Log).
 */
class TacticalHud(
    private val screen: BattleScreen,
    private val art: PixelArtFactory,
    private val map: IsoMap,
    private val worldCamera: OrthographicCamera
) {
    private val minimapRect = Rectangle(12f, 12f, 190f, 130f)
    private val commandButtons = Array(9) { Rectangle() }
    private val pauseButtonRect = Rectangle()
    private val statusPanelRect = Rectangle()

    private val labels = arrayOf(
        "BOX SEL", "PRONE", "STOP",
        "REPAIR", "BOARD", "UNLOAD",
        "HOLD FIRE", "ARTY FIRE", "DESELECT"
    )

    fun layout(screenW: Float, screenH: Float) {
        val mmW = (screenH * 0.34f).coerceIn(170f, 240f)
        val mmH = mmW * 0.68f
        minimapRect.set(10f, 10f, mmW, mmH)

        val btnSize = (mmH / 3f).coerceAtLeast(46f)
        val gridStartX = minimapRect.x + minimapRect.width + 8f
        for (idx in 0 until 9) {
            val col = idx % 3
            val row = 2 - (idx / 3) // Top row = 0..2
            commandButtons[idx].set(
                gridStartX + col * (btnSize + 3f),
                10f + row * (btnSize + 3f),
                btnSize,
                btnSize
            )
        }

        val rightStartX = gridStartX + 3 * (btnSize + 3f) + 6f
        val availW = (screenW - rightStartX - 12f).coerceAtLeast(150f)
        pauseButtonRect.set(rightStartX, 10f + btnSize + 4f, availW, btnSize * 1.4f)
        statusPanelRect.set(rightStartX, 10f, availW, btnSize)
    }

    fun isScreenPointInHud(sx: Float, sy: Float): Boolean {
        if (minimapRect.contains(sx, sy)) return true
        if (pauseButtonRect.contains(sx, sy)) return true
        if (statusPanelRect.contains(sx, sy)) return true
        return commandButtons.any { it.contains(sx, sy) }
    }

    fun handleTap(sx: Float, sy: Float): Boolean {
        // 1. Tap Diamond Minimap -> Jump Camera
        if (minimapRect.contains(sx, sy)) {
            val nx = ((sx - minimapRect.x) / minimapRect.width - 0.5f) * 2f
            val ny = (sy - minimapRect.y) / minimapRect.height
            val gx = ((nx + ny) * 0.5f * map.width).coerceIn(0f, map.width - 1f)
            val gy = ((ny - nx) * 0.5f * map.height).coerceIn(0f, map.height - 1f)
            val wp = map.isoToWorld(gx, gy)
            worldCamera.position.set(wp.x, wp.y, 0f)
            return true
        }

        // 2. Tap Active Pause Button
        if (pauseButtonRect.contains(sx, sy)) {
            screen.isPaused = !screen.isPaused
            screen.mission.log(if (screen.isPaused) "Commander paused game." else "Commander resumed game.")
            return true
        }

        // 3. Tap 3x3 Command Grid
        for (idx in commandButtons.indices) {
            if (commandButtons[idx].contains(sx, sy)) {
                executeCommand(idx)
                return true
            }
        }
        return false
    }

    private fun executeCommand(idx: Int) {
        val selected = screen.units.filter { it.isAlive && it.isSelected }
        when (idx) {
            0 -> screen.boxSelectMode = !screen.boxSelectMode
            1 -> selected.filter { !it.type.isVehicle }.forEach { it.isProne = !it.isProne }
            2 -> selected.forEach { it.clearOrders() }
            3 -> {
                // Auto-find nearest damaged friendly vehicle for selected Engineers/Supply Trucks
                val damaged = screen.units.firstOrNull {
                    it.isAlive && it.faction == Faction.ALLIES && it.type.isVehicle && it.hp < it.type.maxHp
                }
                if (damaged != null) {
                    selected.filter { it.type.canRepair }.forEach { screen.orderRepair(it, damaged) }
                }
            }
            4 -> {
                // Board nearest Supply Truck or Mansion
                val truck = screen.units.firstOrNull {
                    it.isAlive && it.faction == Faction.ALLIES && it.type.cargoCapacity > it.passengers.size
                }
                if (truck != null) {
                    selected.filter { !it.type.isVehicle }.forEach { screen.orderBoardTruck(it, truck) }
                }
            }
            5 -> {
                // Unload all passengers from selected Trucks or selected Building
                selected.forEach { screen.unloadPassengers(it) }
                screen.selectedBuilding?.let { screen.evacuateBuilding(it) }
            }
            6 -> selected.forEach { it.holdFire = !it.holdFire }
            7 -> {
                screen.artilleryGroundMode = !screen.artilleryGroundMode
                if (screen.artilleryGroundMode) {
                    screen.mission.log("Tap target area for artillery barrage.")
                }
            }
            8 -> {
                screen.units.forEach { it.isSelected = false }
                screen.selectedBuilding = null
                screen.boxSelectMode = false
                screen.artilleryGroundMode = false
            }
        }
    }

    fun render(batch: SpriteBatch, fog: FogOfWarSystem) {
        val sw = Gdx.graphics.width.toFloat()
        val sh = Gdx.graphics.height.toFloat()
        layout(sw, sh)

        // Top Mission Objective Banner
        batch.setColor(0.08f, 0.10f, 0.08f, 0.85f)
        batch.draw(art.whitePixel, 10f, sh - 34f, sw - 20f, 26f)
        art.font.color = Color(0.85f, 0.95f, 0.65f, 1f)
        art.font.draw(batch, screen.mission.objectiveTitle, 18f, sh - 15f)

        // Radio Mission Log above Minimap (Sudden Strike 2 style green/white text)
        var logY = minimapRect.y + minimapRect.height + 18f
        for (line in screen.mission.radioLogs.reversed()) {
            art.font.color = if (line.startsWith("Commander")) Color(0.35f, 0.95f, 0.35f, 1f) else Color.WHITE
            art.font.draw(batch, line, 14f, logY)
            logY += 17f
        }

        // Steel Frame Background for Bottom-Left HUD
        val totalHudW = statusPanelRect.x + statusPanelRect.width - 6f
        val totalHudH = minimapRect.height + 8f
        batch.setColor(0.16f, 0.18f, 0.17f, 0.94f)
        batch.draw(art.whitePixel, 6f, 6f, totalHudW, totalHudH)

        // Render Diamond Isometric Minimap
        renderMinimap(batch, fog)

        // Render 3x3 Tactical Command Grid
        for (idx in commandButtons.indices) {
            val r = commandButtons[idx]
            val activeHighlight = (idx == 0 && screen.boxSelectMode) || (idx == 7 && screen.artilleryGroundMode)
            batch.setColor(
                if (activeHighlight) 0.25f else 0.24f,
                if (activeHighlight) 0.55f else 0.27f,
                if (activeHighlight) 0.25f else 0.25f,
                1f
            )
            batch.draw(art.whitePixel, r.x, r.y, r.width, r.height)
            batch.setColor(0.45f, 0.48f, 0.45f, 1f)
            drawRectOutline(batch, r.x, r.y, r.width, r.height)

            art.font.color = Color.WHITE
            art.font.data.setScale(0.82f)
            art.font.draw(batch, labels[idx], r.x + 4f, r.y + r.height * 0.62f)
            art.font.data.setScale(1.15f)
        }

        // Active Pause / Resume Button
        batch.setColor(
            if (screen.isPaused) 0.72f else 0.22f,
            if (screen.isPaused) 0.22f else 0.42f,
            0.20f,
            1f
        )
        batch.draw(art.whitePixel, pauseButtonRect.x, pauseButtonRect.y, pauseButtonRect.width, pauseButtonRect.height)
        art.font.color = Color.WHITE
        val pauseText = if (screen.isPaused) "PAUSED (TAP TO RESUME)" else "ACTIVE PAUSE"
        art.font.draw(batch, pauseText, pauseButtonRect.x + 10f, pauseButtonRect.y + pauseButtonRect.height * 0.62f)

        // Selected Unit / Building Status Bar (e.g., "MANSION" or unit HP/Ammo)
        batch.setColor(0.11f, 0.12f, 0.11f, 1f)
        batch.draw(art.whitePixel, statusPanelRect.x, statusPanelRect.y, statusPanelRect.width, statusPanelRect.height)
        val selected = screen.units.filter { it.isAlive && it.isSelected }
        val statusText = when {
            screen.selectedBuilding != null -> {
                val b = screen.selectedBuilding!!
                "${b.type.displayName} | HP:${b.hp.toInt()} | Troops:${b.garrisonedUnits.size}/${b.type.maxGarrisonCapacity}"
            }
            selected.size == 1 -> {
                val u = selected.first()
                val extra = buildString {
                    if (u.isTracked) append(" [TRACKED]")
                    if (u.isProne) append(" [PRONE]")
                    if (u.type.cargoCapacity > 0) append(" Cargo:${u.passengers.size}/${u.type.cargoCapacity}")
                }
                "${u.type.displayName} HP:${u.hp.toInt()}/${u.type.maxHp.toInt()} Ammo:${u.ammo}$extra"
            }
            selected.size > 1 -> "Squad Selected: ${selected.size} Units"
            else -> "Tap unit to command | BOX SEL to drag group"
        }
        art.font.color = Color(0.92f, 0.88f, 0.65f, 1f)
        art.font.draw(batch, statusText, statusPanelRect.x + 8f, statusPanelRect.y + statusPanelRect.height * 0.65f)
    }

    private fun renderMinimap(batch: SpriteBatch, fog: FogOfWarSystem) {
        val cx = minimapRect.x + minimapRect.width * 0.5f
        val baseY = minimapRect.y + 4f
        val hw = (minimapRect.width - 12f) * 0.5f / map.width
        val hh = (minimapRect.height - 8f) * 0.5f / map.height

        for (gx in 0 until map.width) {
            for (gy in 0 until map.height) {
                if (!fog.isExplored(gx, gy)) continue
                val px = cx + (gx - gy) * hw
                val py = baseY + (gx + gy) * hh
                val shade = if (fog.isVisible(gx, gy)) 1.0f else 0.5f
                when (map.getTile(gx, gy)) {
                    TileType.GRASS -> batch.setColor(0.26f * shade, 0.42f * shade, 0.18f * shade, 1f)
                    TileType.COBBLESTONE, TileType.DIRT -> batch.setColor(0.55f * shade, 0.52f * shade, 0.45f * shade, 1f)
                    TileType.RAILWAY -> batch.setColor(0.35f * shade, 0.25f * shade, 0.20f * shade, 1f)
                    TileType.WATER -> batch.setColor(0.15f * shade, 0.35f * shade, 0.65f * shade, 1f)
                    TileType.BRIDGE -> batch.setColor(0.65f * shade, 0.45f * shade, 0.20f * shade, 1f)
                    TileType.RUINS -> batch.setColor(0.3f * shade, 0.3f * shade, 0.3f * shade, 1f)
                }
                batch.draw(art.whitePixel, px, py, 3f, 3f)
            }
        }

        // Draw Unit Dots on Minimap
        for (u in screen.units) {
            if (!u.isAlive || u.isHiddenInside) continue
            if (u.faction == Faction.AXIS && !fog.isVisible(u.gridX, u.gridY)) continue
            val px = cx + (u.gx - u.gy) * hw
            val py = baseY + (u.gx + u.gy) * hh
            batch.setColor(if (u.faction == Faction.ALLIES) Color.GREEN else Color.RED)
            batch.draw(art.whitePixel, px - 1f, py - 1f, 4f, 4f)
        }

        // Camera Viewport Indicator
        val camIso = map.worldToIso(worldCamera.position.x, worldCamera.position.y)
        val cpx = cx + (camIso.x - camIso.y) * hw
        val cpy = baseY + (camIso.x + camIso.y) * hh
        batch.setColor(Color.WHITE)
        drawRectOutline(batch, cpx - 16f, cpy - 10f, 32f, 20f)
    }

    private fun drawRectOutline(batch: SpriteBatch, x: Float, y: Float, w: Float, h: Float) {
        batch.draw(art.whitePixel, x, y, w, 1.5f)
        batch.draw(art.whitePixel, x, y + h - 1.5f, w, 1.5f)
        batch.draw(art.whitePixel, x, y, 1.5f, h)
        batch.draw(art.whitePixel, x + w - 1.5f, y, 1.5f, h)
    }
}
