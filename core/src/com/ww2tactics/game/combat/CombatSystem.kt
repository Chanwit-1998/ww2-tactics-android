package com.ww2tactics.game.combat

import com.badlogic.gdx.math.GridPoint2
import com.badlogic.gdx.math.MathUtils
import com.ww2tactics.game.entity.UnitEntity
import com.ww2tactics.game.map.IsoMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class CombatSystem(private val map: IsoMap) {
    val projectilePool = Array(160) { Projectile() }
    val particlePool = Array(240) { ParticleEffect() }
    val craters = mutableListOf<GridPoint2>()

    fun update(dt: Float, units: List<UnitEntity>, onLog: (String) -> Unit) {
        updateProjectiles(dt, units, onLog)
        updateParticles(dt)
    }

    fun fireAtUnit(attacker: UnitEntity, target: UnitEntity) {
        if (attacker.ammo <= 0 || attacker.type.attackDamage <= 0f) return
        attacker.ammo--
        attacker.reloadTimer = attacker.type.reloadTime
        attacker.fireAnimTimer = 0.25f
        attacker.faceTowards(target.gx, target.gy)

        val proj = projectilePool.firstOrNull { !it.active } ?: return
        val dist = attacker.distanceTo(target).coerceAtLeast(0.5f)
        val speed = if (attacker.type.isIndirectArtillery) 9f else 18f

        proj.active = true
        proj.faction = attacker.faction
        proj.startX = attacker.gx
        proj.startY = attacker.gy
        proj.x = attacker.gx
        proj.y = attacker.gy
        val scatter = if (attacker.type.isIndirectArtillery) 0.85f else 0.15f
        proj.targetX = target.gx + MathUtils.random(-scatter, scatter)
        proj.targetY = target.gy + MathUtils.random(-scatter, scatter)
        proj.progress = 0f
        proj.duration = (dist / speed).coerceIn(0.12f, 1.4f)
        proj.damage = attacker.type.attackDamage
        proj.penetration = attacker.type.armorPenetration
        proj.isExplosive = attacker.type.isVehicle || attacker.type.isIndirectArtillery
        proj.isArtilleryArc = attacker.type.isIndirectArtillery
        proj.targetUnitId = target.id

        spawnMuzzleFlash(attacker.gx, attacker.gy, attacker.facingDeg, attacker.type.isVehicle)
        spawnMuzzleSmoke(attacker.gx, attacker.gy)
    }

    fun fireAtGround(attacker: UnitEntity, tx: Float, ty: Float) {
        if (attacker.ammo <= 0 || attacker.type.attackDamage <= 0f) return
        attacker.ammo--
        attacker.reloadTimer = attacker.type.reloadTime
        attacker.fireAnimTimer = 0.25f
        attacker.faceTowards(tx, ty)

        val proj = projectilePool.firstOrNull { !it.active } ?: return
        val dist = attacker.distanceTo(tx, ty).coerceAtLeast(0.5f)
        proj.active = true
        proj.faction = attacker.faction
        proj.startX = attacker.gx
        proj.startY = attacker.gy
        proj.x = attacker.gx
        proj.y = attacker.gy
        proj.targetX = tx + MathUtils.random(-0.75f, 0.75f)
        proj.targetY = ty + MathUtils.random(-0.75f, 0.75f)
        proj.progress = 0f
        proj.duration = (dist / 10f).coerceIn(0.2f, 1.5f)
        proj.damage = attacker.type.attackDamage
        proj.penetration = attacker.type.armorPenetration
        proj.isExplosive = true
        proj.isArtilleryArc = attacker.type.isIndirectArtillery
        proj.targetUnitId = -1

        spawnMuzzleFlash(attacker.gx, attacker.gy, attacker.facingDeg, attacker.type.isVehicle)
        spawnMuzzleSmoke(attacker.gx, attacker.gy)
    }

    private fun updateProjectiles(dt: Float, units: List<UnitEntity>, onLog: (String) -> Unit) {
        for (p in projectilePool) {
            if (!p.active) continue
            p.progress += dt / p.duration
            val t = p.progress.coerceIn(0f, 1f)
            p.x = MathUtils.lerp(p.startX, p.targetX, t)
            p.y = MathUtils.lerp(p.startY, p.targetY, t)

            if (p.progress >= 1f) {
                p.active = false
                resolveImpact(p, units, onLog)
            }
        }
    }

    private fun resolveImpact(p: Projectile, units: List<UnitEntity>, onLog: (String) -> Unit) {
        if (p.isExplosive) {
            spawnExplosion(p.targetX, p.targetY)
            if (craters.size > 90) craters.removeAt(0)
            craters.add(GridPoint2(MathUtils.floor(p.targetX), MathUtils.floor(p.targetY)))

            val gx = MathUtils.floor(p.targetX)
            val gy = MathUtils.floor(p.targetY)
            map.getBuildingAt(gx, gy)?.takeDamage(p.damage * 0.85f)
            if (p.damage >= 100f) {
                map.destroyBridgeAt(gx, gy)
            }
        }

        val blastRadius = if (p.isExplosive) 1.5f else 0.65f
        for (u in units) {
            if (!u.isAlive || u.isHiddenInside || u.faction == p.faction) continue
            val d = u.distanceTo(p.targetX, p.targetY)
            if (d <= blastRadius) {
                var finalDamage = p.damage * (1f - (d / (blastRadius + 0.5f)) * 0.4f)

                if (!u.type.isVehicle && u.isProne) {
                    finalDamage *= 0.5f
                }

                if (u.type.isVehicle) {
                    val incomingAngle = MathUtils.atan2(p.startY - u.gy, p.startX - u.gx) * MathUtils.radiansToDegrees
                    val diff = abs((incomingAngle - u.facingDeg + 540f) % 360f - 180f)
                    val armor = when {
                        diff < 55f -> u.type.frontArmor
                        diff < 130f -> u.type.sideArmor
                        else -> u.type.rearArmor
                    }
                    if (p.penetration < armor * 0.65f) {
                        finalDamage *= 0.12f
                    } else if (diff >= 130f) {
                        finalDamage *= 1.35f
                    }

                    if (finalDamage > 35f && !u.isTracked && MathUtils.randomBoolean(0.18f)) {
                        u.isTracked = true
                        u.path.clear()
                        onLog("${u.type.displayName} tracks damaged! Needs repair.")
                    }
                }

                u.takeDamage(finalDamage)
                if (!u.isAlive) {
                    spawnExplosion(u.gx, u.gy)
                }
            }
        }
    }

    fun spawnSmoke(gx: Float, gy: Float) {
        val pt = particlePool.firstOrNull { !it.active } ?: return
        pt.active = true
        pt.x = gx + MathUtils.random(-0.15f, 0.15f)
        pt.y = gy + MathUtils.random(-0.15f, 0.15f)
        pt.vx = MathUtils.random(-0.1f, 0.25f)
        pt.vy = MathUtils.random(0.4f, 0.8f)
        pt.life = 0f
        pt.maxLife = MathUtils.random(1.0f, 1.8f)
        pt.size = MathUtils.random(18f, 28f)
        pt.isFire = false
        pt.kind = EffectKind.SMOKE
    }

    private fun spawnMuzzleFlash(gx: Float, gy: Float, angleDeg: Float, isVehicle: Boolean) {
        val pt = particlePool.firstOrNull { !it.active } ?: return
        pt.active = true
        pt.x = gx
        pt.y = gy
        pt.vx = 0f
        pt.vy = 0f
        pt.life = 0f
        pt.maxLife = 0.18f
        pt.size = if (isVehicle) 42f else 22f
        pt.isFire = true
        pt.kind = EffectKind.MUZZLE_FLASH
        pt.angleDeg = angleDeg
        pt.isVehicleMuzzle = isVehicle
    }

    private fun spawnMuzzleSmoke(gx: Float, gy: Float) {
        repeat(2) { spawnSmoke(gx, gy) }
    }

    private fun spawnExplosion(gx: Float, gy: Float) {
        particlePool.firstOrNull { !it.active }?.let { pt ->
            pt.active = true
            pt.x = gx
            pt.y = gy
            pt.vx = 0f
            pt.vy = 0f
            pt.life = 0f
            pt.maxLife = 0.55f
            pt.size = 64f
            pt.isFire = true
            pt.kind = EffectKind.EXPLOSION_LARGE
        }
        repeat(2) {
            val pt = particlePool.firstOrNull { !it.active } ?: return@repeat
            val ang = MathUtils.random(0f, MathUtils.PI2)
            val spd = MathUtils.random(0.25f, 0.8f)
            pt.active = true
            pt.x = gx
            pt.y = gy
            pt.vx = cos(ang) * spd
            pt.vy = sin(ang) * spd
            pt.life = 0f
            pt.maxLife = MathUtils.random(0.4f, 0.55f)
            pt.size = MathUtils.random(32f, 42f)
            pt.isFire = true
            pt.kind = EffectKind.EXPLOSION_SMALL
        }
        repeat(4) {
            val pt = particlePool.firstOrNull { !it.active } ?: return@repeat
            val ang = MathUtils.random(0f, MathUtils.PI2)
            val spd = MathUtils.random(0.6f, 1.8f)
            pt.active = true
            pt.x = gx
            pt.y = gy
            pt.vx = cos(ang) * spd
            pt.vy = sin(ang) * spd + 0.3f
            pt.life = 0f
            pt.maxLife = MathUtils.random(0.5f, 0.8f)
            pt.size = MathUtils.random(14f, 22f)
            pt.isFire = false
            pt.kind = EffectKind.DEBRIS
        }
        repeat(3) { spawnSmoke(gx, gy) }
    }

    private fun updateParticles(dt: Float) {
        for (pt in particlePool) {
            if (!pt.active) continue
            pt.life += dt
            if (pt.life >= pt.maxLife) {
                pt.active = false
            } else {
                pt.x += pt.vx * dt
                pt.y += pt.vy * dt
                pt.size += dt * if (pt.kind == EffectKind.SMOKE) 8f else 2f
            }
        }
    }
}
