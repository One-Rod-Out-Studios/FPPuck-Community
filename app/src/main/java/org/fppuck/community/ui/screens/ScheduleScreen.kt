package org.fppuck.community.ui.screens

import androidx.compose.material3.MaterialTheme
import org.fppuck.community.ui.theme.BarlowCondensed
import org.fppuck.community.ui.theme.TeamColors
import org.fppuck.community.ui.theme.IceCard
import org.fppuck.community.ui.theme.FphlCard
import org.fppuck.community.ui.theme.FphlMutedText
import org.fppuck.community.ui.theme.FphlRed
import org.fppuck.community.ui.theme.FphlText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import org.fppuck.community.data.FavoriteTeamsStore
import org.fppuck.community.data.AccountFavoritesStore
import org.fppuck.community.data.LiveGameRefreshPolicy
import org.fppuck.community.data.ScheduleRepository
import org.fppuck.community.data.ScheduledGame
import org.fppuck.community.data.ScoreboardGame
import org.fppuck.community.data.ScoresRepository
import org.fppuck.community.data.Team
import org.fppuck.community.data.sampleTeams
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.platform.LocalContext

@Composable
fun ScheduleScreen(
    modifier: Modifier = Modifier,
    onScreenSelected: (AppScreen) -> Unit,
    onTeamSelected: (String) -> Unit,
    onGameSelected: (ScoreboardGame) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope =
        rememberCoroutineScope()

    /*
     * Live polling pauses while the app is backgrounded and
     * resumes — with an immediate refresh — when it returns to
     * the foreground.
     */
    val lifecycleOwner =
        LocalLifecycleOwner.current

    var manualRefreshRunning by remember {
        mutableStateOf(false)
    }

    val favoriteTeams =
        remember(AccountFavoritesStore.revision.intValue) {
            FavoriteTeamsStore.load(context)
        }

    var games by remember {
        mutableStateOf<List<ScheduledGame>>(emptyList())
    }

    var scoreboardGames by remember {
        mutableStateOf<List<ScoreboardGame>>(emptyList())
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(Unit) {

        /*
         * Show the lightweight static schedule first.
         * This avoids making the user wait for HockeyShift's
         * rendered page just to see the Schedule tab.
         */
        try {

            games =
                upcomingGames(
                    ScheduleRepository.fetchSchedule()
                )

            errorMessage =
                null

        } catch (
            exception: Exception
        ) {

            errorMessage =
                exception.message
                    ?: "Unknown schedule error"

        } finally {

            isLoading =
                false
        }

        /*
         * Enrich the already-visible schedule in the background
         * with local puck-drop times and Watch Live links.
         */
        try {

            val enrichedSchedule =
                ScheduleRepository.fetchSchedule(
                    context
                )

            games =
                upcomingGames(
                    enrichedSchedule
                )

        } catch (
            exception: Exception
        ) {
            /*
             * Keep the static schedule that is already visible.
             */
        }
    }

    /*
     * Keep today's scores/statuses current while the Schedule
     * screen is open. This lets the Schedule tab become a
     * live scoreboard too instead of staying purely static.
     *
     * Lifecycle-aware cadence: fast while a game is live,
     * moderate while today's games are only scheduled, slow
     * once the day is done. Polling pauses in the background
     * and refreshes immediately on foreground.
     */
    LaunchedEffect(lifecycleOwner) {

        lifecycleOwner.repeatOnLifecycle(
            Lifecycle.State.STARTED
        ) {

            while (true) {

                try {

                    scoreboardGames =
                        ScoresRepository
                            .fetchScoreboard(
                                context
                            )

                } catch (
                    exception: Exception
                ) {
                    /*
                     * Keep the last successful scoreboard snapshot.
                     */
                }

                delay(
                    LiveGameRefreshPolicy
                        .scoreboardPollIntervalMs(
                            scoreboardGames,
                            LocalDate.now()
                        )
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {

        Spacer(
            modifier = Modifier.height(20.dp)
        )

        Text(
            text = "FPHL",
            color = FphlText,
            fontFamily = BarlowCondensed,
            fontSize = 52.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "FEDERAL PROSPECTS HOCKEY LEAGUE",
            color = FphlMutedText,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(
            modifier = Modifier.height(24.dp)
        )

        LeagueTabs(
            currentScreen = AppScreen.SCHEDULE,
            onScreenSelected = onScreenSelected
        )

        Spacer(
            modifier = Modifier.height(24.dp)
        )

        Row(
            modifier =
                Modifier.fillMaxWidth(),
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Text(
                text = "SCHEDULE",
                modifier =
                    Modifier.weight(1f),
                color = FphlText,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            TextButton(
                enabled =
                    !manualRefreshRunning,
                onClick = {

                    coroutineScope.launch {

                        manualRefreshRunning =
                            true

                        try {

                            scoreboardGames =
                                ScoresRepository
                                    .fetchScoreboard(
                                        context =
                                            context,
                                        forceRefresh =
                                            true
                                    )

                        } finally {

                            manualRefreshRunning =
                                false
                        }
                    }
                }
            ) {

                Text(
                    text =
                        if (
                            manualRefreshRunning
                        ) {
                            "REFRESHING..."
                        } else {
                            "REFRESH"
                        },
                    color =
                        if (
                            manualRefreshRunning
                        ) {
                            FphlMutedText
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    fontWeight =
                        FontWeight.Bold
                )
            }
        }

        Spacer(
            modifier = Modifier.height(16.dp)
        )

        when {

            isLoading -> {

                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary
                )
            }

            errorMessage != null -> {

                Text(
                    text =
                        "Unable to load schedule:\n$errorMessage",
                    color = FphlRed,
                    fontSize = 14.sp
                )
            }

            games.isEmpty() -> {

                Text(
                    text = "No upcoming games found.",
                    color = FphlMutedText
                )
            }

            else -> {

                ScheduleList(
                    games = games,
                    scoreboardGames = scoreboardGames,
                    favoriteTeams = favoriteTeams,
                    onTeamSelected = onTeamSelected,
                    onGameSelected = onGameSelected
                )
            }
        }

        Spacer(
            modifier = Modifier.height(24.dp)
        )
    }
}

@Composable
fun ScheduleList(
    games: List<ScheduledGame>,
    scoreboardGames: List<ScoreboardGame>,
    favoriteTeams: Set<String>,
    onTeamSelected: (String) -> Unit,
    onGameSelected: (ScoreboardGame) -> Unit
) {

    val displayFormatter =
        DateTimeFormatter.ofPattern(
            "EEE, MMM d",
            Locale.US
        )

    val groupedGames =
        games.groupBy {
            it.date
        }

    groupedGames.forEach { (date, gamesForDate) ->

        val sortedGamesForDate =
            gamesForDate.filter { game ->

                val awayTeam =
                    findTeamByScheduleName(
                        game.awayTeam
                    )

                val homeTeam =
                    findTeamByScheduleName(
                        game.homeTeam
                    )

                awayTeam?.abbreviation in favoriteTeams ||
                        homeTeam?.abbreviation in favoriteTeams
            } +
                    gamesForDate.filterNot { game ->

                        val awayTeam =
                            findTeamByScheduleName(
                                game.awayTeam
                            )

                        val homeTeam =
                            findTeamByScheduleName(
                                game.homeTeam
                            )

                        awayTeam?.abbreviation in favoriteTeams ||
                                homeTeam?.abbreviation in favoriteTeams
                    }

        Text(
            text = date
                .format(displayFormatter)
                .uppercase(),
            color = FphlMutedText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        sortedGamesForDate.forEach { game ->

            val scheduledGame =
                scheduledGameToScoreboardGame(
                    game
                )

            val liveOrFinalGame =
                scheduledGame
                    ?.let { scheduled ->

                        scoreboardGames.firstOrNull { score ->

                            score.date ==
                                    scheduled.date &&
                                    score.awayAbbreviation ==
                                    scheduled.awayAbbreviation &&
                                    score.homeAbbreviation ==
                                    scheduled.homeAbbreviation
                        }
                    }

            val displayedGame =
                liveOrFinalGame
                    ?.copy(
                        watchUrl =
                            game.watchUrl
                                ?: liveOrFinalGame.watchUrl
                    )
                    ?: scheduledGame

            val isFavoriteGame =
                scheduledGame?.let { scheduled ->

                    scheduled.awayAbbreviation in
                            favoriteTeams ||
                            scheduled.homeAbbreviation in
                            favoriteTeams
                } ?: false

            ScheduleGameCard(
                game = game,
                scoreboardGame =
                    liveOrFinalGame,
                isFavorite =
                    isFavoriteGame,
                onTeamSelected =
                    onTeamSelected,
                onClick = {
                    displayedGame?.let {
                        onGameSelected(it)
                    }
                }
            )

            Spacer(
                modifier =
                    Modifier.height(10.dp)
            )
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )
    }
}

private fun upcomingGames(
    schedule: List<ScheduledGame>
): List<ScheduledGame> {

    return schedule
        .filter {
            !it.date.isBefore(
                LocalDate.now()
            )
        }
        .sortedWith(
            compareBy<ScheduledGame> {
                it.date
            }.thenBy {
                it.sourceStartDateTime
                    ?.toInstant()
                    ?.toEpochMilli()
                    ?: Long.MAX_VALUE
            }.thenBy {
                it.gameNumber
            }
        )
        .take(40)
}

@Composable
fun ScheduleGameCard(
    game: ScheduledGame,
    scoreboardGame: ScoreboardGame?,
    isFavorite: Boolean,
    onTeamSelected: (String) -> Unit,
    onClick: () -> Unit
) {

    IceCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            },
        stripe = TeamColors.of(findTeamByScheduleName(game.awayTeam)?.abbreviation) to
            TeamColors.of(findTeamByScheduleName(game.homeTeam)?.abbreviation),
        favorite = isFavorite,
    ) {

        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {

            val isLive =
                scoreboardGame?.awayScore != null &&
                        scoreboardGame.homeScore != null &&
                        !scoreboardGame.status.contains(
                            "FINAL",
                            ignoreCase = true
                        )

            val scheduledStatus =
                scheduledStatusLabel(
                    game
                )

            val displayIsLive =
                isLive ||
                        scheduledStatus == "LIVE"

            val statusLabel =
                liveDisplayLabel(
                    rawLabel =
                        scoreboardGame
                            ?.localStatusLabel()
                            ?: scheduledStatus,
                    isLive =
                        displayIsLive
                )

            RinkStatusLine(
                label = statusLabel,
                live = displayIsLive,
                favorite = isFavorite
            )

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            ScheduleTeamRow(
                teamName =
                    game.awayTeam,
                score =
                    scoreboardGame
                        ?.awayScore,

                onClick = {
                    findTeamByScheduleName(
                        game.awayTeam
                    )?.let { team ->

                        onTeamSelected(
                            team.abbreviation
                        )
                    }
                }
            )

            Text(
                text = "at",
                color = FphlMutedText,
                fontSize = 12.sp,
                modifier = Modifier.padding(
                    start = 60.dp,
                    top = 4.dp,
                    bottom = 4.dp
                )
            )

            ScheduleTeamRow(
                teamName =
                    game.homeTeam,
                score =
                    scoreboardGame
                        ?.homeScore,

                onClick = {
                    findTeamByScheduleName(
                        game.homeTeam
                    )?.let { team ->

                        onTeamSelected(
                            team.abbreviation
                        )
                    }
                }
            )
        }
    }
}

@Composable
fun ScheduleTeamRow(
    teamName: String,
    score: Int?,
    onClick: () -> Unit
) {

    val team =
        findTeamByScheduleName(
            teamName
        )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                vertical = 4.dp
            ),
        verticalAlignment =
            Alignment.CenterVertically
    ) {

        if (team != null) {

            AsyncImage(
                model = team.logoRes,
                contentDescription =
                    "$teamName logo",
                contentScale =
                    ContentScale.Fit,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clickable(
                            enabled = team != null
                        ) {
                            onClick()
                        }
            )

            Spacer(
                modifier =
                    Modifier.size(12.dp)
            )
        }

        Column(Modifier.weight(1f)) {
            if (team != null) {
                Text(
                    text = team.city,
                    color = FphlMutedText,
                    fontSize = 13.sp
                )
            }
            Text(
                text =
                    team?.name ?: teamName,
                color =
                    FphlText,
                fontSize =
                    18.sp,
                fontWeight =
                    FontWeight.Bold
            )
        }

        score?.let {

            Text(
                text =
                    it.toString(),
                color =
                    FphlText,
                fontFamily =
                    BarlowCondensed,
                fontSize =
                    40.sp,
                fontWeight =
                    FontWeight.Bold
            )
        }
    }
}
private fun liveDisplayLabel(
    rawLabel: String,
    isLive: Boolean
): String {

    val label =
        rawLabel.trim().uppercase()

    if (!isLive) {
        return label
    }

    return when {
        label == "LIVE" ->
            "LIVE"

        label.startsWith(
            "LIVE"
        ) ->
            label

        else ->
            "LIVE • $label"
    }
}

private fun scheduledStatusLabel(
    game: ScheduledGame
): String {

    val startInstant =
        game.sourceStartDateTime
            ?.toInstant()

    val hasReachedPuckDrop =
        game.date == LocalDate.now() &&
                startInstant != null &&
                !startInstant.isAfter(
                    java.time.Instant.now()
                )

    return if (hasReachedPuckDrop) {
        "LIVE"
    } else {
        game.localStartTimeLabel()
            ?: "SCHEDULED"
    }
}

private fun scheduledGameToScoreboardGame(
    game: ScheduledGame
): ScoreboardGame? {

    val awayTeam =
        findTeamByScheduleName(
            game.awayTeam
        )
            ?: return null

    val homeTeam =
        findTeamByScheduleName(
            game.homeTeam
        )
            ?: return null

    return ScoreboardGame(
        date =
            game.date,

        awayAbbreviation =
            awayTeam.abbreviation,

        homeAbbreviation =
            homeTeam.abbreviation,

        awayScore =
            null,

        homeScore =
            null,

        status =
            scheduledStatusLabel(
                game
            ),

        watchUrl =
            game.watchUrl
    )
}
private fun findTeamByScheduleName(
    teamName: String
): Team? {

    val normalizedName =
        teamName
            .trim()
            .lowercase()

    val aliases =
        mapOf(
            "oceanside hc" to
                    "oceanside shock",

            "baton rouge" to
                    "baton rouge kingfish"
        )

    val resolvedName =
        aliases[normalizedName]
            ?: normalizedName

    return sampleTeams.firstOrNull { team ->

        val fullName =
            "${team.city} ${team.name}"
                .trim()
                .lowercase()

        fullName == resolvedName
    }
}