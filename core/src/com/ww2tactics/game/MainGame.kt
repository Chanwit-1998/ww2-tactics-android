package com.ww2tactics.game

import com.badlogic.gdx.Game
import com.ww2tactics.game.render.PixelArtFactory
import com.ww2tactics.game.screen.BattleScreen

class MainGame : Game() {
    lateinit var artFactory: PixelArtFactory
        private set

    override fun create() {
        artFactory = PixelArtFactory()
        artFactory.initialize()
        setScreen(BattleScreen(this))
    }

    override fun dispose() {
        screen?.dispose()
        artFactory.dispose()
        super.dispose()
    }
}
