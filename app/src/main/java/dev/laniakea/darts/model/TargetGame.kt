package dev.laniakea.darts.model

/**
 * Archery-style target mode: players take turns throwing three hits at a
 * 10-ring target and scores only accumulate. No places, no stats, no saving.
 */
data class TargetGame(
    val players: List<PlayerState>,
    val activeIndex: Int,
    val turnHits: Int,
    val lastHit: Int? = null,
    val hitSeq: Int = 0,
    val id: Long = System.nanoTime(),
) {
    companion object {
        const val HITS_PER_TURN = 3

        fun new(players: List<Player>): TargetGame = TargetGame(
            players = players.map { PlayerState(it, 0) },
            activeIndex = 0,
            turnHits = 0,
        )
    }

    fun hit(ring: Int): TargetGame {
        val shooter = players[activeIndex]
        val updated = players.toMutableList()
        updated[activeIndex] = shooter.copy(score = shooter.score + ring)
        val hits = turnHits + 1
        return if (hits >= HITS_PER_TURN) {
            copy(
                players = updated,
                activeIndex = (activeIndex + 1) % players.size,
                turnHits = 0,
                lastHit = ring,
                hitSeq = hitSeq + 1,
            )
        } else {
            copy(
                players = updated,
                turnHits = hits,
                lastHit = ring,
                hitSeq = hitSeq + 1,
            )
        }
    }
}