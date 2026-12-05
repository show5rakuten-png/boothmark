package app.boothmark

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class MarketIssue(val hint: String) : Exception()

fun marketHint(status: Int, retry: Int?): String = when (status) {
    422 -> "No supported market. Check the mint or try SKR or USDC."
    429, 503 -> {
        val delay = retry?.coerceIn(1,86400) ?: 60
        val wait = if (delay < 120) "$delay seconds" else "${(delay+59)/60} minutes"
        "Market checks are paused. Try again in about $wait."
    }
    else -> "Market unavailable. Check your connection and try again."
}

suspend fun market(mint: String): Market = readMarket(mint, BuildConfig.ORIGIN)

internal suspend fun readMarket(mint: String, origin: String): Market = withContext(Dispatchers.IO) {
    keyBytes(mint)
    val connection = URL(origin + "/v1/market/" + mint).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10000
        connection.readTimeout = 20000
        connection.instanceFollowRedirects = false
        val status = connection.responseCode
        if (status != 200) throw MarketIssue(marketHint(status, connection.getHeaderField("Retry-After")?.toIntOrNull()))
        val j = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        check(j.getString("mint") == mint)
        Market(mint,j.getInt("decimals"),j.getString("usd").toBigDecimal(),
            j.getString("low").toBigDecimal(),j.getString("high").toBigDecimal(),
            j.getInt("pools"),j.getInt("active"),j.getLong("largest"),j.getBoolean("freeze"),
            j.getLong("slot"),j.getLong("at")).also {
            check(it.decimals in 0..18 && it.usd.signum() > 0 && it.low.signum() > 0 &&
                it.high >= it.low && it.pools in 1..3 && it.active in 0..it.pools && it.slot > 0)
        }
    } finally { connection.disconnect() }
}

