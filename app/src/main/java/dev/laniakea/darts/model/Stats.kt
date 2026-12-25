package dev.laniakea.darts.model

/** Per-player slice of a finished leg, as persisted in history. */
data class PlayerGameStat(
    val playerId: String,
    val name: String,
    val place: Int,
    val draw: Boolean = false,
    val darts: Int,
    val points: Int,
    val turns: Int,
    val busts: Int,
    val finishes: Int,
    val bestTurn: Int,
    val bestCheckout: Int,
    val doublesThrown: Int,
    val doublesHit: Int,
    val bulls: Int,
    val hits: Map<Int, Int>,
)

data class GameRecord(
    val id: Long,
    val finishedAt: Long,
    val startScore: Int,
    val doubleOut: Boolean,
    val players: List<PlayerGameStat>,
    /** True once the record came back from the sync server. */
    val synced: Boolean = false,
) {
    fun statOf(playerId: String): PlayerGameStat? = players.firstOrNull { it.playerId == playerId }
}

fun Game.toRecord(finishedAt: Long = System.currentTimeMillis()): GameRecord {
    val placeCounts = players.groupingBy { it.place }.eachCount()
    return GameRecord(
        id = id,
        finishedAt = finishedAt,
        startScore = startScore,
        doubleOut = doubleOut,
        players = players.mapIndexed { index, state ->
            val stats = runStats(index)
            PlayerGameStat(
                playerId = state.player.id,
                name = state.player.name,
                place = state.place ?: 0,
                draw = (placeCounts[state.place] ?: 0) > 1,
                darts = stats.darts,
                points = stats.points,
                turns = stats.turns,
                busts = stats.busts,
                finishes = stats.finishes,
                bestTurn = stats.bestTurn,
                bestCheckout = stats.bestCheckout,
                doublesThrown = stats.doublesThrown,
                doublesHit = stats.doublesHit,
                bulls = stats.bulls,
                hits = stats.hits,
            )
        },
    )
}

data class GameLine(
    val recordId: Long,
    val finishedAt: Long,
    val place: Int,
    val darts: Int,
    val points: Int,
    val startScore: Int,
    val doubleOut: Boolean,
    val bestCheckout: Int,
)

data class PlayerTotals(
    val playerId: String,
    val name: String,
    val games: Int,
    val wins: Int,
    val placeCounts: Map<Int, Int>,
    val darts: Int,
    val points: Int,
    val turns: Int,
    val busts: Int,
    val finishes: Int,
    val bestTurn: Int,
    val bestCheckout: Int,
    val doublesThrown: Int,
    val doublesHit: Int,
    val bulls: Int,
    val hits: Map<Int, Int>,
    val history: List<GameLine>,
    /** True when the player has records that exist only on this device. */
    val unsynced: Boolean = false,
) {
    val winRate: Float get() = if (games == 0) 0f else wins.toFloat() / games
    val podiums: Int
        get() = (placeCounts[1] ?: 0) + (placeCounts[2] ?: 0) + (placeCounts[3] ?: 0)
    val avgPlace: Float
        get() = if (games == 0) 0f
        else placeCounts.entries.sumOf { it.key * it.value }.toFloat() / games
    val ppd: Float get() = if (darts == 0) 0f else points.toFloat() / darts
    val threeDart: Float get() = ppd * 3f
    val avgTurn: Float get() = if (turns == 0) 0f else points.toFloat() / turns
    val bustRate: Float get() = if (turns == 0) 0f else busts.toFloat() / turns
    val doubleRate: Float
        get() = if (doublesThrown == 0) 0f else doublesHit.toFloat() / doublesThrown
    val dartsPerGame: Float get() = if (games == 0) 0f else darts.toFloat() / games
    val misses: Int get() = hits[0] ?: 0
    val hitRate: Float
        get() = if (darts == 0) 0f else (darts - misses).toFloat() / darts

    /** Three-dart average of the most recent legs, oldest first. */
    val trend: List<Float>
        get() = history.sortedBy { it.finishedAt }
            .filter { it.darts > 0 }
            .takeLast(12)
            .map { it.points * 3f / it.darts }

    fun hitsOf(base: Int, multiplier: Int): Int = hits[base * 10 + multiplier] ?: 0
}

fun List<GameRecord>.playerTotals(): List<PlayerTotals> {
    val acc = LinkedHashMap<String, Accum>()
    sortedBy { it.finishedAt }.forEach { record ->
        record.players.forEach { stat ->
            val item = acc.getOrPut(stat.playerId) { Accum(stat.playerId, stat.name) }
            item.name = stat.name
            item.games++
            if (stat.place == 1 && !stat.draw) item.wins++
            if (!record.synced) item.unsynced = true
            item.placeCounts[stat.place] = (item.placeCounts[stat.place] ?: 0) + 1
            item.darts += stat.darts
            item.points += stat.points
            item.turns += stat.turns
            item.busts += stat.busts
            item.finishes += stat.finishes
            item.bestTurn = maxOf(item.bestTurn, stat.bestTurn)
            item.bestCheckout = maxOf(item.bestCheckout, stat.bestCheckout)
            item.doublesThrown += stat.doublesThrown
            item.doublesHit += stat.doublesHit
            item.bulls += stat.bulls
            stat.hits.forEach { (key, count) ->
                item.hits[key] = (item.hits[key] ?: 0) + count
            }
            item.history += GameLine(
                recordId = record.id,
                finishedAt = record.finishedAt,
                place = stat.place,
                darts = stat.darts,
                points = stat.points,
                startScore = record.startScore,
                doubleOut = record.doubleOut,
                bestCheckout = stat.bestCheckout,
            )
        }
    }
    return acc.values.map { item ->
        PlayerTotals(
            playerId = item.playerId,
            name = item.name,
            games = item.games,
            wins = item.wins,
            placeCounts = item.placeCounts.toMap(),
            darts = item.darts,
            points = item.points,
            turns = item.turns,
            busts = item.busts,
            finishes = item.finishes,
            bestTurn = item.bestTurn,
            bestCheckout = item.bestCheckout,
            doublesThrown = item.doublesThrown,
            doublesHit = item.doublesHit,
            bulls = item.bulls,
            hits = item.hits.toMap(),
            history = item.history.toList(),
            unsynced = item.unsynced,
        )
    }.sortedWith(
        compareByDescending<PlayerTotals> { it.unsynced }
            .thenByDescending { it.wins }
            .thenByDescending { it.avgTurn }
            .thenByDescending { it.games }
            .thenBy { it.name.lowercase() },
    )
}

private class Accum(val playerId: String, var name: String) {
    var games = 0
    var wins = 0
    val placeCounts = LinkedHashMap<Int, Int>()
    var darts = 0
    var points = 0
    var turns = 0
    var busts = 0
    var finishes = 0
    var bestTurn = 0
    var bestCheckout = 0
    var doublesThrown = 0
    var doublesHit = 0
    var bulls = 0
    val hits = LinkedHashMap<Int, Int>()
    val history = mutableListOf<GameLine>()
    var unsynced = false
}
