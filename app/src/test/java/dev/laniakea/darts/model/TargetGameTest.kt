package dev.laniakea.darts.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TargetGameTest {

    private fun players(vararg names: String): List<Player> = names.map { Player(it, it) }

    @Test
    fun `hits add to the shooter score`() {
        var game = TargetGame.new(players("A", "B"))

        game = game.hit(7)

        assertEquals(7, game.players[0].score)
        assertEquals(0, game.activeIndex)
        assertEquals(1, game.turnHits)
        assertEquals(7, game.lastHit)
    }

    @Test
    fun `turn passes after three hits`() {
        var game = TargetGame.new(players("A", "B"))

        game = game.hit(5).hit(5).hit(5)

        assertEquals(15, game.players[0].score)
        assertEquals(1, game.activeIndex)
        assertEquals(0, game.turnHits)
    }

    @Test
    fun `miss is zero but counts as a hit`() {
        var game = TargetGame.new(players("A", "B"))

        game = game.hit(0)

        assertEquals(0, game.players[0].score)
        assertEquals(1, game.turnHits)

        game = game.hit(10).hit(10)

        assertEquals(20, game.players[0].score)
        assertEquals(1, game.activeIndex)
    }

    @Test
    fun `turns rotate among all players`() {
        var game = TargetGame.new(players("A", "B", "C"))

        repeat(9) { game = game.hit(1) }

        assertEquals(0, game.activeIndex)
        assertEquals(0, game.turnHits)
        assertEquals(3, game.players[0].score)
        assertEquals(3, game.players[1].score)
        assertEquals(3, game.players[2].score)
    }
}