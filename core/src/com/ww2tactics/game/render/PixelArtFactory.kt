package com.ww2tactics.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.ww2tactics.game.entity.Faction
import com.ww2tactics.game.entity.UnitType
import com.ww2tactics.game.map.BuildingType
import com.ww2tactics.game.map.TileType
import kotlin.math.abs
import kotlin.random.Random

/**
 * Phase 1: Enforces 100% Native pixel sharpness with TextureFilter.Nearest immediately.
 * Automatically loads custom Mythryl Studio / Tiny Warfare PNGs from assets/sprites/ if present,
 * or generates crisp isometric pixel-art textures procedurally as ready-to-play defaults.
 */
class PixelArtFactory {
    private val managedTextures = mutableListOf<Texture>()
    val tileRegions = mutableMapOf<TileType, TextureRegion>()
    val buildingIntactRegions = mutableMapOf<BuildingType, TextureRegion>()
    val buildingRuinedRegions = mutableMapOf<BuildingType, TextureRegion>()
    val unitRegions = mutableMapOf<Pair<Faction, UnitType>, TextureRegion>()
    val sprites = SpriteAssetLoader()

    lateinit var whitePixel: TextureRegion
        private set
    lateinit var selectionCircle: TextureRegion
        private set
    lateinit var craterRegion: TextureRegion
        private set
    lateinit var font: BitmapFont
        private set

    fun initialize() {
        font = BitmapFont().apply {
            region.texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
            data.setScale(1.15f)
        }

        whitePixel = createSolidPixel(Color.WHITE)
        selectionCircle = createSelectionRing(44, 22)
        craterRegion = createCrater(36, 18)

        generateTiles()
        generateBuildings()
        generateUnits()
        sprites.loadAll(managedTextures)
    }

    private fun registerNearest(pixmap: Pixmap): TextureRegion {
        val tex = Texture(pixmap)
        // Enforce Nearest Neighbor filtering immediately (zero blur at any zoom)
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        pixmap.dispose()
        managedTextures.add(tex)
        return TextureRegion(tex)
    }

    private fun tryLoadCustomOrFallback(path: String, fallback: () -> TextureRegion): TextureRegion {
        val handle = Gdx.files.internal(path)
        return if (handle.exists()) {
            val tex = Texture(handle)
            tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
            managedTextures.add(tex)
            TextureRegion(tex)
        } else {
            fallback()
        }
    }

    private fun createSolidPixel(color: Color): TextureRegion {
        val pm = Pixmap(2, 2, Pixmap.Format.RGBA8888)
        pm.setColor(color)
        pm.fill()
        return registerNearest(pm)
    }

    private fun createSelectionRing(w: Int, h: Int): TextureRegion {
        val pm = Pixmap(w, h, Pixmap.Format.RGBA8888)
        pm.setColor(0f, 0f, 0f, 0f)
        pm.fill()
        val cx = w / 2f
        val cy = h / 2f
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = (x - cx) / (w * 0.45f)
                val dy = (y - cy) / (h * 0.45f)
                val d = dx * dx + dy * dy
                if (d in 0.72f..1.0f) {
                    pm.setColor(0.22f, 0.95f, 0.25f, 0.95f)
                    pm.drawPixel(x, y)
                }
            }
        }
        return registerNearest(pm)
    }

    private fun createCrater(w: Int, h: Int): TextureRegion {
        val pm = Pixmap(w, h, Pixmap.Format.RGBA8888)
        val cx = w / 2f
        val cy = h / 2f
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = (x - cx) / (w * 0.44f)
                val dy = (y - cy) / (h * 0.44f)
                val d = dx * dx + dy * dy
                if (d < 0.55f) {
                    pm.setColor(0.12f, 0.10f, 0.08f, 0.9f)
                    pm.drawPixel(x, y)
                } else if (d < 0.95f) {
                    pm.setColor(0.26f, 0.21f, 0.15f, 0.75f)
                    pm.drawPixel(x, y)
                }
            }
        }
        return registerNearest(pm)
    }

    private fun drawIsoDiamond(pm: Pixmap, baseColor: Color, noiseAmt: Float, seed: Int) {
        val w = pm.width
        val h = pm.height
        val hw = w / 2f
        val hh = h / 2f
        val rng = Random(seed)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val nx = abs(x - hw + 0.5f) / hw
                val ny = abs(y - hh + 0.5f) / hh
                if (nx + ny <= 1.0f) {
                    val delta = (rng.nextFloat() - 0.5f) * noiseAmt
                    val edgeShade = if (nx + ny > 0.92f) -0.05f else 0f
                    pm.setColor(
                        (baseColor.r + delta + edgeShade).coerceIn(0f, 1f),
                        (baseColor.g + delta + edgeShade).coerceIn(0f, 1f),
                        (baseColor.b + delta + edgeShade).coerceIn(0f, 1f),
                        1f
                    )
                    pm.drawPixel(x, y)
                }
            }
        }
    }

    private fun generateTiles() {
        val w = 64
        val h = 32
        TileType.values().forEachIndexed { idx, type ->
            tileRegions[type] = tryLoadCustomOrFallback("sprites/tile_${type.name.lowercase()}.png") {
                val pm = Pixmap(w, h, Pixmap.Format.RGBA8888)
                when (type) {
                    TileType.GRASS -> drawIsoDiamond(pm, Color(0.29f, 0.42f, 0.19f, 1f), 0.07f, 101 + idx)
                    TileType.DIRT -> drawIsoDiamond(pm, Color(0.45f, 0.36f, 0.24f, 1f), 0.08f, 202 + idx)
                    TileType.COBBLESTONE -> {
                        drawIsoDiamond(pm, Color(0.42f, 0.43f, 0.41f, 1f), 0.11f, 303 + idx)
                        // Subtle stone grid pattern
                        pm.setColor(0.28f, 0.29f, 0.28f, 0.7f)
                        for (x in 16..48 step 4) {
                            pm.drawPixel(x, 14)
                            pm.drawPixel(x + 2, 18)
                        }
                    }
                    TileType.RAILWAY -> {
                        drawIsoDiamond(pm, Color(0.36f, 0.31f, 0.24f, 1f), 0.06f, 404 + idx)
                        // Wooden sleepers & steel rails along NW-SE iso axis
                        for (t in -12..12 step 3) {
                            val cx = 32 + t * 2
                            val cy = 16 + t
                            pm.setColor(0.22f, 0.15f, 0.10f, 1f)
                            pm.drawLine(cx - 4, cy + 2, cx + 4, cy - 2)
                        }
                        pm.setColor(0.68f, 0.72f, 0.76f, 1f)
                        pm.drawLine(14, 9, 46, 25)
                        pm.drawLine(18, 7, 50, 23)
                    }
                    TileType.WATER -> {
                        drawIsoDiamond(pm, Color(0.15f, 0.33f, 0.49f, 1f), 0.05f, 505 + idx)
                        pm.setColor(0.28f, 0.49f, 0.66f, 0.8f)
                        pm.drawLine(24, 14, 34, 14)
                        pm.drawLine(28, 19, 39, 19)
                    }
                    TileType.BRIDGE -> {
                        drawIsoDiamond(pm, Color(0.44f, 0.30f, 0.16f, 1f), 0.05f, 606 + idx)
                        pm.setColor(0.25f, 0.16f, 0.08f, 1f)
                        pm.drawLine(16, 8, 48, 24)
                        pm.drawLine(16, 24, 48, 8)
                    }
                    TileType.RUINS -> {
                        drawIsoDiamond(pm, Color(0.30f, 0.27f, 0.24f, 1f), 0.14f, 707 + idx)
                    }
                }
                registerNearest(pm)
            }
        }
    }

    private fun generateBuildings() {
        // Mansion / House (64x64 isometric sprite)
        buildingIntactRegions[BuildingType.MANSION] = tryLoadCustomOrFallback("sprites/mansion.png") {
            val pm = Pixmap(64, 64, Pixmap.Format.RGBA8888)
            // Walls (left & right isometric faces)
            pm.setColor(0.76f, 0.72f, 0.64f, 1f)
            pm.fillRectangle(14, 28, 18, 22)
            pm.setColor(0.60f, 0.56f, 0.49f, 1f)
            pm.fillRectangle(32, 28, 18, 22)
            // Timber beams & Windows
            pm.setColor(0.24f, 0.18f, 0.13f, 1f)
            pm.drawRectangle(14, 28, 18, 22)
            pm.drawRectangle(32, 28, 18, 22)
            pm.setColor(0.18f, 0.24f, 0.30f, 1f)
            pm.fillRectangle(18, 34, 4, 5)
            pm.fillRectangle(25, 34, 4, 5)
            pm.fillRectangle(36, 34, 4, 5)
            pm.fillRectangle(43, 34, 4, 5)
            // Pitched Roof (terracotta/slate)
            for (i in 0 until 16) {
                pm.setColor(0.55f, 0.24f, 0.19f, 1f)
                pm.drawLine(12 + i, 28 - i, 32, 28 - i)
                pm.setColor(0.42f, 0.18f, 0.14f, 1f)
                pm.drawLine(32, 28 - i, 52 - i, 28 - i)
            }
            registerNearest(pm)
        }

        buildingRuinedRegions[BuildingType.MANSION] = createCrater(56, 28)

        // Tree (48x56)
        buildingIntactRegions[BuildingType.TREE] = tryLoadCustomOrFallback("sprites/tree.png") {
            val pm = Pixmap(48, 56, Pixmap.Format.RGBA8888)
            // Trunk
            pm.setColor(0.32f, 0.21f, 0.12f, 1f)
            pm.fillRectangle(22, 34, 4, 14)
            // Foliage clusters
            pm.setColor(0.16f, 0.34f, 0.13f, 1f)
            pm.fillCircle(24, 26, 13)
            pm.setColor(0.23f, 0.44f, 0.17f, 1f)
            pm.fillCircle(21, 22, 10)
            pm.setColor(0.29f, 0.51f, 0.20f, 1f)
            pm.fillCircle(26, 19, 7)
            registerNearest(pm)
        }
        buildingRuinedRegions[BuildingType.TREE] = createCrater(28, 14)

        // Sandbag Bunker (48x32)
        buildingIntactRegions[BuildingType.BUNKER] = tryLoadCustomOrFallback("sprites/bunker.png") {
            val pm = Pixmap(48, 32, Pixmap.Format.RGBA8888)
            pm.setColor(0.58f, 0.52f, 0.36f, 1f)
            pm.fillRectangle(10, 12, 28, 12)
            pm.setColor(0.34f, 0.30f, 0.20f, 1f)
            pm.drawRectangle(10, 12, 28, 12)
            pm.drawLine(10, 18, 38, 18)
            pm.drawLine(19, 12, 19, 24)
            pm.drawLine(29, 12, 29, 24)
            registerNearest(pm)
        }
        buildingRuinedRegions[BuildingType.BUNKER] = createCrater(36, 18)

        // Wooden Fence (48x32)
        buildingIntactRegions[BuildingType.FENCE] = tryLoadCustomOrFallback("sprites/fence.png") {
            val pm = Pixmap(48, 32, Pixmap.Format.RGBA8888)
            pm.setColor(0.84f, 0.82f, 0.76f, 1f)
            pm.drawLine(8, 12, 40, 24)
            pm.drawLine(8, 16, 40, 28)
            for (p in 10..38 step 7) {
                val py = 12 + ((p - 8) * 12) / 32
                pm.fillRectangle(p, py - 3, 2, 9)
            }
            registerNearest(pm)
        }
        buildingRuinedRegions[BuildingType.FENCE] = createCrater(24, 12)
    }

    private fun generateUnits() {
        for (faction in Faction.values()) {
            val primary = when (faction) {
                Faction.ALLIES -> Color(0.28f, 0.44f, 0.24f, 1f) // Olive Drab
                Faction.AXIS -> Color(0.34f, 0.37f, 0.40f, 1f)   // Feldgrau / Panzer Grey
            }
            val trim = when (faction) {
                Faction.ALLIES -> Color(0.85f, 0.82f, 0.35f, 1f)
                Faction.AXIS -> Color(0.85f, 0.25f, 0.22f, 1f)
            }

            for (type in UnitType.values()) {
                val key = faction to type
                val customPath = "sprites/${faction.name.lowercase()}_${type.name.lowercase()}.png"
                unitRegions[key] = tryLoadCustomOrFallback(customPath) {
                    val pm = Pixmap(36, 36, Pixmap.Format.RGBA8888)
                    when (type) {
                        UnitType.RIFLEMAN, UnitType.AT_SOLDIER, UnitType.MEDIC, UnitType.ENGINEER -> {
                            // Shadow
                            pm.setColor(0f, 0f, 0f, 0.45f)
                            pm.fillRectangle(14, 26, 8, 3)
                            // Body
                            pm.setColor(primary)
                            pm.fillRectangle(15, 16, 6, 10)
                            // Helmet
                            pm.setColor(primary.r * 0.85f, primary.g * 0.85f, primary.b * 0.85f, 1f)
                            pm.fillRectangle(15, 12, 6, 4)
                            // Role indicator (Red cross for Medic, Wrench/Yellow for Engineer, Launcher for AT)
                            when (type) {
                                UnitType.MEDIC -> {
                                    pm.setColor(Color.WHITE)
                                    pm.fillRectangle(16, 13, 4, 2)
                                    pm.setColor(Color.RED)
                                    pm.drawPixel(17, 13)
                                    pm.drawPixel(18, 13)
                                }
                                UnitType.ENGINEER -> {
                                    pm.setColor(Color.GOLD)
                                    pm.fillRectangle(16, 13, 4, 2)
                                }
                                UnitType.AT_SOLDIER -> {
                                    pm.setColor(0.15f, 0.15f, 0.15f, 1f)
                                    pm.drawLine(11, 14, 25, 18)
                                }
                                else -> {
                                    pm.setColor(0.2f, 0.16f, 0.12f, 1f)
                                    pm.drawLine(14, 19, 24, 17)
                                }
                            }
                        }
                        UnitType.SCOUT_CAR -> {
                            pm.setColor(0f, 0f, 0f, 0.45f)
                            pm.fillRectangle(8, 22, 20, 7)
                            pm.setColor(primary)
                            pm.fillRectangle(9, 15, 18, 9)
                            pm.setColor(trim)
                            pm.fillRectangle(15, 17, 5, 4)
                            pm.setColor(0.12f, 0.12f, 0.12f, 1f)
                            pm.fillRectangle(10, 23, 4, 3)
                            pm.fillRectangle(22, 23, 4, 3)
                        }
                        UnitType.MEDIUM_TANK, UnitType.HEAVY_TANK -> {
                            val extra = if (type == UnitType.HEAVY_TANK) 2 else 0
                            pm.setColor(0f, 0f, 0f, 0.5f)
                            pm.fillRectangle(5 - extra, 22, 26 + extra * 2, 8)
                            // Tracks
                            pm.setColor(0.16f, 0.16f, 0.16f, 1f)
                            pm.fillRectangle(6 - extra, 20, 24 + extra * 2, 7)
                            // Hull
                            pm.setColor(primary)
                            pm.fillRectangle(7 - extra, 15, 22 + extra * 2, 7)
                            // Turret
                            pm.setColor(primary.r * 1.12f, primary.g * 1.12f, primary.b * 1.12f, 1f)
                            pm.fillRectangle(12, 10, 12, 6)
                            // Gun Barrel
                            pm.setColor(0.18f, 0.18f, 0.18f, 1f)
                            pm.fillRectangle(23, 12, 10 + extra, 2)
                            // Faction Star/Cross
                            pm.setColor(trim)
                            pm.fillRectangle(16, 17, 3, 3)
                        }
                        UnitType.ARTILLERY -> {
                            pm.setColor(0f, 0f, 0f, 0.45f)
                            pm.fillRectangle(8, 23, 20, 6)
                            pm.setColor(primary)
                            pm.fillRectangle(10, 17, 14, 7)
                            pm.setColor(0.18f, 0.18f, 0.18f, 1f)
                            pm.drawLine(18, 18, 31, 9)
                            pm.drawLine(18, 19, 31, 10)
                        }
                        UnitType.SUPPLY_TRUCK -> {
                            pm.setColor(0f, 0f, 0f, 0.45f)
                            pm.fillRectangle(6, 23, 24, 6)
                            // Cargo canopy
                            pm.setColor(primary.r * 0.9f, primary.g * 0.95f, primary.b * 0.8f, 1f)
                            pm.fillRectangle(7, 13, 15, 11)
                            // Cab
                            pm.setColor(primary)
                            pm.fillRectangle(22, 15, 7, 9)
                            // Red/White medical & supply cross on canopy
                            pm.setColor(Color.WHITE)
                            pm.fillRectangle(12, 16, 5, 5)
                            pm.setColor(Color.RED)
                            pm.drawLine(14, 16, 14, 20)
                            pm.drawLine(12, 18, 16, 18)
                        }
                    }
                    registerNearest(pm)
                }
            }
        }
    }

    fun dispose() {
        managedTextures.forEach { it.dispose() }
        managedTextures.clear()
        font.dispose()
    }
}
