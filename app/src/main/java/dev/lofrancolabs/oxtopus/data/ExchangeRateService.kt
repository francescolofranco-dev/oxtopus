package dev.lofrancolabs.oxtopus.data

import android.content.Context
import dev.lofrancolabs.oxtopus.domain.CurrencyConverter
import dev.lofrancolabs.oxtopus.domain.ExchangeRateTable
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ExchangeRateService(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun getRates(forceRefresh: Boolean = false): ExchangeRateTable {
        val cached = readCache()
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < CACHE_TTL_MS) {
            return cached.table
        }

        val remote = fetchRemoteRates()
        if (remote != null) {
            writeCache(remote, now)
            return remote
        }

        return cached?.table ?: CurrencyConverter.FALLBACK_RATES
    }

    private suspend fun fetchRemoteRates(): ExchangeRateTable? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(FRANKFURTER_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode !in 200..299) {
                return@withContext null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseFrankfurterJson(body)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseFrankfurterJson(jsonText: String): ExchangeRateTable? {
        return try {
            val root = JSONObject(jsonText)
            val date = root.optString("date", "").ifBlank { "Latest ECB" }
            val ratesObj = root.optJSONObject("rates") ?: return null
            val rates = linkedMapOf<CurrencyOption, Double>(CurrencyOption.EUR to 1.0)
            for (currency in CurrencyOption.entries) {
                if (currency == CurrencyOption.EUR) continue
                val value = ratesObj.optDouble(currency.code, Double.NaN)
                if (!value.isNaN() && value > 0.0) {
                    rates[currency] = value
                }
            }
            if (rates.size < CurrencyOption.entries.size) return null
            ExchangeRateTable(
                base = CurrencyOption.EUR,
                rates = rates,
                date = date,
                isFallback = false
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun readCache(): CachedRates? {
        val raw = prefs.getString(KEY_RATES_JSON, null) ?: return null
        val fetchedAtMs = prefs.getLong(KEY_FETCHED_AT_MS, 0L)
        val table = parseFrankfurterJson(raw) ?: return null
        return CachedRates(table = table, fetchedAtMs = fetchedAtMs)
    }

    private fun writeCache(table: ExchangeRateTable, fetchedAtMs: Long) {
        val ratesObj = JSONObject()
        table.rates.forEach { (cur, rate) ->
            if (cur != CurrencyOption.EUR) {
                ratesObj.put(cur.code, rate)
            }
        }
        val root = JSONObject().apply {
            put("date", table.date)
            put("rates", ratesObj)
        }
        prefs.edit()
            .putString(KEY_RATES_JSON, root.toString())
            .putLong(KEY_FETCHED_AT_MS, fetchedAtMs)
            .apply()
    }

    private data class CachedRates(
        val table: ExchangeRateTable,
        val fetchedAtMs: Long
    )

    companion object {
        private const val FRANKFURTER_URL =
            "https://api.frankfurter.dev/v1/latest?base=EUR&symbols=USD,GBP,CHF,JPY"
        private const val PREFS_NAME = "oxtopus_fx_cache"
        private const val KEY_RATES_JSON = "rates_json"
        private const val KEY_FETCHED_AT_MS = "fetched_at_ms"
        private const val CACHE_TTL_MS = 12L * 60L * 60L * 1000L
    }
}
