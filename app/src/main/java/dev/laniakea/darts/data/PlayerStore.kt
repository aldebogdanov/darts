package dev.laniakea.darts.data

import android.content.Context
import dev.laniakea.darts.model.Account
import dev.laniakea.darts.model.KeypadLayout
import dev.laniakea.darts.model.Player
import org.json.JSONArray
import org.json.JSONObject

class PlayerStore(context: Context) {

    private val prefs = context.getSharedPreferences("darts.prefs", Context.MODE_PRIVATE)

    fun loadPlayers(): List<Player> = runCatching {
        val array = JSONArray(prefs.getString(KEY_PLAYERS, "[]"))
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val name = obj.optString("name")
                if (id.isNotBlank() && name.isNotBlank()) add(Player(id, name))
            }
        }
    }.getOrDefault(emptyList())

    fun savePlayers(players: List<Player>) {
        val array = JSONArray()
        players.forEach { player ->
            array.put(JSONObject().put("id", player.id).put("name", player.name))
        }
        prefs.edit().putString(KEY_PLAYERS, array.toString()).apply()
    }

    fun loadSelected(): List<String> = runCatching {
        val array = JSONArray(prefs.getString(KEY_SELECTED, "[]"))
        buildList {
            for (i in 0 until array.length()) {
                val id = array.optString(i)
                if (id.isNotBlank() && id !in this) add(id)
            }
        }
    }.getOrDefault(emptyList())

    fun saveSelected(ids: List<String>) {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        prefs.edit().putString(KEY_SELECTED, array.toString()).apply()
    }

    fun loadStartScore(): Int {
        val stored = prefs.getInt(KEY_START_SCORE, 501)
        return if (stored >= 2) stored else 501
    }

    fun loadDoubleOut(): Boolean = prefs.getBoolean(KEY_DOUBLE_OUT, true)

    fun saveSettings(startScore: Int, doubleOut: Boolean) {
        prefs.edit()
            .putInt(KEY_START_SCORE, startScore)
            .putBoolean(KEY_DOUBLE_OUT, doubleOut)
            .apply()
    }

    fun loadKeypadLayout(): KeypadLayout = runCatching {
        KeypadLayout.valueOf(prefs.getString(KEY_KEYPAD_LAYOUT, "") ?: "")
    }.getOrDefault(KeypadLayout.Columns4Random)

    fun saveKeypadLayout(layout: KeypadLayout) {
        prefs.edit().putString(KEY_KEYPAD_LAYOUT, layout.name).apply()
    }

    fun loadFullUnlock(): Boolean = prefs.getBoolean(KEY_FULL_UNLOCK, false)

    fun saveFullUnlock(unlocked: Boolean) {
        prefs.edit().putBoolean(KEY_FULL_UNLOCK, unlocked).apply()
    }

    fun loadSessionToken(): String? =
        prefs.getString(KEY_SESSION, null)?.takeIf { it.isNotBlank() }

    fun loadAccount(): Account? {
        if (loadSessionToken() == null) return null
        val id = prefs.getString(KEY_ACCOUNT_ID, "") ?: ""
        if (id.isBlank()) return null
        return Account(
            id = id,
            nickname = prefs.getString(KEY_NICKNAME, "") ?: "",
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            fullUnlock = prefs.getBoolean(KEY_ACCOUNT_UNLOCK, false),
        )
    }

    fun saveSession(token: String, account: Account) {
        prefs.edit()
            .putString(KEY_SESSION, token)
            .putString(KEY_ACCOUNT_ID, account.id)
            .putString(KEY_NICKNAME, account.nickname)
            .putString(KEY_EMAIL, account.email)
            .putBoolean(KEY_ACCOUNT_UNLOCK, account.fullUnlock)
            .apply()
    }

    fun saveAccount(account: Account) {
        prefs.edit()
            .putString(KEY_ACCOUNT_ID, account.id)
            .putString(KEY_NICKNAME, account.nickname)
            .putString(KEY_EMAIL, account.email)
            .putBoolean(KEY_ACCOUNT_UNLOCK, account.fullUnlock)
            .apply()
    }

    fun loadGuest(): Boolean = prefs.getBoolean(KEY_GUEST, false)

    fun saveGuest(guest: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST, guest).apply()
    }

    fun loadLanguage(): String? =
        prefs.getString(KEY_LANGUAGE, null)?.takeIf { it.isNotBlank() }

    fun saveLanguage(tag: String?) {
        prefs.edit().apply {
            if (tag == null) remove(KEY_LANGUAGE) else putString(KEY_LANGUAGE, tag)
        }.apply()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_SESSION)
            .remove(KEY_ACCOUNT_ID)
            .remove(KEY_NICKNAME)
            .remove(KEY_EMAIL)
            .remove(KEY_ACCOUNT_UNLOCK)
            .apply()
    }

    private companion object {
        const val KEY_PLAYERS = "players"
        const val KEY_SELECTED = "selected"
        const val KEY_START_SCORE = "start_score"
        const val KEY_DOUBLE_OUT = "double_out"
        const val KEY_KEYPAD_LAYOUT = "keypad_layout"
        const val KEY_FULL_UNLOCK = "full_unlock"
        const val KEY_SESSION = "session_token"
        const val KEY_ACCOUNT_ID = "account_id"
        const val KEY_NICKNAME = "account_nickname"
        const val KEY_EMAIL = "account_email"
        const val KEY_ACCOUNT_UNLOCK = "account_full_unlock"
        const val KEY_LANGUAGE = "language"
        const val KEY_GUEST = "offline_guest"
    }
}
