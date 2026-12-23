package org.fppuck.community.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.fppuck.community.BuildConfig
import org.fppuck.community.R
import org.fppuck.community.data.FavoritePlayersStore
import org.fppuck.community.data.FavoriteTeamsStore
import org.fppuck.community.data.AccountFavoritesStore
import org.fppuck.community.data.AchievementProgress
import org.fppuck.community.data.sampleTeams
import org.fppuck.community.notifications.AlertPreferences
import org.fppuck.community.data.TeamNotificationStore
import org.fppuck.community.ui.theme.FppuckAppearance

@Composable
fun FppuckSidebar(selected: AppScreen, onSelect: (AppScreen) -> Unit) {
    val width = (LocalConfiguration.current.screenWidthDp * .68f).coerceIn(224f, 320f).dp
    ModalDrawerSheet(
        modifier = Modifier.width(width).fillMaxHeight(),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerShape = RoundedCornerShape(topEnd = 20.dp)
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("FPPuck", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 16.dp),
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            SidebarRow("Account & Badges", "Google sign-in and your ribbon rack", AppScreen.ACCOUNT, selected, onSelect,
                leadingIcon = R.drawable.ic_account)
            HorizontalDivider()
            SidebarRow("Appearance", "Light, Dark, System", AppScreen.APPEARANCE, selected, onSelect,
                leadingIcon = R.drawable.ic_appearance)
            SidebarRow("Manage Favorites", "Favorite teams and players", AppScreen.FAVORITES, selected, onSelect,
                leadingIcon = R.drawable.ic_favorites)
            SidebarRow("Notifications", "Game and score alerts", AppScreen.NOTIFICATIONS, selected, onSelect,
                leadingIcon = R.drawable.ic_notifications)
            SidebarRow("Glossary", "Hockey stats and abbreviations", AppScreen.MORE, selected, onSelect,
                leadingIcon = R.drawable.ic_glossary)
            SidebarRow("Support & Contact", "Report an issue", AppScreen.SUPPORT, selected, onSelect,
                leadingIcon = R.drawable.ic_support)
            SidebarRow("Achievements", "Badges you unlock on this device", AppScreen.ACHIEVEMENTS, selected, onSelect,
                leadingIcon = R.drawable.ic_achievements)
            SidebarRow("Patch Notes", "Development changelog", AppScreen.PATCH_NOTES, selected, onSelect,
                leadingIcon = R.drawable.ic_patch_notes)
            SidebarRow("Development Roadmap", "Features and future possibilities", AppScreen.ROADMAP, selected, onSelect,
                leadingIcon = R.drawable.ic_roadmap)
            SidebarRow("Privacy Policy", "Data and privacy", AppScreen.PRIVACY, selected, onSelect,
                leadingIcon = R.drawable.ic_privacy)
        }
        HorizontalDivider()
        SidebarRow("About FPPuck", "Version and credits", AppScreen.ABOUT, selected, onSelect,
            leadingIcon = R.drawable.ic_about)
    }
}

@Composable
private fun SidebarRow(
    title: String,
    subtitle: String,
    screen: AppScreen? = null,
    selected: AppScreen? = null,
    onSelect: (AppScreen) -> Unit = {},
    leadingIcon: Int? = null,
) {
    val colors = MaterialTheme.colorScheme
    val active = screen != null && selected == screen
    Surface(color = if (active) colors.secondaryContainer else colors.surface) {
        val action = if (screen == null) Modifier else Modifier
            .testTag("sidebar-${screen.name}")
            .clickable(role = Role.Button) { onSelect(screen) }
        Row(
            modifier = Modifier.fillMaxWidth().then(action).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingIcon?.let { Icon(painterResource(it), contentDescription = null,
                modifier = Modifier.padding(end = 12.dp).size(24.dp), tint = colors.onSurface) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = if (screen == null) colors.onSurfaceVariant else colors.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (screen != null) Text("›", Modifier.padding(start = 12.dp),
                style = MaterialTheme.typography.titleLarge, color = colors.tertiary)
        }
    }
}

@Composable
fun FppuckMenuBar(title: String, onOpen: () -> Unit, onBack: (() -> Unit)?) {
    Surface(color = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpen) {
                Icon(painterResource(R.drawable.ic_settings_gear), contentDescription = "Open settings")
            }
            Text(title, Modifier.weight(1f).padding(horizontal = 8.dp).testTag("menu-title"),
                style = MaterialTheme.typography.titleLarge)
            onBack?.let { TextButton(onClick = it) { Text("Back") } }
        }
    }
}

@Composable
fun FppuckSidebarPage(
    destination: AppScreen,
    modifier: Modifier = Modifier,
    appearance: FppuckAppearance,
    onAppearanceChange: (FppuckAppearance) -> Unit,
    onBrowseTeams: () -> Unit,
    /*
     * Manage Favorites rows navigate to the same existing detail
     * pages the rest of the app uses. Defaults keep the page usable
     * for callers that only present it, with no team or player open.
     */
    onTeamSelected: (String) -> Unit = {},
    onPlayerSelected: (playerId: String, playerName: String) -> Unit = { _, _ -> }
) {
    if (destination == AppScreen.ROADMAP) {
        val context = LocalContext.current
        LaunchedEffect(Unit) { AchievementProgress.recordRoadmapOpened(context) }
        DevelopmentRoadmapScreen(modifier)
        return
    }
    if (destination == AppScreen.MORE) {
        MoreScreen(modifier)
        return
    }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (destination) {
            AppScreen.ACCOUNT -> AccountSection()
            AppScreen.APPEARANCE -> FppuckAppearance.entries.forEach { mode ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .selectable(selected = mode == appearance, role = Role.RadioButton,
                            onClick = { onAppearanceChange(mode) })
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RadioButton(selected = mode == appearance, onClick = null)
                    Text(mode.label)
                }
            }
            AppScreen.FAVORITES -> FppuckFavoritesPage(onBrowseTeams, onTeamSelected, onPlayerSelected)
            AppScreen.NOTIFICATIONS -> FppuckNotificationsPage()
            AppScreen.ACHIEVEMENTS -> AchievementsPage()
            AppScreen.PATCH_NOTES -> FppuckPublicationCopy("fppuck-patch-notes.txt")
            AppScreen.SUPPORT -> FppuckSupportPage()
            AppScreen.ABOUT -> FppuckAboutPage()
            AppScreen.PRIVACY -> FppuckPrivacyPolicy()
            else -> error("Expected a sidebar destination")
        }
    }
}

@Composable
private fun FppuckFavoritesPage(
    onBrowseTeams: () -> Unit,
    onTeamSelected: (String) -> Unit,
    onPlayerSelected: (playerId: String, playerName: String) -> Unit
) {
    val context = LocalContext.current
    var teamFavorites by remember(AccountFavoritesStore.revision.intValue) { mutableStateOf(FavoriteTeamsStore.load(context)) }
    var playerFavorites by remember(AccountFavoritesStore.revision.intValue) { mutableStateOf(FavoritePlayersStore.load(context)) }

    Text(
        "Signed-in favorites sync with your Google account. Guest favorites stay on this device and merge the first time this account is used here.",
        style = MaterialTheme.typography.bodySmall,
    )
    Text(AccountFavoritesStore.status.value, style = MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = { AccountFavoritesStore.requestSync(context) }) { Text("Sync favorites") }
    Text("Favorite teams (${teamFavorites.size})", style = MaterialTheme.typography.titleSmall)
    if (teamFavorites.isEmpty()) {
        Text("No teams saved yet. Add teams from team screens.", style = MaterialTheme.typography.bodyMedium)
    } else {
        teamFavorites.sorted().forEach { abbreviation: String ->
            val team = sampleTeams.firstOrNull { it.abbreviation == abbreviation }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                /*
                 * Saved team names open the team's existing detail
                 * page, styled as links (primary colour, underlined)
                 * so they read as tappable. An abbreviation that no
                 * longer resolves to a team stays plain text, so
                 * navigation can never land on an empty team page.
                 */
                if (team != null) {
                    Text(team.name,
                        style = MaterialTheme.typography.bodyLarge
                            .copy(textDecoration = TextDecoration.Underline),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                            .testTag("favorite-team-$abbreviation")
                            .clickable(role = Role.Button) { onTeamSelected(abbreviation) })
                } else {
                    Text(abbreviation,
                        modifier = Modifier.weight(1f))
                }
                OutlinedButton(onClick = {
                    teamFavorites = FavoriteTeamsStore.toggle(context, teamFavorites, abbreviation)
                }) {
                    Text("Remove team")
                }
            }
        }
    }

    Text("Favorite players (${playerFavorites.size})", style = MaterialTheme.typography.titleSmall)
    if (playerFavorites.isEmpty()) {
        Text("No players saved yet. Add players from player detail screens.", style = MaterialTheme.typography.bodyMedium)
    } else {
        playerFavorites.entries.sortedBy { entry: Map.Entry<String, String> -> entry.value }.forEach { entry: Map.Entry<String, String> ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                /*
                 * Saved player names open the player's existing
                 * detail page, styled as links (primary colour,
                 * underlined) so they read as tappable. Manage
                 * Favorites stores the stable provider id, so the
                 * profile loads without a team roster lookup.
                 */
                Text(entry.value,
                    style = MaterialTheme.typography.bodyLarge
                        .copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                        .testTag("favorite-player-${entry.key}")
                        .clickable(role = Role.Button) {
                            onPlayerSelected(entry.key, entry.value)
                        })
                OutlinedButton(onClick = {
                    FavoritePlayersStore.remove(context, entry.key)
                    playerFavorites = FavoritePlayersStore.load(context)
                }) {
                    Text("Remove player")
                }
            }
        }
    }

    OutlinedButton(onClick = onBrowseTeams) { Text("Browse teams and players") }
}

@Composable
private fun FppuckNotificationsPage() {
    val context = LocalContext.current
    var masterEnabled by remember { mutableStateOf(AlertPreferences.isEnabled(context)) }
    var snapshot by remember { mutableStateOf(AlertPreferences.snapshot(context)) }
    var allPucksEnabled by remember { mutableStateOf(AlertPreferences.isAllPucksEnabled(context)) }
    val favorites = remember(AccountFavoritesStore.revision.intValue) { FavoriteTeamsStore.load(context) }
    var teamSwitches by remember(AccountFavoritesStore.revision.intValue) {
        mutableStateOf(sampleTeams.associate { it.abbreviation to TeamNotificationStore.isEnabled(context, it.abbreviation) })
    }

    val access = org.fppuck.community.notifications.rememberNotificationAccess()
    val signup by org.fppuck.community.notifications.PushTopics.status
    /* Turning any alert on makes sure Android will actually show it. */
    val askIfBlocked: (Boolean) -> Unit = { checked -> if (checked && BuildConfig.PUSH_ENABLED && !access.enabled) access.ensure() }

    if (!BuildConfig.PUSH_ENABLED) {
        Text("Your choices are saved here. Push alerts are off in this build (no Firebase project is configured).")
    }
    if (BuildConfig.PUSH_ENABLED && !access.enabled) {
        NotificationsBlockedBanner(onTurnOn = access::ensure)
    }
    NotificationSwitchRow("Notifications", masterEnabled, enabled = true) { checked ->
        askIfBlocked(checked)
        AlertPreferences.setEnabled(context, checked)
        masterEnabled = checked
        AchievementProgress.revision.intValue++
    }

    Text("Alert types", style = MaterialTheme.typography.titleSmall)
    AlertPreferences.AlertEvent.ALL.forEach { event: String ->
        val label = when (event) {
            "pregame_reminder" -> "Puck-drop reminders"
            "goal" -> "Goals"
            "score_update" -> "Score updates"
            else -> "Final scores"
        }
        NotificationSwitchRow(label, snapshot[event] == true, masterEnabled) { checked ->
            askIfBlocked(checked)
            AlertPreferences.setOptIn(context, event, checked)
            snapshot = AlertPreferences.snapshot(context)
        }
    }
    NotificationSwitchRow("All puck drops", allPucksEnabled, masterEnabled,
        subtitle = "A reminder before every FPHL game, not just your teams") { checked ->
        askIfBlocked(checked)
        AlertPreferences.setAllPucksEnabled(context, checked)
        allPucksEnabled = checked
        AchievementProgress.revision.intValue++
    }

    HorizontalDivider()
    Text("Team alerts", style = MaterialTheme.typography.titleSmall)
    Text("Favorite teams start on. Switch any team on or off.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    sampleTeams.sortedWith(compareBy({ it.abbreviation !in favorites }, { it.name })).forEach { team ->
        NotificationSwitchRow(team.name, teamSwitches[team.abbreviation] == true, masterEnabled,
            subtitle = if (team.abbreviation in favorites) "Favorite" else null,
            tag = "team-alert-${team.abbreviation}") { checked ->
            askIfBlocked(checked)
            TeamNotificationStore.setEnabled(context, team.abbreviation, checked)
            teamSwitches = teamSwitches + (team.abbreviation to checked)
        }
    }

    if (BuildConfig.PUSH_ENABLED) {
        val signupText = when (signup) {
            org.fppuck.community.notifications.SignupStatus.CONFIRMED -> "Alert sign-ups confirmed."
            org.fppuck.community.notifications.SignupStatus.RETRYING -> "Couldn't confirm alert sign-ups yet. FPPuck keeps retrying while it's open."
            else -> "Checking alert sign-ups..."
        }
        Text(signupText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("alert-signup-status"))
        TextButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }) { Text("Open Android notification settings") }
    }
}

@Composable
private fun NotificationsBlockedBanner(onTurnOn: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("notifications-blocked"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Android is blocking FPPuck alerts", style = MaterialTheme.typography.titleSmall)
            Text("Your switches are saved, but nothing will show on this phone until notifications are allowed.",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = onTurnOn) { Text("Turn on") }
        }
    }
}

@Composable
private fun NotificationSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    subtitle: String? = null,
    tag: String? = null,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = label }.then(if (tag != null) Modifier.testTag(tag) else Modifier),
            onCheckedChange = onChange,
        )
    }
}

@Composable
private fun FppuckSupportPage() {
    Text("Report issues on GitHub. Leave personal data out of issue reports.")
    FppuckExternalLink(label = "Open issues on GitHub", url = "https://github.com/One-Rod-Out-Studios/FPPuck-Community/issues")
}

@Composable
private fun FppuckAboutPage() {
    val context = LocalContext.current
    val versionName = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown"

    Text("Installed version: $versionName", style = MaterialTheme.typography.bodyMedium)

    Text("This is the open-source community edition of FPPuck. Sign-in, alerts and news need your own Firebase project and servers; see the README.", style = MaterialTheme.typography.bodySmall)
    FppuckExternalLink(
        label = "Community source on GitHub (MIT)",
        url = "https://github.com/One-Rod-Out-Studios/FPPuck-Community"
    )

    FppuckPublicationCopy("fppuck-about.txt") {
        FppuckExternalLink(
            label = "Buy the Devs a Coffee",
            url = "https://buymeacoffee.com/onerodoutstudios"
        )
    }

    FppuckExternalLink(
        label = "@OneRodOutStudio",
        url = "https://x.com/OneRodOutStudio"
    )
}

@Composable
private fun FppuckExternalLink(label: String, url: String) {
    val context = LocalContext.current
    var showLinkError by remember { mutableStateOf(false) }

    TextButton(onClick = {
        try {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(url)
                )
            )
            showLinkError = false
        } catch (_: ActivityNotFoundException) {
            showLinkError = true
        }
    }) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                textDecoration = TextDecoration.Underline
            )
        )
    }

    if (showLinkError) {
        Text(
            text = "No app available to open this link.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}
