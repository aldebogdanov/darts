package dev.laniakea.darts.data

import dev.laniakea.darts.model.GameRecord
import dev.laniakea.darts.model.PlayerGameStat
import org.json.JSONArray
import org.json.JSONObject

/** Wire/storage format shared by the local store and the sync server. */
object RecordJson {

    fun encode(records: List<GameRecord>): JSONArray {
        val array = JSONArray()
        records.forEach { record ->
            val players = JSONArray()
            record.players.forEach { stat ->
                val hits = JSONObject()
                stat.hits.forEach { (key, count) -> hits.put(key.toString(), count) }
                players.put(
                    JSONObject()
                        .put("pid", stat.playerId)
                        .put("name", stat.name)
                        .put("place", stat.place)
                        .put("draw", stat.draw)
                        .put("darts", stat.darts)
                        .put("pts", stat.points)
                        .put("turns", stat.turns)
                        .put("busts", stat.busts)
                        .put("fin", stat.finishes)
                        .put("bt", stat.bestTurn)
                        .put("bc", stat.bestCheckout)
                        .put("dt", stat.doublesThrown)
                        .put("dh", stat.doublesHit)
                        .put("bulls", stat.bulls)
                        .put("hits", hits),
                )
            }
            array.put(
                JSONObject()
                    .put("id", record.id)
                    .put("ts", record.finishedAt)
                    .put("start", record.startScore)
                    .put("dout", record.doubleOut)
                    .put("sync", record.synced)
                    .put("players", players),
            )
        }
        return array
    }

    fun decode(array: JSONArray): List<GameRecord> = buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val playersArray = obj.optJSONArray("players") ?: JSONArray()
            val players = buildList {
                for (p in 0 until playersArray.length()) {
                    val stat = playersArray.optJSONObject(p) ?: continue
                    val pid = stat.optString("pid")
                    if (pid.isBlank()) continue
                    val hitsObj = stat.optJSONObject("hits") ?: JSONObject()
                    val hits = buildMap {
                        val keys = hitsObj.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val parsed = key.toIntOrNull() ?: continue
                            val count = hitsObj.optInt(key)
                            if (count > 0) put(parsed, count)
                        }
                    }
                    add(
                        PlayerGameStat(
                            playerId = pid,
                            name = stat.optString("name"),
                            place = stat.optInt("place"),
                            draw = stat.optBoolean("draw", false),
                            darts = stat.optInt("darts"),
                            points = stat.optInt("pts"),
                            turns = stat.optInt("turns"),
                            busts = stat.optInt("busts"),
                            finishes = stat.optInt("fin"),
                            bestTurn = stat.optInt("bt"),
                            bestCheckout = stat.optInt("bc"),
                            doublesThrown = stat.optInt("dt"),
                            doublesHit = stat.optInt("dh"),
                            bulls = stat.optInt("bulls"),
                            hits = hits,
                        ),
                    )
                }
            }
            if (players.isEmpty()) continue
            add(
                GameRecord(
                    id = obj.optLong("id"),
                    finishedAt = obj.optLong("ts"),
                    startScore = obj.optInt("start", 501),
                    doubleOut = obj.optBoolean("dout", true),
                    players = players,
                    synced = obj.optBoolean("sync", false),
                ),
            )
        }
    }
}
