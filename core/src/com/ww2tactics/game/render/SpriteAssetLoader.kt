package com.ww2tactics.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.ww2tactics.game.combat.EffectKind
import com.ww2tactics.game.entity.Faction
import com.ww2tactics.game.entity.UnitEntity
import com.ww2tactics.game.entity.UnitType
import kotlin.math.roundToInt

class SpriteAssetLoader {
    private val dirs8 = arrayOf("E", "NE", "N", "NW", "W", "SW", "S", "SE")
    private val infantryFrames = mutableMapOf<String, List<TextureRegion>>()
    private val effectFrames = mutableMapOf<String, List<TextureRegion>>()
    var loaded: Boolean = false
        private set

    fun loadAll(managedTextures: MutableList<Texture>) {
        val factions = mapOf(Faction.ALLIES to "allies", Faction.AXIS to "axis")
        val types = mapOf(
            UnitType.RIFLEMAN to "rifleman",
            UnitType.AT_SOLDIER to "at_soldier",
            UnitType.MEDIC to "medic",
            UnitType.ENGINEER to "engineer"
        )
        val states = mapOf("idle" to 1, "walk" to 4, "prone" to 1, "fire" to 2)

        for ((fac, facKey) in factions) {
            for ((ut, typeKey) in types) {
                for ((st, count) in states) {
                    for (d in dirs8) {
                        val list = mutableListOf<TextureRegion>()
                        for (f in 0 until count) {
                            val path = "sprites/units/$facKey/$typeKey/${st}_${d}_${f}.png"
                            loadTex(path, managedTextures)?.let { list.add(it) }
                        }
                        if (list.isNotEmpty()) {
                            infantryFrames["${fac.name}:${ut.name}:$st:$d"] = list
                        }
                    }
                }
            }
        }

        loadSeq("explosion_large", "sprites/effects/explosion/explosion_large", 8, managedTextures)
        loadSeq("explosion_small", "sprites/effects/explosion/explosion_small", 6, managedTextures)
        loadSeq("smoke", "sprites/effects/explosion/smoke_plume", 6, managedTextures)
        loadSeq("debris", "sprites/effects/weather_shrapnel/dirt_debris", 4, managedTextures)
        for (d in arrayOf("e", "ne", "n", "se")) {
            loadSeq("muzzle_tank_$d", "sprites/effects/muzzle_flash/tank_cannon_flash_$d", 4, managedTextures)
            loadSeq("muzzle_rifle_$d", "sprites/effects/muzzle_flash/rifle_flash_$d", 4, managedTextures)
        }
        loaded = infantryFrames.isNotEmpty()
    }

    private fun loadSeq(key: String, prefix: String, count: Int, managed: MutableList<Texture>) {
        val list = mutableListOf<TextureRegion>()
        for (i in 1..count) {
            val num = i.toString().padStart(2, '0')
            loadTex("${prefix}_${num}.png", managed)?.let { list.add(it) }
        }
        if (list.isNotEmpty()) effectFrames[key] = list
    }

    private fun loadTex(path: String, managed: MutableList<Texture>): TextureRegion? {
        val handle = Gdx.files.internal(path)
        if (!handle.exists()) return null
        val tex = Texture(handle)
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        managed.add(tex)
        return TextureRegion(tex)
    }

    private fun dir8FromFacing(facingDeg: Float): String {
        val screenAngle = ((facingDeg + 45f) % 360f + 360f) % 360f
        val idx = ((screenAngle / 45f).roundToInt()) % 8
        return dirs8[idx]
    }

    fun getInfantryFrame(u: UnitEntity): TextureRegion? {
        if (!loaded || u.type.isVehicle) return null
        val state = when {
            u.isProne -> "prone"
            u.fireAnimTimer > 0f -> "fire"
            u.path.isNotEmpty() -> "walk"
            else -> "idle"
        }
        val d = dir8FromFacing(u.facingDeg)
        val frames = infantryFrames["${u.faction.name}:${u.type.name}:$state:$d"]
            ?: infantryFrames["${u.faction.name}:${u.type.name}:idle:$d"]
            ?: return null
        val idx = when (state) {
            "walk" -> ((u.animTime * 8f).toInt()) % frames.size
            "fire" -> ((u.fireAnimTimer * 12f).toInt()) % frames.size
            else -> 0
        }
        return frames[idx]
    }

    fun getEffectFrame(kind: EffectKind, progress: Float, angleDeg: Float, isVehicle: Boolean): TextureRegion? {
        val key = when (kind) {
            EffectKind.EXPLOSION_LARGE -> "explosion_large"
            EffectKind.EXPLOSION_SMALL -> "explosion_small"
            EffectKind.SMOKE -> "smoke"
            EffectKind.DEBRIS -> "debris"
            EffectKind.MUZZLE_FLASH -> {
                val norm = ((angleDeg + 45f) % 360f + 360f) % 360f
                val d = when {
                    norm < 22.5f || norm >= 337.5f -> "e"
                    norm < 67.5f -> "ne"
                    norm < 157.5f -> "n"
                    norm < 247.5f -> "e"
                    else -> "se"
                }
                if (isVehicle) "muzzle_tank_$d" else "muzzle_rifle_$d"
            }
        }
        val frames = effectFrames[key] ?: return null
        val idx = (progress * frames.size).toInt().coerceIn(0, frames.size - 1)
        return frames[idx]
    }
}
