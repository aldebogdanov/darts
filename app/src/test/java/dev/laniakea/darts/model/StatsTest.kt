package dev.laniakea.darts.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTest {

    private fun players(vararg names: String): List<Player> = names.map { Player(it, it) }

    @Test
    fun `darts and turn points are recorded`() {
        var game = Game.new(players("A", "B"), 501, false)

        repeat(3) { game = game.throwDart(Dart.score(20, 1)) }

        val stats = game.runStats(0)
        assertEquals(3, stats.darts)
        assertEquals(1, stats.turns)
        assertEquals(60, stats.points)
        assertEquals(60, stats.bestTurn)
        assertEquals(3, stats.hits[201])
        assertEquals(0, stats.busts)
        assertEquals(0, stats.doublesThrown)
    }

    @Test
    fun `bust is counted without points`() {
        var game = Game.new(players("A", "B"), 20, true)

        game = game.throwDart(Dart.score(19, 3))

        val stats = game.runStats(0)
        assertEquals(1, stats.darts)
        assertEquals(1, stats.turns)
        assertEquals(1, stats.busts)
        assertEquals(0, stats.points)
        assertEquals(0, stats.bestTurn)
        assertEquals(1, stats.hits[193])
    }

    @Test
    fun `finish records checkout average and double`() {
        var game = Game.new(players("A", "B"), 40, true)

        game = game.throwDart(Dart.score(20, 2))

        val stats = game.runStats(0)
        assertEquals(1, stats.finishes)
        assertEquals(40, stats.bestCheckout)
        assertEquals(40, stats.points)
        assertEquals(1, stats.doublesThrown)
        assertEquals(1, stats.doublesHit)
        assertEquals(1, stats.turns)
        assertEquals(40, stats.bestTurn)
    }

    @Test
    fun `bull double and miss are classified`() {
        var game = Game.new(players("A", "B"), 501, false)

        game = game.throwDart(Dart.Bull)
        game = game.throwDart(Dart.DoubleBull)
        game = game.throwDart(Dart.Miss)

        val stats = game.runStats(0)
        assertEquals(3, stats.darts)
        assertEquals(2, stats.bulls)
        assertEquals(1, stats.doublesThrown)
        assertEquals(1, stats.doublesHit)
        assertEquals(1, stats.hits[251])
        assertEquals(1, stats.hits[252])
        assertEquals(1, stats.hits[0])
        assertEquals(75, stats.points)
    }

    @Test
    fun `record keeps places of every player`() {
        var game = Game.new(players("A", "B"), 10, false)

        game = game.throwDart(Dart.score(10, 1))
        game = game.throwDart(Dart.score(11, 1))
        val record = game.toRecord(finishedAt = 1_000L)

        assertEquals(2, record.players.size)
        assertEquals(1, record.players[0].place)
        assertEquals(2, record.players[1].place)
        assertEquals(10, record.players[0].points)
        assertEquals(1, record.players[0].finishes)
        assertEquals(1, record.players[1].darts)
    }

    @Test
    fun `totals aggregate games wins and averages`() {
        val records = listOf(
            record(
                1, 1_000L,
                stat("A", place = 1, darts = 30, points = 300, bestCheckout = 40),
                stat("B", place = 2, darts = 30, points = 200),
            ),
            record(
                2, 2_000L,
                stat("A", place = 2, darts = 30, points = 200),
                stat("B", place = 1, darts = 30, points = 280, bestCheckout = 32),
            ),
        )

        val totals = records.playerTotals()
        assertEquals(2, totals.size)

        val a = totals.first { it.playerId == "A" }
        assertEquals(2, a.games)
        assertEquals(1, a.wins)
        assertEquals(500, a.points)
        assertEquals(60, a.darts)
        assertEquals(25f, a.threeDart, 0.01f)
        assertEquals(40, a.bestCheckout)
        assertEquals(1, a.placeCounts[1])
        assertEquals(1, a.placeCounts[2])
        assertEquals(2, a.podiums)
        assertEquals(1.5f, a.avgPlace, 0.01f)
        assertEquals(2, a.trend.size)

        val b = totals.first { it.playerId == "B" }
        assertEquals(1, b.wins)
        assertEquals(32, b.bestCheckout)

        assertEquals("A", totals.first().playerId)
    }

    @Test
    fun `trend ignores legs without darts`() {
        var game = Game.new(players("A", "B"), 10, false)
        game = game.throwDart(Dart.score(10, 1))

        val totals = listOf(game.toRecord(1_000L)).playerTotals()
        val b = totals.first { it.playerId == "B" }
        assertTrue(b.trend.isEmpty())
        assertEquals(1, b.games)
    }

    @Test
    fun `draw does not count as a win`() {
        val records = listOf(
            record(
                1, 1_000L,
                stat("A", place = 1, draw = true),
                stat("B", place = 1, draw = true),
            ),
        )

        val totals = records.playerTotals()
        assertEquals(2, totals.size)
        assertTrue(totals.all { it.wins == 0 })
        assertTrue(totals.all { it.games == 1 })
    }

    @Test
    fun `unsynced players are listed before synced ones`() {
        val records = listOf(
            record(1, 1_000L, stat("A", place = 1), stat("B", place = 2), synced = true),
            record(2, 2_000L, stat("C", place = 1), stat("D", place = 2)),
        )

        val totals = records.playerTotals()
        assertEquals(4, totals.size)
        assertTrue(totals[0].unsynced)
        assertTrue(totals[1].unsynced)
        assertEquals("C", totals[0].playerId)
        assertFalse(totals[2].unsynced)
        assertFalse(totals[3].unsynced)
        assertEquals("A", totals[2].playerId)
    }

    private fun stat(
        id: String,
        place: Int,
        name: String = id,
        draw: Boolean = false,
        darts: Int = 30,
        points: Int = 300,
        turns: Int = 10,
        busts: Int = 0,
        finishes: Int = 1,
        bestTurn: Int = 100,
        bestCheckout: Int = 0,
        doublesThrown: Int = 0,
        doublesHit: Int = 0,
        bulls: Int = 0,
        hits: Map<Int, Int> = emptyMap(),
    ): PlayerGameStat = PlayerGameStat(
        playerId = id,
        name = name,
        place = place,
        draw = draw,
        darts = darts,
        points = points,
        turns = turns,
        busts = busts,
        finishes = finishes,
        bestTurn = bestTurn,
        bestCheckout = bestCheckout,
        doublesThrown = doublesThrown,
        doublesHit = doublesHit,
        bulls = bulls,
        hits = hits,
    )

    private fun record(
        id: Long,
        ts: Long,
        vararg players: PlayerGameStat,
        synced: Boolean = false,
    ): GameRecord = GameRecord(
        id = id,
        finishedAt = ts,
        startScore = 501,
        doubleOut = true,
        players = players.toList(),
        synced = synced,
    )
}
