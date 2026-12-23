package org.fppuck.community.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebSettings
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.Jsoup
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

object LiveGameRepository {

    private const val CACHE_DURATION_MS =
        8_000L

    private val refreshCache =
        LiveGameRefreshCache()

    private val fetchMutex =
        Mutex()

    @Volatile
    private var capturedAuthorizationHeader: String? =
        null

    suspend fun fetchLiveState(
        context: Context,
        gameId: String,
        forceRefresh: Boolean = false
    ): LiveGameState? {

        if (!forceRefresh) {

            refreshCache
                .cachedState(
                    gameId,
                    CACHE_DURATION_MS
                )
                ?.let {
                    return it
                }
        }

        /*
         * Consecutive failures open a retry window: serve the
         * last known state instead of burning another full
         * fetch (direct API + WebView bootstrap) on a provider
         * that is not answering.
         */
        if (
            refreshCache.isBackedOff(
                gameId
            )
        ) {

            return refreshCache.lastKnownState(
                gameId
            )
        }

        return fetchMutex.withLock {

            if (!forceRefresh) {

                refreshCache
                    .cachedState(
                        gameId,
                        CACHE_DURATION_MS
                    )
                    ?.let {
                        return@withLock it
                    }
            }

            if (
                refreshCache.isBackedOff(
                    gameId
                )
            ) {

                return@withLock refreshCache.lastKnownState(
                    gameId
                )
            }

            /*
             * Sequence token for out-of-order protection: if a
             * newer fetch begins before this one completes,
             * this result is stale and must not overwrite the
             * newer state.
             */
            val fetchSequence =
                refreshCache.beginFetch(
                    gameId
                )

            capturedAuthorizationHeader
                ?.let { authorization ->

                    val directState =
                        runCatching {
                            fetchDirectApiState(
                                gameId = gameId,
                                authorization = authorization
                            )
                        }.getOrNull()

                    if (directState != null) {

                        /*
                         * A transient parse can miss fields
                         * the last known state already had
                         * (missed selectors, absent tables).
                         * Merge instead of replacing, so an
                         * update never erases information
                         * already on screen.
                         */
                        val mergedState =
                            directState
                                .mergedWith(
                                    refreshCache.lastKnownState(
                                        gameId
                                    )
                                )

                        return@withLock commitOrServeLatest(
                            gameId = gameId,
                            state = mergedState,
                            fetchSequence = fetchSequence
                        )
                    }
                }

            /*
             * First load / fallback:
             * render the normal FPHL stats page once. While the
             * WebView loads, shouldInterceptRequest() captures the
             * current DigitalShift Authorization header.
             */
            val url =
                "https://www.federalhockey.com/stats" +
                        "?mobile-app=true&theme=false" +
                        "#/182/game/$gameId/play-by-play"

            val renderedState =
                try {

                    parseLiveState(
                        renderLivePage(
                            context = context,
                            url = url
                        )
                    )

                } catch (
                    cancelled: CancellationException
                ) {

                    throw cancelled

                } catch (
                    exception: Exception
                ) {

                    null
                }

            val directAfterBootstrap =
                capturedAuthorizationHeader
                    ?.let { authorization ->

                        runCatching {
                            fetchDirectApiState(
                                gameId = gameId,
                                authorization = authorization
                            )
                        }.getOrNull()
                    }

            /*
             * Every source failed: record the failure for
             * backoff and keep displaying the last known state.
             */
            if (
                directAfterBootstrap == null &&
                renderedState == null
            ) {

                refreshCache.recordFailure(
                    gameId
                )

                return@withLock refreshCache.lastKnownState(
                    gameId
                )
            }

            /*
             * Merge in priority order: the direct-API parse
             * wins field-wise, the rendered page fills its
             * gaps, and the last known state fills any
             * remaining gaps. An incomplete update can no
             * longer erase information already on screen;
             * the one exception is data the provider
             * explicitly removes (see mergedWith).
             */
            val previousState =
                refreshCache.lastKnownState(
                    gameId
                )

            val parsed =
                directAfterBootstrap
                    ?.mergedWith(renderedState)
                    ?.mergedWith(previousState)
                    ?: renderedState
                        ?.mergedWith(previousState)
                    ?: previousState

            if (parsed == null) {

                refreshCache.recordFailure(
                    gameId
                )

                return@withLock null
            }

            commitOrServeLatest(
                gameId = gameId,
                state = parsed,
                fetchSequence = fetchSequence
            )
        }
    }

    /*
     * Commit a parsed state unless a newer fetch has begun.
     * A rejected (stale) result must not overwrite the newer
     * state; serve the newest available state instead.
     */
    private fun commitOrServeLatest(
        gameId: String,
        state: LiveGameState,
        fetchSequence: Long
    ): LiveGameState? {

        if (
            refreshCache.commit(
                gameId,
                state,
                fetchSequence
            )
        ) {

            return state
        }

        return refreshCache.lastKnownState(
            gameId
        ) ?: state
    }

    private suspend fun fetchDirectApiState(
        gameId: String,
        authorization: String
    ): LiveGameState? =
        withContext(
            Dispatchers.IO
        ) {

            val gameHtml =
                fetchDigitalShiftPartial(
                    url =
                        "https://web.api.digitalshift.ca/" +
                                "partials/stats/game" +
                                "?game_id=$gameId",
                    authorization =
                        authorization
                )
                    ?: return@withContext null

            val playByPlayHtml =
                fetchDigitalShiftPartial(
                    url =
                        "https://web.api.digitalshift.ca/" +
                                "partials/stats/game/play-by-play" +
                                "?game_id=$gameId",
                    authorization =
                        authorization
                )
                    ?: return@withContext null

            parseDirectApiState(
                gameHtml = gameHtml,
                playByPlayHtml = playByPlayHtml
            )
        }

    private fun fetchDigitalShiftPartial(
        url: String,
        authorization: String
    ): String? {

        val connection =
            URL(url)
                .openConnection()
                    as HttpURLConnection

        return try {

            connection.requestMethod =
                "GET"

            connection.connectTimeout =
                8_000

            connection.readTimeout =
                8_000

            connection.useCaches =
                false

            connection.setRequestProperty(
                "Authorization",
                authorization
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            connection.setRequestProperty(
                "Origin",
                "https://www.federalhockey.com"
            )

            connection.setRequestProperty(
                "Referer",
                "https://www.federalhockey.com/"
            )

            val responseCode =
                connection.responseCode

            if (
                responseCode !in
                200..299
            ) {
                return null
            }

            val body =
                connection.inputStream
                    .bufferedReader()
                    .use {
                        it.readText()
                    }

            JSONObject(
                body
            )
                .optString(
                    "content"
                )
                .takeIf {
                    it.isNotBlank()
                }

        } catch (
            exception: Exception
        ) {

            null

        } finally {

            connection.disconnect()
        }
    }

    /* Visible for testing: exercises the parse stage of the
     * live-state pipeline without Android/WebView machinery. */
    internal fun parseDirectApiState(
        gameHtml: String,
        playByPlayHtml: String
    ): LiveGameState? {

        val gameDocument =
            Jsoup.parse(
                gameHtml
            )

        val gameText =
            gameDocument
                .text()

        val scores =
            gameDocument
                .select(
                    ".title.center.score"
                )
                .mapNotNull {
                    it.text()
                        .trim()
                        .toIntOrNull()
                }

        val awayScore =
            scores.getOrNull(
                0
            )

        val homeScore =
            scores.getOrNull(
                1
            )

        val statusMatch =
            Regex(
                """(\d{1,2}:\d{2})\s*\|\s*(1ST|2ND|3RD|OT\d*|SO|FINAL)""",
                RegexOption.IGNORE_CASE
            )
                .find(
                    gameText
                )

        val headerClock =
            statusMatch
                ?.groupValues
                ?.getOrNull(
                    1
                )

        val period =
            statusMatch
                ?.groupValues
                ?.getOrNull(
                    2
                )
                ?.uppercase()

        val playDocument =
            Jsoup.parse(
                playByPlayHtml
            )

        val playTables =
            playDocument
                .select(
                    "table"
                )
                .filter { table ->

                    val header =
                        table
                            .selectFirst(
                                "tr"
                            )
                            ?.text()
                            ?.uppercase()
                            .orEmpty()

                    header.contains(
                        "PLAY"
                    ) &&
                            header.contains(
                                "TIME"
                            )
                }

        val periodTableIndex =
            when (
                period
            ) {

                "1ST" ->
                    0

                "2ND" ->
                    1

                "3RD" ->
                    2

                else ->
                    null
            }

        val selectedTable =
            periodTableIndex
                ?.let {
                    playTables.getOrNull(
                        it
                    )
                }
                ?: playTables
                    .lastOrNull { table ->

                        table
                            .select(
                                "tr"
                            )
                            .drop(
                                1
                            )
                            .any { row ->

                                val cells =
                                    row.select(
                                        "th, td"
                                    )

                                cells.size >= 4 &&
                                        parseElapsedSeconds(
                                            cells[2]
                                                .text()
                                                .trim()
                                        ) != null
                            }
                    }

        val latestPlay =
            selectedTable
                ?.select(
                    "tr"
                )
                ?.drop(
                    1
                )
                ?.mapNotNull { row ->

                    val cells =
                        row.select(
                            "th, td"
                        )

                    if (
                        cells.size < 4
                    ) {
                        return@mapNotNull null
                    }

                    val type =
                        cells[0]
                            .text()
                            .trim()

                    val teamText =
                        cells[1]
                            .text()
                            .trim()

                    val elapsed =
                        cells[2]
                            .text()
                            .trim()

                    val elapsedSeconds =
                        parseElapsedSeconds(
                            elapsed
                        )
                            ?: return@mapNotNull null

                    var description =
                        cells[3]
                            .text()
                            .trim()

                    description =
                        description
                            .replace(
                                Regex(
                                    """(?i)(\d+\s+mins)(Power Play)"""
                                ),
                                "$1 • $2"
                            )
                            .replace(
                                Regex(
                                    """\s+"""
                                ),
                                " "
                            )
                            .trim()

                    val typeUpper =
                        type.uppercase()

                    val administrative =
                        typeUpper == "GOALIE" ||
                                typeUpper.contains(
                                    "STARTING GOALIE"
                                ) ||
                                description.startsWith(
                                    "Starting Goalie",
                                    ignoreCase = true
                                )

                    if (
                        administrative
                    ) {
                        return@mapNotNull null
                    }

                    val team =
                        Regex(
                            """\b[A-Z]{2,5}\b"""
                        )
                            .find(
                                teamText.uppercase()
                            )
                            ?.value

                    elapsedSeconds to
                            LivePlay(
                                type = type,
                                teamAbbreviation = team,
                                time = elapsed,
                                description = description
                            )
                }
                /*
                 * DigitalShift's raw PBP "Time" is elapsed time.
                 * The greatest elapsed time is the newest event in
                 * the selected period.
                 */
                ?.maxByOrNull {
                    it.first
                }

        val convertedLatestPlay =
            latestPlay
                ?.second
                ?.let { play ->

                    val displayClock =
                        elapsedToRemainingClock(
                            elapsed =
                                play.time,
                            period =
                                period
                        )
                            ?: play.time

                    play.copy(
                        time =
                            displayClock
                    )
                }

        val liveClock =
            convertedLatestPlay
                ?.time
                ?: headerClock

        if (
            awayScore == null &&
            homeScore == null &&
            period == null &&
            convertedLatestPlay == null
        ) {
            return null
        }

        return LiveGameState(
            awayScore = awayScore,
            homeScore = homeScore,
            clock = liveClock,
            period = period,
            lastPlay = convertedLatestPlay
        )
    }

    private fun parseElapsedSeconds(
        raw: String
    ): Int? {

        val parts =
            raw.split(
                ":"
            )

        if (
            parts.size != 2
        ) {
            return null
        }

        val minutes =
            parts[0]
                .toIntOrNull()
                ?: return null

        val seconds =
            parts[1]
                .toIntOrNull()
                ?: return null

        if (
            seconds !in
            0..59
        ) {
            return null
        }

        return minutes * 60 +
                seconds
    }

    /* Visible for testing: exercises the parse stage of the
     * live-state pipeline without Android/WebView machinery. */
    internal fun parseLiveState(
        rawText: String
    ): LiveGameState? {

        val lines =
            rawText.lines()
                .map {
                    it.trim()
                }
                .filter {
                    it.isNotEmpty()
                }

        if (lines.isEmpty()) {
            return null
        }

        val awayIndex =
            lines.indexOfFirst {
                it.equals(
                    "Away",
                    ignoreCase = true
                )
            }

        val homeIndex =
            lines.indexOfFirst {
                it.equals(
                    "Home",
                    ignoreCase = true
                )
            }

        if (
            awayIndex < 0 ||
            homeIndex <= awayIndex
        ) {
            return null
        }

        val statusRegex =
            Regex(
                """^(\d{1,2}:\d{2})\s*\|\s*(.+)$""",
                RegexOption.IGNORE_CASE
            )

        val statusIndex =
            (
                    homeIndex + 1
                            ..
                            minOf(
                                homeIndex + 12,
                                lines.lastIndex
                            )
                    )
                .firstOrNull { index ->
                    statusRegex.matches(
                        lines[index]
                    ) ||
                            lines[index].equals(
                                "FINAL",
                                ignoreCase = true
                            )
                }

        val scoreSectionEnd =
            statusIndex
                ?: minOf(
                    homeIndex + 8,
                    lines.size
                )

        val awayScore =
            lines
                .subList(
                    awayIndex + 1,
                    homeIndex
                )
                .mapNotNull {
                    it.toIntOrNull()
                }
                .lastOrNull()

        val homeScore =
            lines
                .subList(
                    homeIndex + 1,
                    scoreSectionEnd
                )
                .mapNotNull {
                    it.toIntOrNull()
                }
                .lastOrNull()

        val statusLine =
            statusIndex
                ?.let {
                    lines[it]
                }

        val statusMatch =
            statusLine
                ?.let {
                    statusRegex.matchEntire(
                        it
                    )
                }

        val headerClock =
            statusMatch
                ?.groupValues
                ?.getOrNull(1)

        val period =
            when {

                statusMatch != null ->
                    statusMatch.groupValues[2]
                        .trim()

                statusLine?.equals(
                    "FINAL",
                    ignoreCase = true
                ) == true ->
                    "FINAL"

                else ->
                    null
            }

        /*
         * Critical HockeyShift detail:
         *
         * Play-by-Play event times are ELAPSED time in the period,
         * while the hockey scoreboard clock counts DOWN.
         *
         * Example:
         *   PBP event time 11:54
         *   => rink clock remaining 08:06
         *
         * The feed itself is newest-first. Therefore the FIRST
         * real event after the Play / Team / Time header is the
         * freshest event in the current period.
         */
        val rawLastPlay =
            parseLastPlay(
                lines
            )

        val convertedLastPlay =
            rawLastPlay
                ?.let { play ->

                    val displayTime =
                        elapsedToRemainingClock(
                            elapsed = play.time,
                            period = period
                        )
                            ?: play.time

                    play.copy(
                        time = displayTime
                    )
                }

        val liveClock =
            convertedLastPlay
                ?.time
                ?.takeIf {
                    it.matches(
                        Regex(
                            """^\d{1,2}:\d{2}$"""
                        )
                    )
                }
                ?: headerClock

        return LiveGameState(
            awayScore = awayScore,
            homeScore = homeScore,
            clock = liveClock,
            period = period,
            lastPlay = convertedLastPlay
        )
    }

    private fun elapsedToRemainingClock(
        elapsed: String?,
        period: String?
    ): String? {

        val raw =
            elapsed
                ?: return null

        /*
         * Only regulation periods are guaranteed to be 20:00.
         * Do not guess at overtime format.
         */
        val regulationPeriod =
            period
                ?.trim()
                ?.uppercase()
                ?.let {
                    it == "1ST" ||
                            it == "2ND" ||
                            it == "3RD"
                }
                ?: false

        if (!regulationPeriod) {
            return null
        }

        val parts =
            raw.split(
                ":"
            )

        if (parts.size != 2) {
            return null
        }

        val minutes =
            parts[0]
                .toIntOrNull()
                ?: return null

        val seconds =
            parts[1]
                .toIntOrNull()
                ?: return null

        val elapsedSeconds =
            minutes * 60 +
                    seconds

        val periodSeconds =
            20 * 60

        if (
            elapsedSeconds < 0 ||
            elapsedSeconds >
            periodSeconds
        ) {
            return null
        }

        val remaining =
            periodSeconds -
                    elapsedSeconds

        return String.format(
            java.util.Locale.US,
            "%d:%02d",
            remaining / 60,
            remaining % 60
        )
    }

    private fun parseLastPlay(
        lines: List<String>
    ): LivePlay? {

        val playHeaderIndex =
            lines.indexOfFirst { line ->

                val normalized =
                    line
                        .replace(
                            "\t",
                            " "
                        )
                        .replace(
                            Regex("""\s+"""),
                            " "
                        )
                        .trim()
                        .uppercase()

                normalized.contains(
                    "PLAY"
                ) &&
                        normalized.contains(
                            "TEAM"
                        ) &&
                        normalized.contains(
                            "TIME"
                        )
            }

        if (playHeaderIndex < 0) {
            return null
        }

        val teamTimeRegex =
            Regex(
                """^([A-Z]{2,5})\s+(\d{1,2}:\d{2})$"""
            )

        val stopLabels =
            setOf(
                "GAME STATS",
                "SCORING",
                "SHOTS",
                "TEAM STATS",
                "OFFICIALS",
                "TEAM STAFF"
            )

        var index =
            playHeaderIndex + 1

        /*
         * HockeyShift LIVE is newest-first.
         *
         * The previous versions kept walking the feed looking for
         * a "latest" event. That was backwards and eventually
         * landed on early-period / previous-period events.
         *
         * Return the FIRST real hockey event after the header.
         */
        while (
            index + 1 <
            lines.size
        ) {

            val type =
                lines[index]
                    .trim()

            val typeUpper =
                type.uppercase()

            if (
                typeUpper in stopLabels ||
                typeUpper.startsWith(
                    "ADMIN LOGIN"
                ) ||
                typeUpper.startsWith(
                    "COPYRIGHT"
                )
            ) {
                return null
            }

            val teamTime =
                lines[index + 1]
                    .replace(
                        "\t",
                        " "
                    )
                    .replace(
                        Regex("""\s+"""),
                        " "
                    )
                    .trim()
                    .uppercase()

            val match =
                teamTimeRegex
                    .matchEntire(
                        teamTime
                    )

            if (match == null) {

                index++
                continue
            }

            val team =
                match.groupValues[1]

            val time =
                match.groupValues[2]

            val descriptionLines =
                mutableListOf<String>()

            var descriptionIndex =
                index + 2

            while (
                descriptionIndex <
                lines.size
            ) {

                val candidate =
                    lines[descriptionIndex]
                        .trim()

                val candidateUpper =
                    candidate.uppercase()

                /*
                 * Period-boundary markers are separate HockeyShift
                 * feed items. Do not swallow them into a shot /
                 * penalty description.
                 */
                if (
                    candidateUpper.startsWith(
                        "START OF "
                    ) ||
                    candidateUpper.startsWith(
                        "END OF "
                    ) ||
                    candidateUpper in stopLabels ||
                    candidateUpper.startsWith(
                        "ADMIN LOGIN"
                    ) ||
                    candidateUpper.startsWith(
                        "COPYRIGHT"
                    )
                ) {
                    break
                }

                val followingLine =
                    if (
                        descriptionIndex + 1 <
                        lines.size
                    ) {
                        lines[descriptionIndex + 1]
                            .replace(
                                "\t",
                                " "
                            )
                            .replace(
                                Regex("""\s+"""),
                                " "
                            )
                            .trim()
                            .uppercase()
                    } else {
                        ""
                    }

                if (
                    teamTimeRegex.matches(
                        followingLine
                    )
                ) {
                    break
                }

                if (
                    candidate.isNotBlank() &&
                    !candidate.equals(
                        "expand_more",
                        ignoreCase = true
                    )
                ) {
                    descriptionLines.add(
                        candidate
                    )
                }

                descriptionIndex++
            }

            var description =
                descriptionLines
                    .joinToString(
                        " "
                    )
                    .trim()

            description =
                description
                    .replace(
                        Regex(
                            """(?i)(\d+\s+mins)(Power Play)"""
                        ),
                        "$1 • $2"
                    )
                    .replace(
                        Regex(
                            """\s+"""
                        ),
                        " "
                    )
                    .trim()

            val administrativeEvent =
                typeUpper == "GOALIE" ||
                        typeUpper.contains(
                            "STARTING GOALIE"
                        ) ||
                        description.startsWith(
                            "Starting Goalie",
                            ignoreCase = true
                        )

            if (!administrativeEvent) {

                return LivePlay(
                    type = type,
                    teamAbbreviation = team,
                    time = time,
                    description = description
                )
            }

            index =
                if (
                    descriptionIndex >
                    index
                ) {
                    descriptionIndex
                } else {
                    index + 2
                }
        }

        return null
    }

    private suspend fun renderLivePage(
        context: Context,
        url: String
    ): String =
        withContext(
            Dispatchers.Main
        ) {

            suspendCancellableCoroutine { continuation ->

                val webView =
                    WebView(context)

                val handler =
                    Handler(
                        Looper.getMainLooper()
                    )

                var started =
                    false

                var finished =
                    false

                var lastLength =
                    -1

                var stableCaptures =
                    0

                fun finish(
                    value: String
                ) {

                    if (finished) {
                        return
                    }

                    finished =
                        true

                    handler
                        .removeCallbacksAndMessages(
                            null
                        )

                    webView.stopLoading()
                    webView.destroy()

                    if (
                        continuation.isActive
                    ) {
                        continuation.resume(
                            value
                        )
                    }
                }

                fun capture(
                    attempt: Int
                ) {

                    webView.evaluateJavascript(
                        """
                        (function() {

                            if (!document.body) {
                                return "";
                            }

                            return document.body.innerText || "";
                        })()
                        """.trimIndent()
                    ) { result ->

                        val text =
                            runCatching {

                                if (
                                    result == null ||
                                    result == "null"
                                ) {
                                    ""
                                } else {

                                    JSONTokener(result)
                                        .nextValue()
                                        .toString()
                                }

                            }.getOrDefault("")

                        if (
                            text.length ==
                            lastLength &&
                            text.isNotBlank()
                        ) {
                            stableCaptures++
                        } else {
                            stableCaptures = 0
                        }

                        lastLength =
                            text.length

                        val normalized =
                            text
                                .replace(
                                    "\t",
                                    " "
                                )
                                .uppercase()

                        val hasLiveHeader =
                            normalized.contains(
                                "AWAY"
                            ) &&
                                    normalized.contains(
                                        "HOME"
                                    )

                        val hasPlayTable =
                            normalized.contains(
                                "PLAY"
                            ) &&
                                    normalized.contains(
                                        "TEAM"
                                    ) &&
                                    normalized.contains(
                                        "TIME"
                                    )

                        val ready =
                            hasLiveHeader &&
                                    hasPlayTable &&
                                    attempt >= 4 &&
                                    stableCaptures >= 1

                        if (
                            ready ||
                            attempt >= 20
                        ) {

                            finish(
                                text
                            )

                        } else {

                            handler.postDelayed(
                                {
                                    capture(
                                        attempt + 1
                                    )
                                },
                                250
                            )
                        }
                    }
                }

                webView.settings
                    .javaScriptEnabled =
                    true

                webView.settings
                    .domStorageEnabled =
                    true

                webView.settings
                    .cacheMode =
                    WebSettings.LOAD_NO_CACHE

                webView.clearCache(
                    true
                )

                webView.webViewClient =
                    object : WebViewClient() {

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {

                            val requestUrl =
                                request
                                    ?.url
                                    ?.toString()
                                    .orEmpty()

                            if (
                                requestUrl.startsWith(
                                    "https://web.api.digitalshift.ca/",
                                    ignoreCase = true
                                )
                            ) {

                                request
                                    ?.requestHeaders
                                    ?.entries
                                    ?.firstOrNull {
                                        it.key.equals(
                                            "Authorization",
                                            ignoreCase = true
                                        )
                                    }
                                    ?.value
                                    ?.takeIf {
                                        it.isNotBlank()
                                    }
                                    ?.let {
                                        capturedAuthorizationHeader =
                                            it
                                    }
                            }

                            return super.shouldInterceptRequest(
                                view,
                                request
                            )
                        }

                        override fun onPageFinished(
                            view: WebView,
                            pageUrl: String
                        ) {

                            if (started) {
                                return
                            }

                            started =
                                true

                            handler.postDelayed(
                                {
                                    capture(
                                        0
                                    )
                                },
                                250
                            )
                        }
                    }

                continuation
                    .invokeOnCancellation {

                        handler
                            .removeCallbacksAndMessages(
                                null
                            )

                        webView.destroy()
                    }

                webView.loadUrl(
                    url
                )
            }
        }
}
