package dev.laniakea.darts.data

import android.content.Context
import dev.laniakea.darts.model.Dart
import dev.laniakea.darts.model.DrawPhase
import dev.laniakea.darts.model.Game
import dev.laniakea.darts.model.Player
import dev.laniakea.darts.model.PlayerRunStats
import dev.laniakea.darts.model.PlayerState
import org.json.JSONArray
import org.json.JSONObject

/** Keeps the leg that is currently being played so it can be resumed later. */
class GameStore(context: Context) {

    private val prefs = context.getSharedPreferences("darts.prefs", Context.MODE_PRIVATE)

    fun load(): Game? = runCatching {
        val raw = prefs.getString(KEY_GAME, null) ?: return null
        decode(JSONObject(raw))
    }.getOrNull()

    fun save(game: Game) {
        prefs.edit().putString(KEY_GAME, encode(game).toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_GAME).apply()
    }

    private fun encode(game: Game): JSONObject {
        val players = JSONArray()
        game.players.forEach { state ->
            players.put(
                JSONObject()
                    .put("pid", state.player.id)
                    .put("name", state.player.name)
                    .put("score", state.score)
                    .put("place", state.place ?: JSONObject.NULL),
            )
        }

        val darts = JSONArray()
        game.turnDarts.forEach { dart ->
            darts.put(
                JSONObject()
                    .put("v", dart.value)
                    .put("l", dart.label)
                    .put("b", dart.base)
                    .put("m", dart.multiplier)
                    .put("d", dart.isDouble)
                    .put("bd", dart.isBullDouble),
            )
        }

        val stats = JSONObject()
        game.stats.forEach { (playerId, s) ->
            val hits = JSONObject()
            s.hits.forEach { (key, count) -> hits.put(key.toString(), count) }
            stats.put(
                playerId,
                JSONObject()
                    .put("darts", s.darts)
                    .put("pts", s.points)
                    .put("turns", s.turns)
                    .put("busts", s.busts)
                    .put("fin", s.finishes)
                    .put("bt", s.bestTurn)
                    .put("bc", s.bestCheckout)
                    .put("dt", s.doublesThrown)
                    .put("dh", s.doublesHit)
                    .put("bulls", s.bulls)
                    .put("hits", hits),
            )
        }

        val finished = JSONArray()
        game.finishedOrder.forEach { finished.put(it) }

        return JSONObject()
            .put("id", game.id)
            .put("start", game.startScore)
            .put("dout", game.doubleOut)
            .put("active", game.activeIndex)
            .put("turnStart", game.turnStartScore)
            .put("turnDarts", darts)
            .put("finished", finished)
            .put("dpPlace", game.drawPhase?.place ?: -1)
            .put("dpUsed", JSONArray().apply { game.drawPhase?.used?.forEach { put(it) } })
            .put("players", players)
            .put("stats", stats)
    }

    private fun decode(obj: JSONObject): Game? {
        val playersArray = obj.optJSONArray("players") ?: return null
        val players = buildList {
            for (i in 0 until playersArray.length()) {
                val p = playersArray.optJSONObject(i) ?: continue
                val id = p.optString("pid")
                if (id.isBlank()) continue
                add(
                    PlayerState(
                        player = Player(id, p.optString("name")),
                        score = p.optInt("score"),
                        place = if (p.isNull("place")) null else p.optInt("place"),
                    ),
                )
            }
        }
        if (players.size < 2) return null

        val statsObj = obj.optJSONObject("stats") ?: JSONObject()
        val stats = buildMap {
            val ids = statsObj.keys()
            while (ids.hasNext()) {
                val playerId = ids.next()
                val s = statsObj.optJSONObject(playerId) ?: continue
                val hitsObj = s.optJSONObject("hits") ?: JSONObject()
                val hits = buildMap {
                    val keys = hitsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val parsed = key.toIntOrNull() ?: continue
                        val count = hitsObj.optInt(key)
                        if (count > 0) put(parsed, count)
                    }
                }
                put(
                    playerId,
                    PlayerRunStats(
                        darts = s.optInt("darts"),
                        points = s.optInt("pts"),
                        turns = s.optInt("turns"),
                        busts = s.optInt("busts"),
                        finishes = s.optInt("fin"),
                        bestTurn = s.optInt("bt"),
                        bestCheckout = s.optInt("bc"),
                        doublesThrown = s.optInt("dt"),
                        doublesHit = s.optInt("dh"),
                        bulls = s.optInt("bulls"),
                        hits = hits,
                    ),
                )
            }
        }

        val dartsArray = obj.optJSONArray("turnDarts") ?: JSONArray()
        val turnDarts = buildList {
            for (i in 0 until dartsArray.length()) {
                val d = dartsArray.optJSONObject(i) ?: continue
                add(
                    Dart(
                        value = d.optInt("v"),
                        label = d.optString("l"),
                        isDouble = d.optBoolean("d"),
                        isBullDouble = d.optBoolean("bd"),
                        base = d.optInt("b"),
                        multiplier = d.optInt("m", 1),
                    ),
                )
            }
        }

        val finishedArray = obj.optJSONArray("finished") ?: JSONArray()
        val finished = buildList {
            for (i in 0 until finishedArray.length()) add(finishedArray.optInt(i))
        }

        val active = obj.optInt("active", 0)
        if (active !in players.indices) return null

        val game = Game(
            players = players,
            startScore = obj.optInt("start", 501),
            doubleOut = obj.optBoolean("dout", true),
            activeIndex = active,
            turnStartScore = obj.optInt("turnStart", players[active].score),
            turnDarts = turnDarts,
            finishedOrder = finished,
            drawPhase = decodeDrawPhase(obj, players, finished),
            event = null,
            eventSeq = 0,
            id = obj.optLong("id"),
            stats = stats,
        )
        return if (game.isOver) null else game
    }

    private fun decodeDrawPhase(
        obj: JSONObject,
        players: List<PlayerState>,
        finished: List<Int>,
    ): DrawPhase? {
        val place = obj.optInt("dpPlace", -1)
        if (place >= 0) {
            val usedArray = obj.optJSONArray("dpUsed") ?: JSONArray()
            val used = buildSet {
                for (i in 0 until usedArray.length()) add(usedArray.optInt(i))
            }
            return DrawPhase(place, used)
        }
        // 1.8 saves: a mid last-chance visit becomes a fresh draw phase.
        return if (obj.optBoolean("lc", false)) {
            DrawPhase(finished.lastOrNull()?.let { players[it].place } ?: finished.size)
        } else {
            null
        }
    }

    private companion object {
        const val KEY_GAME = "in_progress"
    }
}
