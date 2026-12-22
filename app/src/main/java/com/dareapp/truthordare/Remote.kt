package com.dareapp.truthordare

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

object Config {
    // GitHub Actions replaces this with your "owner/repo" during the build.
    const val REPO = "__REPO__"
    val cardsUrl: String get() = "https://raw.githubusercontent.com/$REPO/main/cards.json"
}

/** Cards for one audience, grouped by level name. */
data class Bank(
    val truths: Map<String, List<String>>,
    val dares: Map<String, List<String>>
)

object RemoteCards {
    private const val FILE = "remote_cards.json"

    fun refresh(ctx: Context): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(Config.cardsUrl + "?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            if (conn.responseCode != 200) return false
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text) // make sure it parses before saving
            ctx.openFileOutput(FILE, Context.MODE_PRIVATE).use { it.write(text.toByteArray()) }
            true
        } catch (e: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    /** Returns banks keyed "both", "pair" (2 players) and "group" (3+ players). */
    fun load(ctx: Context): Map<String, Bank> {
        val text: String = try {
            ctx.openFileInput(FILE).bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            try {
                ctx.assets.open("cards.json").bufferedReader().use { it.readText() }
            } catch (e2: Exception) {
                return emptyMap()
            }
        }
        return try {
            parse(JSONObject(text))
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun parse(o: JSONObject): Map<String, Bank> {
        val out = mutableMapOf<String, Bank>()
        for (key in listOf("both", "pair", "group")) {
            val s = o.optJSONObject(key) ?: continue
            out[key] = Bank(parseMap(s.optJSONObject("truths")), parseMap(s.optJSONObject("dares")))
        }
        if (out.isEmpty()) {
            // older flat format: treat everything as suitable for any group size
            val t = o.optJSONObject("truths")
            val d = o.optJSONObject("dares")
            if (t != null || d != null) out["both"] = Bank(parseMap(t), parseMap(d))
        }
        return out
    }

    private fun parseMap(o: JSONObject?): Map<String, List<String>> {
        if (o == null) return emptyMap()
        val out = mutableMapOf<String, List<String>>()
        for (k in o.keys()) {
            val a = o.getJSONArray(k)
            out[k] = List(a.length()) { a.getString(it) }
        }
        return out
    }
}

class RefreshWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        RemoteCards.refresh(applicationContext)
        return Result.success()
    }
}

fun scheduleRefresh(ctx: Context) {
    val request = PeriodicWorkRequestBuilder<RefreshWorker>(12, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
        "cards_refresh",
        ExistingPeriodicWorkPolicy.KEEP,
        request
    )
}
