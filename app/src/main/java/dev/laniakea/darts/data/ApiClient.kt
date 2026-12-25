package dev.laniakea.darts.data

import dev.laniakea.darts.BuildConfig
import dev.laniakea.darts.model.Account
import dev.laniakea.darts.model.GameRecord
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.json.JSONObject

class ApiException(val status: Int, message: String) : IOException(message)

data class Session(val token: String, val account: Account)

/** Blocking HTTP client for the darts backend; call from an IO dispatcher. */
class ApiClient(private val baseUrl: String = BuildConfig.API_URL) {

    fun authGoogle(idToken: String): Session {
        val response = request(
            "POST",
            "/auth/google",
            token = null,
            body = JSONObject().put("id_token", idToken),
        )
        return Session(
            token = response.getString("token"),
            account = account(response.getJSONObject("account")),
        )
    }

    fun me(token: String): Account = account(
        request("GET", "/me", token).getJSONObject("account"),
    )

    fun setNickname(token: String, nickname: String): Account = account(
        request("POST", "/nickname", token, JSONObject().put("nickname", nickname))
            .getJSONObject("account"),
    )

    fun redeemPromo(token: String, code: String): Boolean =
        request("POST", "/promo/redeem", token, JSONObject().put("code", code))
            .optBoolean("full_unlock", false)

    fun sync(token: String, records: List<GameRecord>): List<GameRecord> {
        val response = request(
            "POST",
            "/sync",
            token,
            JSONObject().put("games", RecordJson.encode(records)),
        )
        val games = response.optJSONArray("games") ?: JSONArray()
        return RecordJson.decode(games)
    }

    private fun request(
        method: String,
        path: String,
        token: String?,
        body: JSONObject? = null,
    ): JSONObject {
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            if (body != null) {
                connection.outputStream.use {
                    it.write(body.toString().toByteArray(StandardCharsets.UTF_8))
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(text).optString("error") }
                    .getOrNull().orEmpty()
                throw ApiException(code, "HTTP $code" + if (detail.isNotEmpty()) ": $detail" else "")
            }
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun account(json: JSONObject) = Account(
        id = json.optString("id"),
        nickname = json.optString("nickname"),
        email = json.optString("email"),
        fullUnlock = json.optBoolean("full_unlock"),
    )
}
