package org.fppuck.community.ui.screens

import org.fppuck.community.data.AchievementProgress
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.firebase.auth.FirebaseAuth
import org.fppuck.community.data.News
import org.fppuck.community.ui.theme.FphlMutedText
import org.fppuck.community.ui.theme.FphlText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun NewsSection(team: String? = null, player: String? = null) {
    val context = LocalContext.current
    val auth = remember { if (org.fppuck.community.BuildConfig.PUSH_ENABLED) FirebaseAuth.getInstance() else null }
    fun identity() = auth?.currentUser?.uid?.let { "uid/$it" } ?: "guest"
    var profile by remember { mutableStateOf(identity()) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { profile = identity() }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }
    var rows by remember { mutableStateOf(News.cached(context)) }
    var opened by remember(profile) { mutableStateOf(News.opened(context,profile)) }
    var limit by rememberSaveable(team,player) { mutableIntStateOf(5) }
    var failure by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()/1000) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(profile, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                runCatching { News.refresh(context) }
                    .onSuccess { rows = it; failure = false }
                    .onFailure { failure = true }
                loaded = true
                now = System.currentTimeMillis() / 1000
                runCatching { News.sync(context, profile, rows.flatMap { it.aliases + it.id }.toSet()) }
                opened = News.opened(context, profile)
                delay(60000)
            }
        }
    }
    val visible = rows.filter { it.expires > now && (team == null || team in it.teams) && (player == null || player in it.players) }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text("News",color = FphlText,style = MaterialTheme.typography.titleLarge)
        if (visible.isEmpty()) Text(when {
            failure -> "News index unavailable"
            !loaded -> "Loading news…"
            else -> "No recent publications"
        }, color = FphlMutedText)
        visible.take(limit).forEach { row ->
            Text(row.title, color = if (row.wasOpened(opened)) FphlMutedText else FphlText,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.fillMaxWidth().semantics {
                    stateDescription = if (row.wasOpened(opened)) "Opened" else "Unopened"
                }.clickable(role = Role.Button) {
                    val selected = profile

                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(row.url)).addCategory(Intent.CATEGORY_BROWSABLE))
                    } catch (_: android.content.ActivityNotFoundException) {
                        Toast.makeText(context,"No browser available",Toast.LENGTH_SHORT).show()
                        return@clickable
                    }
                    AchievementProgress.recordNewsRead(context, row.id)
                    if (!News.mark(context, selected, setOf(row.id))) {
                        Toast.makeText(context,"Opened status could not be saved",Toast.LENGTH_SHORT).show()
                    }
                    opened = News.opened(context,selected)
                    scope.launch { runCatching { News.sync(context,selected,rows.flatMap { it.aliases + it.id }.toSet()) } }
                }.padding(top = 10.dp, bottom = 2.dp))
            Text("Source: ${row.source}", color = FphlMutedText, style = MaterialTheme.typography.bodySmall)
        }
        if (visible.size > limit) TextButton(onClick = { limit += 25 }) { Text("Show more news") }
    }
}
