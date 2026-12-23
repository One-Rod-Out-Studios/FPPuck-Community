package org.fppuck.community.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Direct client for the DigitalShift web API that the
 * federalhockey.com frontend itself consumes
 * (web.api.digitalshift.ca).
 *
 * Login carries no secret: the client_service_id is public
 * and appears in every asset URL the site loads, and the
 * returned ticket hash is stable across logins. Partials
 * endpoints answer with a {"content": "<html fragment>"}
 * envelope; the rows are structured HTML (player anchors,
 * jersey cells, position cells), so Jsoup reads them
 * without the flattened-text corruption of the WebView
 * scraper (FPPuck #006).
 *
 * Auth note (verified live 2026-12-09): the ticket is
 * accepted as a `ticket` query parameter, which this
 * client uses. During final verification an
 * `Authorization: ticket="<hash>"` header also succeeded,
 * but an earlier probe of the same day saw that variant
 * rejected with 401, so the query parameter is the
 * stable route. Browser-like headers are sent regardless.
 */
object DigitalShiftApi {

    private const val BASE_URL =
        "https://web.api.digitalshift.ca"

    /*
     * The same public client identifier the site's own
     * frontend sends on every login. Not a secret: it
     * appears in every asset URL federalhockey.com loads.
     */
    private const val CLIENT_SERVICE_ID =
        "603c74d0-0ed2-4d3f-8171-b447f9398da4"

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private const val SITE_ORIGIN =
        "https://www.federalhockey.com"

    private const val HTTP_OK = 200
    private const val HTTP_UNAUTHORIZED = 401
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000

    @Volatile
    private var cachedTicket: String? = null

    /**
     * Fetches a team's skater stats partial and parses the
     * structured player rows into [TeamPlayer] records keyed
     * by stable provider id.
     *
     * Throws on any failure so the caller can fall back to
     * the WebView scraper.
     */
    suspend fun fetchTeamRoster(
        teamId: String
    ): List<TeamPlayer> =
        withContext(Dispatchers.IO) {

            var response =
                requestTeamStats(teamId)

            if (response.first == HTTP_UNAUTHORIZED) {
                // Ticket expired or invalidated: re-login once.
                cachedTicket = null

                response =
                    requestTeamStats(teamId)
            }

            val (status, body) = response

            if (status != HTTP_OK) {
                error(
                    "DigitalShift API returned HTTP $status for team $teamId"
                )
            }

            parseRosterFragment(
                JSONObject(body)
                    .optString("content")
            )
        }

    suspend fun fetchPlayerFragment(playerId: String): String = withContext(Dispatchers.IO) {
        require(playerId.isNotEmpty() && playerId.all(Char::isDigit))
        fun request() = requestWithTicket(
            "/partials/stats/player",
            listOf("player_id" to playerId, "ticket" to (cachedTicket ?: loginForTicket()))
        )
        var response = request()
        if (response.first == HTTP_UNAUTHORIZED) {
            cachedTicket = null
            response = request()
        }
        if (response.first != HTTP_OK) throw IOException("Player request failed: HTTP " + response.first)
        JSONObject(response.second).getString("content")
    }

    suspend fun fetchSeasonSchedule(): List<ScheduledGame> = withContext(Dispatchers.IO) {
        fun request() = requestWithTicket(
            "/partials/stats/schedule/table",
            listOf(
                "season_id" to "10958",
                "all" to "true",
                "limit" to "1000",
                "ticket" to (cachedTicket ?: loginForTicket())
            )
        )
        var response = request()
        if (response.first == HTTP_UNAUTHORIZED) {
            cachedTicket = null
            response = request()
        }
        if (response.first != HTTP_OK) throw IOException("Schedule request failed: HTTP " + response.first)
        parseScheduleFragment(JSONObject(response.second).getString("content"))
    }

    internal fun parseScheduleFragment(html: String): List<ScheduledGame> {
        // HockeyShift embeds the same JSON array in its desktop and mobile tables.
        val prefix = "ctrl.schedule="
        val data = Jsoup.parse(html).selectFirst("tbody[ng-init^=ctrl.schedule=]")
            ?: error("HockeyShift season schedule is missing.")
        val rows = JSONArray(data.attr("ng-init").removePrefix(prefix))
        val games = mutableListOf<ScheduledGame>()
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            if (row.optString("type") != "game") continue
            val number = row.optString("number").toIntOrNull() ?: continue
            val date = LocalDate.parse(row.getString("date"))
            val start = try {
                val time = LocalTime.parse(row.optString("time"))
                ZonedDateTime.of(date, time, ZoneId.of(row.optString("time_zone")))
            } catch (unknownTime: DateTimeException) {
                null
            }
            games += ScheduledGame(
                gameNumber = number,
                date = date,
                awayTeam = row.getString("away_team"),
                homeTeam = row.getString("home_team"),
                sourceStartDateTime = start,
                sourceTimeZoneAbbreviation = row.optString("time_zone_abbr").takeUnless {
                    row.isNull("time_zone_abbr") || it.isBlank()
                },
                watchUrl = row.optString("watch_live_url").takeIf { it.startsWith("https://") || it.startsWith("http://") }
            )
        }
        check(games.isNotEmpty()) { "HockeyShift returned no schedule games." }
        return games.sortedWith(compareBy<ScheduledGame> { it.date }.thenBy { it.sourceStartDateTime?.toInstant()?.toEpochMilli() ?: Long.MAX_VALUE }.thenBy { it.gameNumber })
    }

    private fun requestTeamStats(
        teamId: String
    ): Pair<Int, String> {

        val ticket =
            cachedTicket ?: loginForTicket()

        return requestWithTicket(
            path = "/partials/stats/team/stats",
            params = listOf(
                "team_id" to teamId,
                "ticket" to ticket
            )
        )
    }

    private fun loginForTicket(): String {

        synchronized(this) {
            cachedTicket?.let {
                return it
            }

            val connection =
                URL("$BASE_URL/login")
                    .openConnection() as HttpURLConnection

            return try {
                connection.requestMethod = "POST"
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.useCaches = false
                connection.doOutput = true

                applyBrowserHeaders(connection)
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json;charset=utf-8"
                )

                connection.outputStream.use { output ->
                    output.write(
                        JSONObject()
                            .put(
                                "client_service_id",
                                CLIENT_SERVICE_ID
                            )
                            .toString()
                            .toByteArray(Charsets.UTF_8)
                    )
                }

                val status = connection.responseCode

                if (status != HTTP_OK) {
                    error(
                        "DigitalShift login returned HTTP $status"
                    )
                }

                val ticket =
                    JSONObject(
                        connection.inputStream
                            .use { it.readBytes() }
                            .toString(Charsets.UTF_8)
                    )
                        .getJSONObject("ticket")
                        .getString("hash")

                cachedTicket = ticket

                ticket
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun requestWithTicket(
        path: String,
        params: List<Pair<String, String>>
    ): Pair<Int, String> {

        val query =
            params.joinToString("&") { (key, value) ->
                "${URLEncoder.encode(key, "UTF-8")}" +
                        "=${URLEncoder.encode(value, "UTF-8")}"
            }

        val connection =
            URL("$BASE_URL$path?$query")
                .openConnection() as HttpURLConnection

        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.useCaches = false

            applyBrowserHeaders(connection)

            val status = connection.responseCode

            val body =
                try {
                    connection.inputStream
                        .use { it.readBytes() }
                        .toString(Charsets.UTF_8)
                } catch (
                    exception: IOException
                ) {
                    connection.errorStream
                        ?.use { it.readBytes() }
                        ?.toString(Charsets.UTF_8)
                        .orEmpty()
                }

            status to body
        } finally {
            connection.disconnect()
        }
    }

    private fun applyBrowserHeaders(
        connection: HttpURLConnection
    ) {
        /*
         * The API rejects requests that do not look like
         * they come from the site itself (verified during
         * the #008 research).
         */
        connection.setRequestProperty(
            "Accept",
            "application/json, text/plain, */*"
        )
        connection.setRequestProperty(
            "User-Agent",
            USER_AGENT
        )
        connection.setRequestProperty(
            "Origin",
            SITE_ORIGIN
        )
        connection.setRequestProperty(
            "Referer",
            "$SITE_ORIGIN/"
        )
        connection.setRequestProperty(
            "Accept-Language",
            "en-US,en;q=0.9"
        )
    }

    /**
     * Parses the skater table of a team stats partial.
     *
     * The partial renders the skater table twice (two
     * identical tables behind the Player/Goalie tab
     * controls), so rows are de-duplicated by provider id
     * while preserving first-seen order.
     */
    internal fun parseRosterFragment(
        fragment: String
    ): List<TeamPlayer> {

        if (fragment.isBlank()) {
            error(
                "Empty DigitalShift fragment."
            )
        }

        val document =
            Jsoup.parseBodyFragment(fragment)

        val roster =
            LinkedHashMap<String, TeamPlayer>()

        document
            .select("table#stats-players-active tbody tr")
            .forEach { row ->

                val nameCell =
                    row.selectFirst(
                        "td.main-column-name"
                    )
                        ?: return@forEach

                val link =
                    nameCell.selectFirst(
                        "a.person-inline"
                    )
                        ?: return@forEach

                val playerId =
                    Regex("""/player/(\d+)""")
                        .find(link.attr("href"))
                        ?.groupValues
                        ?.getOrNull(1)
                        ?: return@forEach

                val sourceName =
                    link.text().trim()

                if (sourceName.isEmpty()) {
                    return@forEach
                }

                val cells =
                    row.select("td")

                val number =
                    cells.getOrNull(0)
                        ?.text()
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }

                val position =
                    cells.getOrNull(2)
                        ?.text()
                        ?.trim()
                        .orEmpty()

                val rookie =
                    nameCell
                        .select("span[tooltip]")
                        .any {
                            it.attr("tooltip")
                                .equals(
                                    "Rookie",
                                    ignoreCase = true
                                )
                        }

                roster.putIfAbsent(
                    playerId,
                    TeamPlayer(
                        number = number,
                        name =
                            formatPlayerName(
                                sourceName
                            ),
                        position = position,
                        rookie = rookie,
                        playerId = playerId
                    )
                )
            }

        if (roster.isEmpty()) {
            error(
                "No roster rows found in the DigitalShift fragment."
            )
        }

        return roster.values.toList()
    }

    /**
     * Converts the provider's "Last, First" order into the
     * "First Last" order the app displays everywhere.
     */
    internal fun formatPlayerName(
        sourceName: String
    ): String {

        val separator =
            sourceName.indexOf(',')

        if (separator <= 0) {
            return sourceName
        }

        val first =
            sourceName
                .substring(separator + 1)
                .trim()

        val last =
            sourceName
                .substring(0, separator)
                .trim()

        return "$first $last"
    }
}
