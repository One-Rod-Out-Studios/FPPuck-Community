package org.fppuck.community.data

import android.content.Context
import org.fppuck.community.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class UpdateState { CURRENT, AVAILABLE, REQUIRED }

data class VersionPolicy(val minimumVersionCode: Int, val latestVersionCode: Int)

/**
 * Update check against the account server's public version policy. People may be up to two
 * public Play releases behind; older builds must update. If the server can't be reached the
 * app opens normally, so an outage never locks anyone out.
 */
object AppUpdates {
    private const val PREFS = "fppuck_updates"
    private const val DISMISSED = "dismissed_latest"

    fun state(installed: Int, policy: VersionPolicy?): UpdateState = when {
        policy == null -> UpdateState.CURRENT
        policy.minimumVersionCode > 0 && installed < policy.minimumVersionCode -> UpdateState.REQUIRED
        policy.latestVersionCode > installed -> UpdateState.AVAILABLE
        else -> UpdateState.CURRENT
    }

    /** Only checks when an account server is configured (fppuck.accountApiBaseUrl). */
    val enabled: Boolean get() = BuildConfig.ACCOUNT_API_BASE_URL.isNotBlank()

    fun parse(body: String): VersionPolicy? = runCatching {
        val json = JSONObject(body)
        val min = json.getInt("minimumVersionCode")
        val latest = json.getInt("latestVersionCode")
        if (min < 0 || latest < 0) null else VersionPolicy(min, latest)
    }.getOrNull()

    suspend fun fetch(): VersionPolicy? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL("${BuildConfig.ACCOUNT_API_BASE_URL}/version").openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                connection.requestMethod = "GET"
                if (connection.responseCode != 200) return@runCatching null
                val text = connection.inputStream.bufferedReader().use { it.readText().take(4096) }
                parse(text)
            } finally { connection.disconnect() }
        }.getOrNull()
    }

    /** The gentle prompt shows once for each new release. */
    fun shouldPrompt(context: Context, latest: Int): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(DISMISSED, 0) < latest

    fun dismiss(context: Context, latest: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(DISMISSED, latest).apply()
    }
}
