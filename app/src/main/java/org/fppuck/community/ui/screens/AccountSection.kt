package org.fppuck.community.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.fppuck.community.BuildConfig
import org.fppuck.community.data.AccountRepository
import org.fppuck.community.data.AccountBadge
import org.fppuck.community.data.AccountFavoritesStore
import org.fppuck.community.data.Ribbons
import org.fppuck.community.ui.components.AwardRibbon
import org.fppuck.community.ui.components.RibbonRack
import org.fppuck.community.ui.theme.BarlowCondensed
import org.fppuck.community.ui.theme.FppuckAccent
import org.fppuck.community.ui.theme.FppuckCard
import org.fppuck.community.ui.theme.FppuckGold
import org.fppuck.community.ui.theme.FppuckLive
import org.fppuck.community.ui.theme.FppuckSecondaryText
import org.fppuck.community.ui.theme.IceCard
import org.fppuck.community.ui.theme.RinkIceLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AccountSection() {
    val context = LocalContext.current
    val repository = remember { AccountRepository(context) }
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var user by remember { mutableStateOf(if (BuildConfig.PUSH_ENABLED) repository.user else null) }
    var refreshing by remember(user?.uid) { mutableStateOf(false) }
    var badges by remember(user?.uid) { mutableStateOf<List<AccountBadge>>(emptyList()) }
    var accountName by remember(user?.uid) { mutableStateOf<String?>(null) }
    var accountLoaded by remember(user?.uid) { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    val currentUser = user

    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: androidx.credentials.exceptions.GetCredentialCancellationException) { message = "Sign-in cancelled." }
            catch (_: androidx.credentials.exceptions.NoCredentialException) { message = "No Google sign-in credential is available. Check that a Google account is added to this device and try again." }
            catch (e: Exception) { message = e.message?.take(200) ?: "Unable to complete account action. Please retry." }
            finally { user = repository.user; busy = false }
        }
    }

    LaunchedEffect(currentUser?.uid, revision) {
        if (currentUser == null) return@LaunchedEffect
        refreshing = true
        message = null
        try {
            val profile = repository.account()
            val awarded = repository.badges()
            accountName = profile.accountName
            badges = awarded
            accountLoaded = true
            AccountFavoritesStore.syncQuietly(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: org.fppuck.community.data.AccountRequestException) {
            message = e.message
        } catch (e: java.io.IOException) {
            message = "Couldn’t reach FPPuck’s account service. Check your connection and try Refresh account again."
        } catch (_: Exception) {
            message = if (repository.user == null) "Your session ended. Please sign in again."
                      else "Your account details are temporarily unavailable. Try Refresh account again."
        } finally {
            refreshing = false
            user = repository.user
        }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!BuildConfig.PUSH_ENABLED) {
            AccountPreviewSample()
        } else if (currentUser == null) {
            SignedOutHero(busy = busy, onSignIn = { runAction { repository.signIn() } })
            IceCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("What signing in does", style = MaterialTheme.typography.titleMedium)
                    Bullet("Ribbons follow your Google account to every device.")
                    Bullet("Favorite teams and players sync. Guest favorites on this device merge the first time you sign in.")
                    Bullet("Your registered account name represents you in community features.")
                    Bullet("Your email is private to you and FPPuck admins, who keep a private account directory and sign-in history.")
                    Bullet("Appearance and notification choices stay on each device.")
                }
            }
        } else {
            AccountIdentity(accountName, loaded = accountLoaded)
            if (accountName == null && accountLoaded) {
                IceCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Claim your public name", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = nameInput, onValueChange = { if (it.length <= 24) nameInput = it },
                            label = { Text("Public account name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                        Text("Choose once: 3–24 letters, numbers or underscores, starting with a letter. Names ignore case. Your email will not be used as your public name.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(enabled = !busy && nameInput.matches(Regex("[A-Za-z][A-Za-z0-9_]{2,23}")), onClick = {
                            runAction { accountName = repository.registerAccountName(nameInput).accountName; nameInput = "" }
                        }) { Text("Register account name") }
                    }
                }
            } else if (!accountLoaded && !refreshing) {
                Text("Account details have not loaded yet. Use Refresh to retry.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RibbonPlaque(badges, loaded = accountLoaded)
            if (accountLoaded) RibbonList(badges)
            Card(colors = CardDefaults.cardColors(containerColor = FppuckCard), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Badge recipient ID", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    SelectionContainer { Text(currentUser.uid, color = Color(0xFF9FC0FF), style = MaterialTheme.typography.bodyMedium) }
                    Text("Share this ID privately with FPPuck support to receive a ribbon.", style = MaterialTheme.typography.bodySmall, color = FppuckSecondaryText)
                    Text(AccountFavoritesStore.status.value, style = MaterialTheme.typography.bodySmall, color = FppuckSecondaryText)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { revision++ }, enabled = !busy && !refreshing, modifier = Modifier.weight(1f)) { Text("Refresh", maxLines = 1) }
                OutlinedButton(onClick = { runAction { badges = emptyList(); repository.signOut() } }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Sign out", maxLines = 1) }
                OutlinedButton(onClick = { confirmDelete = true }, enabled = !busy, modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, FppuckLive), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF8A94))) {
                    Text("Delete", maxLines = 1)
                }
            }
        }
        // The account server's site serves its deletion page at /account.
        val accountPage = org.fppuck.community.BuildConfig.ACCOUNT_API_BASE_URL.removeSuffix("/api").let { if (it.isBlank()) "" else "$it/account" }
        if (accountPage.isNotBlank()) TextButton(onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(accountPage))) }
                .onFailure { message = "Open $accountPage in your browser, or contact support." }
        }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Account deletion and support") }
        if (busy || refreshing) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { if (!busy) confirmDelete = false },
        title = { Text("Permanently delete your FPPuck account?") },
        text = { Text("This deletes your FPPuck sign-in record, registered account name, private sign-in history, synced favorite teams and players, and all account-wide badge awards. You will confirm your Google identity first. It does not delete your Google account. This device’s signed-in favorites cache is cleared. Separate guest favorites and notification settings remain on your devices. Other devices refresh when online; remove guest favorites in Manage Favorites while signed out. A minimal deletion lock remains for 30 days after completion plus expiry processing; an incomplete cleanup stays locked until support resolves it.") },
        confirmButton = { TextButton(enabled = !busy, onClick = { runAction {
            repository.deleteAccount(); badges = emptyList(); confirmDelete = false; message = "FPPuck account deleted."
        } }) { Text("Delete account permanently") } },
        dismissButton = { TextButton(enabled = !busy, onClick = { confirmDelete = false }) { Text("Cancel") } }
    )
}

private val SampleRack = listOf(
    AccountBadge("founder", "Founder's Badge"), AccountBadge("bug-hunter", "Bug Hunter", 3),
    AccountBadge("contributor", "Community Contributor"), AccountBadge("closed-tester", "Closed Test Team"),
    AccountBadge(Ribbons.SEASON_VETERAN, "Season Veteran", 2, listOf("2025-26", "2026-27")),
)

@Composable
private fun SignedOutHero(busy: Boolean, onSignIn: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RibbonRack(SampleRack, ribbonWidth = 68.dp)
        Text("EARN YOUR\nRIBBONS", fontFamily = BarlowCondensed, fontSize = 46.sp, lineHeight = 44.sp,
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
        Text("Sign in to collect ribbons, sync your favorite teams and players, and claim your public name.",
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onSignIn, enabled = !busy, shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B2333),
                disabledContainerColor = Color.White, disabledContentColor = Color(0xFF1B2333))) {
            Text("G", color = FppuckAccent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.width(10.dp))
            Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
        }
        Text("Optional. FPPuck works fully without an account.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Bullet(text: String) {
    Row { Text("•  ", color = MaterialTheme.colorScheme.onSurfaceVariant); Text(text, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun AccountIdentity(accountName: String?, loaded: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val initials = (accountName ?: "?").filter { it.isLetterOrDigit() }.take(2).uppercase().ifEmpty { "?" }
        Box(Modifier.size(50.dp).clip(CircleShape).background(FppuckAccent), contentAlignment = Alignment.Center) {
            Text(initials, fontFamily = BarlowCondensed, fontSize = 22.sp, color = Color.White)
        }
        Column {
            Text(if (accountName != null) "@$accountName" else if (loaded) "No public name yet" else "Loading…",
                fontFamily = BarlowCondensed, fontSize = 30.sp, color = MaterialTheme.colorScheme.onBackground)
            Text("Signed in privately with Google", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RibbonPlaque(badges: List<AccountBadge>, loaded: Boolean) {
    val shown = Ribbons.ordered(badges)
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, Color(0xFF2A3C5F)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF1A2A47), Color(0xFF101B31))))
            .padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("RIBBON RACK", fontFamily = BarlowCondensed, fontSize = 14.sp, letterSpacing = 3.sp, color = FppuckGold)
            when {
                !loaded -> Text("Loading ribbons…", color = FppuckSecondaryText, style = MaterialTheme.typography.bodySmall)
                shown.isEmpty() -> Text("No ribbons yet. Your first comes with your first season.", color = FppuckSecondaryText,
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp))
                else -> {
                    RibbonRack(shown, ribbonWidth = 96.dp)
                    Text(if (shown.size == 1) "1 ribbon" else "${shown.size} ribbons", color = FppuckSecondaryText,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun RibbonList(badges: List<AccountBadge>) {
    val shown = Ribbons.ordered(badges)
    IceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            shown.forEachIndexed { i, badge ->
                if (i > 0) HorizontalDivider(color = RinkIceLine)
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AwardRibbon(badge.code, badge.count, 56.dp)
                    Column(Modifier.weight(1f)) {
                        Text(Ribbons.spec(badge.code)?.title ?: badge.title, style = MaterialTheme.typography.titleSmall)
                        val detail = if (badge.code == Ribbons.SEASON_VETERAN && badge.seasons.isNotEmpty()) badge.seasons.joinToString(", ")
                                     else if (badge.count > 1) "Earned ${badge.count} times" else "Earned once"
                        Text("$detail · ${Ribbons.deviceLabel(badge.count)}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("×${badge.count}", fontFamily = BarlowCondensed, fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (shown.all { it.code == Ribbons.SEASON_VETERAN }) {
                if (shown.isNotEmpty()) HorizontalDivider(color = RinkIceLine)
                Text("Use FPPuck each season to add a star to Season Veteran. Ribbons for testing, bug reports and community help are awarded by FPPuck.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

/** Builds without Firebase have no sign-in, so this shows the signed-in layout with sample ribbons. */
@Composable
private fun AccountPreviewSample() {
    Text("Sign-in is off in this build (no Firebase project is configured). This is a sample of the signed-in page.",
        style = MaterialTheme.typography.bodySmall, color = FppuckGold)
    AccountIdentity("ice_fan", loaded = true)
    RibbonPlaque(SampleRack, loaded = true)
    RibbonList(SampleRack)
    Text("A brand-new account starts with one ribbon:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val first = listOf(AccountBadge(Ribbons.SEASON_VETERAN, "Season Veteran", 1, listOf("2026-27")))
    RibbonPlaque(first, loaded = true)
    RibbonList(first)
    Text("Signed out, the page looks like this:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    SignedOutHero(busy = true, onSignIn = {})
}
