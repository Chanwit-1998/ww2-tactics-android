package com.ww2tactics.game.input

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.ww2tactics.game.screen.BattleScreen

/**
 * Phase 1 & 2: Mobile Touch Controls (Pinch-to-Zoom, Drag Pan, Box Select Drag, Context Tap Orders).
 */
class TacticalInputController(
    private val screen: BattleScreen,
    private val camera: OrthographicCamera
) : GestureDetector.GestureAdapter() {

    private var initialZoom = 1f
    val isDraggingBox: Boolean get() = screen.boxSelectMode && boxDragActive
    var boxDragActive = false
    val boxStartScreen = Vector2()
    val boxEndScreen = Vector2()

    override fun touchDown(x: Float, y: Float, pointer: Int, button: Int): Boolean {
        initialZoom = camera.zoom
        if (screen.boxSelectMode && !screen.hud.isScreenPointInHud(x, Gdx.graphics.height - y)) {
            boxDragActive = true
            boxStartScreen.set(x, Gdx.graphics.height - y)
            boxEndScreen.set(boxStartScreen)
            return true
        }
        return false
    }

    override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
        val libgdxY = Gdx.graphics.height - y
        if (screen.hud.handleTap(x, libgdxY)) {
            return true
        }
        val world = camera.unproject(Vector3(x, y, 0f))
        screen.handleWorldTap(world.x, world.y)
        return true
    }

    override fun pan(x: Float, y: Float, deltaX: Float, deltaY: Float): Boolean {
        val libgdxY = Gdx.graphics.height - y
        if (screen.boxSelectMode && boxDragActive) {
            boxEndScreen.set(x, libgdxY)
            return true
        }
        if (screen.hud.isScreenPointInHud(x, libgdxY)) return false

        camera.position.x -= deltaX * camera.zoom
        camera.position.y += deltaY * camera.zoom
        clampCamera()
        return true
    }

    override fun panStop(x: Float, y: Float, pointer: Int, button: Int): Boolean {
        if (screen.boxSelectMode && boxDragActive) {
            boxDragActive = false
            screen.selectUnitsInScreenBox(boxStartScreen, boxEndScreen)
            screen.boxSelectMode = false
            return true
        }
        return false
    }

    override fun zoom(initialDistance: Float, distance: Float): Boolean {
        if (initialDistance <= 0f) return false
        val ratio = initialDistance / distance
        camera.zoom = (initialZoom * ratio).coerceIn(0.45f, 2.6f)
        clampCamera()
        return true
    }

    fun clampCamera() {
        camera.position.x = camera.position.x.coerceIn(-1500f, 1500f)
        camera.position.y = camera.position.y.coerceIn(-100f, 1650f)
    }
}
