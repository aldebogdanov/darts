package dev.laniakea.darts.model

import java.util.UUID

data class Player(val id: String, val name: String) {
    companion object {
        fun create(name: String): Player = Player(UUID.randomUUID().toString(), name.trim())
    }
}

data class Dart(
    val value: Int,
    val label: String,
    val isDouble: Boolean = false,
    val isBullDouble: Boolean = false,
    val base: Int = value,
    val multiplier: Int = if (isDouble || isBullDouble) 2 else 1,
) {
    val finishesDouble: Boolean get() = isDouble || isBullDouble

    /** Compact key for the hit-distribution map: base * 10 + multiplier (0 = miss). */
    val hitKey: Int get() = if (value == 0) 0 else base * 10 + multiplier

    companion object {
        fun score(base: Int, multiplier: Int): Dart = when {
            base == 25 && multiplier == 2 ->
                Dart(50, "50", base = 25, multiplier = 2, isBullDouble = true)
            multiplier == 1 -> Dart(base, "$base", base = base, multiplier = 1)
            multiplier == 2 -> Dart(base * 2, "$base×2", base = base, multiplier = 2, isDouble = true)
            else -> Dart(base * 3, "$base×3", base = base, multiplier = 3)
        }

        val Bull = Dart(25, "25", base = 25, multiplier = 1)
        val DoubleBull = Dart(50, "50", base = 25, multiplier = 2, isBullDouble = true)
        val Miss = Dart(0, "мимо", base = 0, multiplier = 0)
    }
}

data class PlayerState(
    val player: Player,
    val score: Int,
    val place: Int? = null,
)

/** Everything collected for one player during one leg. */
data class PlayerRunStats(
    val darts: Int = 0,
    val points: Int = 0,
    val turns: Int = 0,
    val busts: Int = 0,
    val finishes: Int = 0,
    val bestTurn: Int = 0,
    val bestCheckout: Int = 0,
    val doublesThrown: Int = 0,
    val doublesHit: Int = 0,
    val bulls: Int = 0,
    val hits: Map<Int, Int> = emptyMap(),
) {
    fun withDart(dart: Dart): PlayerRunStats = copy(
        darts = darts + 1,
        doublesThrown = doublesThrown + if (dart.multiplier == 2) 1 else 0,
        doublesHit = doublesHit + if (dart.multiplier == 2 && dart.value > 0) 1 else 0,
        bulls = bulls + if (dart.base == 25) 1 else 0,
        hits = hits + (dart.hitKey to (hits[dart.hitKey] ?: 0) + 1),
    )

    fun withTurn(scored: Int): PlayerRunStats = copy(
        turns = turns + 1,
        points = points + scored,
        bestTurn = maxOf(bestTurn, scored),
    )
}

sealed interface GameEvent {
    data class Bust(val playerIndex: Int) : GameEvent
    data class Finished(val playerIndex: Int, val place: Int) : GameEvent
    data class Draw(val playerIndex: Int) : GameEvent
}

/**
 * Opened by every finish: each player still without a place gets one visit
 * (in turn order) to finish and share the finisher's place. `used` tracks
 * players whose visit has already ended.
 */
data class DrawPhase(
    val place: Int,
    val used: Set<Int> = emptySet(),
)

/**
 * A leg of darts. The leg does not stop at the first finisher: every player
 * gets a place. Every finish opens a draw phase: all players still without a
 * place get one visit each (in turn order) to finish and share the finisher's
 * place. Players who miss keep playing for the remaining places; when only one
 * is left after a draw phase, they take the last place and the leg is over.
 */
data class Game(
    val players: List<PlayerState>,
    val startScore: Int,
    val doubleOut: Boolean,
    val activeIndex: Int,
    val turnStartScore: Int,
    val turnDarts: List<Dart> = emptyList(),
    val finishedOrder: List<Int> = emptyList(),
    val drawPhase: DrawPhase? = null,
    val event: GameEvent? = null,
    val eventSeq: Int = 0,
    val id: Long = System.nanoTime(),
    val stats: Map<String, PlayerRunStats> = emptyMap(),
) {
    val isOver: Boolean get() = players.isNotEmpty() && finishedOrder.size == players.size
    val turnTotal: Int get() = turnDarts.sumOf { it.value }

    fun runStats(index: Int): PlayerRunStats =
        players.getOrNull(index)?.let { stats[it.player.id] } ?: PlayerRunStats()

    fun throwDart(dart: Dart): Game {
        if (isOver) return this
        if (activeIndex !in players.indices) return this
        val shooter = players[activeIndex]
        if (shooter.place != null) return this

        val shot = runStats(activeIndex).withDart(dart)
        val newScore = shooter.score - dart.value
        val finish = newScore == 0 && (!doubleOut || dart.finishesDouble)
        val bust = !finish && (newScore < 0 || (doubleOut && newScore <= 1))

        if (finish) return finishThrow(shooter, shot, dart)
        if (bust) return bustThrow(shooter, shot)

        val updated = players.toMutableList()
        updated[activeIndex] = shooter.copy(score = newScore)
        val darts = turnDarts + dart

        return if (darts.size >= 3) {
            val scored = shot.withTurn(turnTotal + dart.value)
            endVisit(updated, scored, null)
        } else {
            copy(
                players = updated,
                turnDarts = darts,
                event = null,
                stats = stats + (shooter.player.id to shot),
            )
        }
    }

    private fun finishThrow(shooter: PlayerState, shot: PlayerRunStats, dart: Dart): Game {
        val phase = drawPhase
        val place = phase?.place ?: finishedOrder.size + 1
        val updated = players.toMutableList()
        updated[activeIndex] = shooter.copy(score = 0, place = place)

        val finished = (finishedOrder + activeIndex).toMutableList()
        val runStats = shot
            .withTurn(turnTotal + dart.value)
            .copy(
                finishes = shot.finishes + 1,
                bestCheckout = maxOf(shot.bestCheckout, shooter.score),
            )
        val newStats = stats + (shooter.player.id to runStats)

        if (phase != null) {
            // Finished during a draw visit: the place is shared, the phase goes on.
            return advancePhase(updated, finished, phase.used + activeIndex, runStats, GameEvent.Draw(activeIndex), newStats)
        }

        val unplaced = updated.indices.count { updated[it].place == null }
        return if (unplaced == 0) {
            copy(
                players = updated,
                activeIndex = activeIndex,
                turnStartScore = 0,
                turnDarts = emptyList(),
                finishedOrder = finished,
                drawPhase = null,
                event = GameEvent.Finished(activeIndex, place),
                eventSeq = eventSeq + 1,
                stats = newStats,
            )
        } else {
            val next = nextActive(activeIndex, updated)
            copy(
                players = updated,
                activeIndex = next,
                turnStartScore = updated[next].score,
                turnDarts = emptyList(),
                finishedOrder = finished,
                drawPhase = DrawPhase(place),
                event = GameEvent.Finished(activeIndex, place),
                eventSeq = eventSeq + 1,
                stats = newStats,
            )
        }
    }

    private fun bustThrow(shooter: PlayerState, shot: PlayerRunStats): Game {
        val updated = players.toMutableList()
        updated[activeIndex] = shooter.copy(score = turnStartScore)
        val runStats = shot.withTurn(0).copy(busts = shot.busts + 1)
        return endVisit(updated, runStats, GameEvent.Bust(activeIndex))
    }

    /** The active player's visit ended without a finish: advance the draw phase or pass the turn. */
    private fun endVisit(updated: MutableList<PlayerState>, shot: PlayerRunStats, event: GameEvent?): Game {
        val phase = drawPhase
        val newStats = stats + (players[activeIndex].player.id to shot)
        if (phase == null) {
            val next = nextActive(activeIndex, updated)
            return copy(
                players = updated,
                activeIndex = next,
                turnStartScore = updated[next].score,
                turnDarts = emptyList(),
                event = event,
                eventSeq = if (event != null) eventSeq + 1 else eventSeq,
                stats = newStats,
            )
        }
        return advancePhase(updated, finishedOrder, phase.used + activeIndex, shot, event, newStats)
    }

    /** One draw visit ended: hand the turn to the next pending player or resolve the phase. */
    private fun advancePhase(
        updated: MutableList<PlayerState>,
        finished: List<Int>,
        used: Set<Int>,
        shot: PlayerRunStats,
        event: GameEvent?,
        newStats: Map<String, PlayerRunStats>,
    ): Game {
        val phase = drawPhase!!
        val pending = nextPending(activeIndex, updated, used)
        if (pending != null) {
            return copy(
                players = updated,
                activeIndex = pending,
                turnStartScore = updated[pending].score,
                turnDarts = emptyList(),
                finishedOrder = finished,
                drawPhase = phase.copy(used = used),
                event = event,
                eventSeq = if (event != null) eventSeq + 1 else eventSeq,
                stats = newStats,
            )
        }
        return resolvePhase(updated, finished, event, newStats)
    }

    /** All draw visits are used: end the leg, award the last place, or resume normal play. */
    private fun resolvePhase(
        updated: MutableList<PlayerState>,
        finished: List<Int>,
        event: GameEvent?,
        newStats: Map<String, PlayerRunStats>,
    ): Game {
        val seq = if (event != null) eventSeq + 1 else eventSeq
        val unplaced = updated.indices.filter { updated[it].place == null }
        return when {
            unplaced.isEmpty() -> copy(
                players = updated,
                activeIndex = activeIndex,
                turnStartScore = 0,
                turnDarts = emptyList(),
                finishedOrder = finished,
                drawPhase = null,
                event = event,
                eventSeq = seq,
                stats = newStats,
            )
            unplaced.size == 1 -> {
                val lastIndex = unplaced.single()
                updated[lastIndex] = updated[lastIndex].copy(place = finished.size + 1)
                copy(
                    players = updated,
                    activeIndex = activeIndex,
                    turnStartScore = 0,
                    turnDarts = emptyList(),
                    finishedOrder = finished + lastIndex,
                    drawPhase = null,
                    event = event,
                    eventSeq = seq,
                    stats = newStats,
                )
            }
            else -> {
                val next = nextActive(activeIndex, updated)
                copy(
                    players = updated,
                    activeIndex = next,
                    turnStartScore = updated[next].score,
                    turnDarts = emptyList(),
                    finishedOrder = finished,
                    drawPhase = null,
                    event = event,
                    eventSeq = seq,
                    stats = newStats,
                )
            }
        }
    }

    private fun nextPending(from: Int, current: List<PlayerState>, used: Set<Int>): Int? {
        val n = current.size
        for (step in 1..n) {
            val i = (from + step) % n
            if (current[i].place == null && i !in used) return i
        }
        return null
    }

    private fun nextActive(from: Int, current: List<PlayerState> = players): Int {
        val n = current.size
        for (step in 1..n) {
            val i = (from + step) % n
            if (current[i].place == null) return i
        }
        return from
    }

    companion object {
        fun new(players: List<Player>, startScore: Int, doubleOut: Boolean): Game = Game(
            players = players.map { PlayerState(it, startScore) },
            startScore = startScore,
            doubleOut = doubleOut,
            activeIndex = 0,
            turnStartScore = startScore,
            id = System.nanoTime(),
        )
    }
}
