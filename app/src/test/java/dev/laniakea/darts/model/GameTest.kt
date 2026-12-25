package dev.laniakea.darts.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {

    private fun players(vararg names: String): List<Player> = names.map { Player(it, it) }

    @Test
    fun `double out finish gives the last player a last chance`() {
        var game = Game.new(players("A", "B"), 40, true)

        game = game.throwDart(Dart.score(20, 2))

        assertFalse(game.isOver)
        assertNotNull(game.drawPhase)
        assertEquals(1, game.players[0].place)
        assertNull(game.players[1].place)
        assertEquals(1, game.activeIndex)

        repeat(3) { game = game.throwDart(Dart.Miss) }

        assertTrue(game.isOver)
        assertNull(game.drawPhase)
        assertEquals(2, game.players[1].place)
    }

    @Test
    fun `last chance bust ends the game with the last place`() {
        var game = Game.new(players("A", "B"), 40, true)

        game = game.throwDart(Dart.score(20, 2))
        assertNotNull(game.drawPhase)
        assertEquals(1, game.activeIndex)

        game = game.throwDart(Dart.score(20, 3))

        assertTrue(game.isOver)
        assertNull(game.drawPhase)
        assertEquals(2, game.players[1].place)
        assertEquals(40, game.players[1].score)
    }

    @Test
    fun `last chance finish is a draw with the same place`() {
        var game = Game.new(players("A", "B"), 40, true)

        game = game.throwDart(Dart.score(20, 2))
        assertNotNull(game.drawPhase)

        game = game.throwDart(Dart.score(20, 2))

        assertTrue(game.isOver)
        assertNull(game.drawPhase)
        assertEquals(1, game.players[0].place)
        assertEquals(1, game.players[1].place)
        assertTrue(game.event is GameEvent.Draw)
    }

    @Test
    fun `bull fifty finishes as a double`() {
        var game = Game.new(players("A", "B"), 50, true)

        game = game.throwDart(Dart.DoubleBull)

        assertFalse(game.isOver)
        assertEquals(1, game.players[0].place)
        assertNotNull(game.drawPhase)
    }

    @Test
    fun `single bull does not count as a double finish`() {
        var game = Game.new(players("A", "B"), 50, true)

        game = game.throwDart(Dart.Bull)

        assertFalse(game.isOver)
        assertEquals(25, game.players[0].score)
        assertNull(game.players[0].place)
    }

    @Test
    fun `game continues after the first finisher`() {
        var game = Game.new(players("A", "B", "C"), 10, false)

        game = game.throwDart(Dart.score(10, 1))

        assertFalse(game.isOver)
        assertEquals(1, game.players[0].place)
        assertEquals(1, game.activeIndex)
        assertEquals(listOf(0), game.finishedOrder)
        assertNotNull(game.drawPhase)

        // B finishes on the draw visit: shares first place.
        game = game.throwDart(Dart.score(10, 1))

        assertFalse(game.isOver)
        assertEquals(1, game.players[1].place)
        assertEquals(2, game.activeIndex)

        // C finishes on the draw visit too.
        game = game.throwDart(Dart.score(10, 1))

        assertTrue(game.isOver)
        assertEquals(listOf(1, 1, 1), game.players.map { it.place })
    }

    @Test
    fun `every unplaced player gets a draw visit after each finish`() {
        var game = Game.new(players("A", "B", "C", "D"), 10, false)

        // A wins; B, C and D each get a draw visit and miss.
        game = game.throwDart(Dart.score(10, 1))
        repeat(9) { game = game.throwDart(Dart.Miss) }

        assertFalse(game.isOver)
        assertNull(game.drawPhase)
        assertEquals(1, game.activeIndex)

        // B finishes for second; C and D each get a draw visit for that place.
        game = game.throwDart(Dart.score(10, 1))

        assertFalse(game.isOver)
        assertEquals(2, game.players[1].place)
        assertNotNull(game.drawPhase)
        assertEquals(2, game.activeIndex)

        game = game.throwDart(Dart.score(10, 1))
        assertEquals(2, game.players[2].place)
        assertEquals(3, game.activeIndex)

        game = game.throwDart(Dart.score(10, 1))

        assertTrue(game.isOver)
        assertEquals(listOf(1, 2, 2, 2), game.players.map { it.place })
    }

    @Test
    fun `finished players are skipped in the turn order`() {
        var game = Game.new(players("A", "B", "C", "D"), 10, false)

        game = game.throwDart(Dart.score(10, 1))
        assertEquals(1, game.activeIndex)

        repeat(3) { game = game.throwDart(Dart.Miss) }
        assertEquals(2, game.activeIndex)

        repeat(3) { game = game.throwDart(Dart.Miss) }
        assertEquals(3, game.activeIndex)

        repeat(3) { game = game.throwDart(Dart.Miss) }
        assertEquals(1, game.activeIndex)
    }

    @Test
    fun `bust restores the turn start score and passes the turn`() {
        var game = Game.new(players("A", "B"), 21, true)

        game = game.throwDart(Dart.score(20, 1))

        assertEquals(21, game.players[0].score)
        assertEquals(1, game.activeIndex)
        assertTrue(game.event is GameEvent.Bust)
    }

    @Test
    fun `overshoot busts`() {
        var game = Game.new(players("A", "B"), 20, true)

        game = game.throwDart(Dart.score(19, 3))

        assertEquals(20, game.players[0].score)
        assertEquals(1, game.activeIndex)
    }

    @Test
    fun `zero without a double busts in double out`() {
        var game = Game.new(players("A", "B"), 20, true)

        game = game.throwDart(Dart.score(20, 1))

        assertEquals(20, game.players[0].score)
        assertEquals(1, game.activeIndex)
        assertFalse(game.isOver)
    }

    @Test
    fun `exact zero wins without double out`() {
        var game = Game.new(players("A", "B"), 20, false)

        game = game.throwDart(Dart.score(20, 1))

        assertFalse(game.isOver)
        assertNotNull(game.drawPhase)
        assertEquals(1, game.players[0].place)

        repeat(3) { game = game.throwDart(Dart.Miss) }

        assertTrue(game.isOver)
        assertEquals(2, game.players[1].place)
    }

    @Test
    fun `turn ends after three darts`() {
        var game = Game.new(players("A", "B"), 501, false)

        repeat(3) { game = game.throwDart(Dart.score(20, 1)) }

        assertEquals(441, game.players[0].score)
        assertEquals(1, game.activeIndex)
        assertTrue(game.turnDarts.isEmpty())
    }

    @Test
    fun `finisher stops throwing immediately`() {
        var game = Game.new(players("A", "B", "C"), 40, true)

        game = game.throwDart(Dart.score(10, 1))
        game = game.throwDart(Dart.score(15, 2))

        assertEquals(1, game.activeIndex)
        assertEquals(40, game.players[1].score)
        assertTrue(game.turnDarts.isEmpty())
        assertEquals(1, game.players[0].place)
    }
}
