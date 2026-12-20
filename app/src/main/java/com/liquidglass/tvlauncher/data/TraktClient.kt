package com.liquidglass.tvlauncher.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class TraktClient {
    fun history(username: String, clientId: String): String {
        val safe = username.trim()
        require(safe.matches(Regex("[A-Za-z0-9._-]+"))) { "That Trakt username has characters the API won't accept" }
        val encoded = URLEncoder.encode(safe, "UTF-8")
        val connection = (URL("https://api.trakt.tv/users/$encoded/history?limit=12").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("trakt-api-version", "2")
            setRequestProperty("trakt-api-key", clientId.trim())
            setRequestProperty("User-Agent", "LiquidGlassTV/0.4")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                error(traktError(code, detail))
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

fun traktError(code: Int, body: String): String = when (code) {
    401, 403 -> "Trakt refused the Client ID ($code). Create a free one at trakt.tv/oauth/applications."
    404 -> "Trakt has no public user by that name."
    else -> "Trakt returned HTTP $code${if (body.isBlank()) "" else "."}"
}
