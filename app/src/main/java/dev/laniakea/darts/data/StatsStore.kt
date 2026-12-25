package dev.laniakea.darts.data

import android.content.Context
import dev.laniakea.darts.model.GameRecord
import org.json.JSONArray

class StatsStore(context: Context) {

    private val prefs = context.getSharedPreferences("darts.prefs", Context.MODE_PRIVATE)
    private var cache: List<GameRecord>? = null

    fun load(): List<GameRecord> {
        cache?.let { return it }
        val decoded = runCatching { RecordJson.decode(JSONArray(prefs.getString(KEY_GAMES, "[]"))) }
            .getOrDefault(emptyList())
        cache = decoded
        return decoded
    }

    fun has(gameId: Long): Boolean = load().any { it.id == gameId }

    fun upsert(record: GameRecord) {
        val list = load().toMutableList()
        val index = list.indexOfFirst { it.id == record.id }
        if (index >= 0) {
            list[index] = record.copy(finishedAt = list[index].finishedAt)
        } else {
            list += record
        }
        persist(list)
    }

    fun remove(gameId: Long) {
        val list = load()
        if (list.none { it.id == gameId }) return
        persist(list.filterNot { it.id == gameId })
    }

    /** Merges records pulled from the sync server; returns true when something changed. */
    fun merge(remote: List<GameRecord>): Boolean {
        if (remote.isEmpty()) return false
        val byId = load().associateBy { it.id }.toMutableMap()
        var changed = false
        remote.forEach { incoming ->
            val existing = byId[incoming.id]
            when {
                existing == null -> {
                    byId[incoming.id] = incoming.copy(synced = true)
                    changed = true
                }
                existing.copy(synced = false) != incoming -> {
                    byId[incoming.id] = incoming.copy(finishedAt = existing.finishedAt, synced = true)
                    changed = true
                }
            }
        }
        if (!changed) return false
        persist(byId.values.sortedBy { it.finishedAt })
        return true
    }

    private fun persist(list: List<GameRecord>) {
        val trimmed = if (list.size > MAX_GAMES) list.takeLast(MAX_GAMES) else list
        cache = trimmed
        prefs.edit().putString(KEY_GAMES, RecordJson.encode(trimmed).toString()).apply()
    }

    private companion object {
        const val KEY_GAMES = "games"
        const val MAX_GAMES = 1000
    }
}
