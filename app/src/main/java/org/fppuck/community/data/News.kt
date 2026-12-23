package org.fppuck.community.data

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray

internal data class NewsTitle(val id: String, val title: String, val url: String, val expires: Long,
                             val teams: Set<String>, val players: Set<String>, val aliases: Set<String>, val source: String) {
    fun wasOpened(opened: Set<String>) = id in opened || aliases.any(opened::contains)
}

internal object News {
    private val baseUrl get() = org.fppuck.community.BuildConfig.NEWS_BASE_URL
    private val client = OkHttpClient.Builder().followRedirects(false).build()
    private val refreshLock = Mutex()
    private var refreshed = 0L
    private fun prefs(context: Context) = context.getSharedPreferences("fppuck-news", Context.MODE_PRIVATE)
    private fun openedPrefs(context: Context) = context.getSharedPreferences("fppuck-news-opened", Context.MODE_PRIVATE)
    fun opened(context: Context, profile: String): Set<String> =
        (openedPrefs(context).getStringSet(profile, null) ?: prefs(context).getStringSet("opened/$profile", emptySet())).orEmpty().toSet()

    @Synchronized fun mark(context: Context, profile: String, ids: Set<String>): Boolean {
        val previous = opened(context, profile)
        if (previous.containsAll(ids)) return true
        // Finish the small opened-state write before returning to the browser or losing the process.
        return openedPrefs(context).edit().putStringSet(profile, previous + ids).commit()
    }

    private fun strings(values: JSONArray) = (0 until values.length()).map { values.getString(it) }.toSet()
    private fun decode(json: String): List<NewsTitle> {
        val rows = JSONArray(json)
        return (0 until rows.length()).mapNotNull { i ->
            val row = rows.getJSONObject(i)
            val url = row.getString("url")
            val uri = Uri.parse(url)
            if (uri.scheme !in setOf("http","https") || uri.host.isNullOrEmpty() || uri.userInfo != null) return@mapNotNull null
            NewsTitle(row.getString("id"),row.getString("title"),url,row.getLong("expires"),
                strings(row.getJSONArray("teams")),strings(row.getJSONArray("players")),
                strings(row.optJSONArray("aliases") ?: JSONArray()), row.optString("source").ifBlank { uri.host.orEmpty() })
        }
    }

    fun cached(context: Context): List<NewsTitle> = try {
        decode(prefs(context).getString("index", "[]") ?: "[]")
    } catch (_: org.json.JSONException) {
        emptyList()
    }

    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext cached(context)
        refreshLock.withLock {
            if (android.os.SystemClock.elapsedRealtime() - refreshed > 60000 || refreshed == 0L) {
                val request = Request.Builder().url("$baseUrl/v1/news").build()
                client.newCall(request).execute().use { response ->
                    check(response.isSuccessful)
                    val rows = decode(checkNotNull(response.body).string())
                    // Serialize only fields admitted by the client projection.
                    val data = JSONArray()
                    rows.forEach { r -> data.put(org.json.JSONObject().apply {
                        put("id",r.id); put("title",r.title); put("url",r.url); put("expires",r.expires)
                        put("source",r.source)
                        put("teams",JSONArray(r.teams)); put("players",JSONArray(r.players)); put("aliases",JSONArray(r.aliases))
                    }) }
                    prefs(context).edit().putString("index",data.toString()).apply()
                    refreshed = android.os.SystemClock.elapsedRealtime()
                }
            }
            cached(context)
        }
    }

    suspend fun sync(context: Context, profile: String, visible: Set<String>) = withContext(Dispatchers.IO) {
        if (profile == "guest" || baseUrl.isBlank()) return@withContext
        val user = FirebaseAuth.getInstance().currentUser ?: return@withContext
        if (profile != "uid/" + user.uid) return@withContext
        val token = user.getIdToken(false).resultAwait().token ?: return@withContext
        val batches = opened(context,profile).intersect(visible).chunked(500).ifEmpty { listOf(emptyList()) }
        for (batch in batches) {
            val req = Request.Builder().url("$baseUrl/v1/opened")
                .header("Authorization","Bearer $token")
                .post(JSONArray(batch).toString().toRequestBody("application/json".toMediaType())).build()
            client.newCall(req).execute().use {
                check(it.isSuccessful)
                mark(context,profile,strings(JSONArray(checkNotNull(it.body).string())))
            }
        }
    }
}
