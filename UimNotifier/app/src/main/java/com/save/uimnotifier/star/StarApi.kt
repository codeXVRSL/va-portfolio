package com.save.uimnotifier.star

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/**
 * Client for the Star Miners crowdsource server (the default endpoint the
 * RuneLite "Star Miners"/"Shooting Stars" plugin ships with).
 *
 * GET {endpoint} with header "Authorization: {sharedKey}"
 * -> JSON array of {location, world, minTime, maxTime} (unix seconds)
 *
 * Default shared key is "global" (what plugin users report to unless they
 * set a private key). Both endpoint and key are user-configurable in-app.
 */
object StarApi {

    const val DEFAULT_ENDPOINT = "https://z9smj03u77.execute-api.us-east-1.amazonaws.com/stars"
    const val DEFAULT_KEY = "global"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Blocking fetch — call from a background dispatcher/worker only. */
    fun fetchStars(endpoint: String, sharedKey: String): Result<List<Star>> = runCatching {
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", sharedKey)
            .get()
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} from star server")
            val body = resp.body?.string() ?: error("Empty response")
            parse(body)
        }
    }

    internal fun parse(json: String): List<Star> {
        val arr = JSONArray(json)
        val now = System.currentTimeMillis() / 1000
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val star = Star(
                    location = o.optInt("location", 14),
                    world = o.optInt("world", 0),
                    minTime = o.optLong("minTime", 0),
                    maxTime = o.optLong("maxTime", 0)
                )
                if (star.world > 0 && !star.isStale(now)) add(star)
            }
        }.sortedBy { it.minTime }
    }
}
