package org.fppuck.community.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.fppuck.community.ui.theme.BarlowCondensed
import org.fppuck.community.ui.theme.FppuckAccent
import org.fppuck.community.ui.theme.RinkBackdrop

private const val PACKAGE = "org.fppuck.community"

fun openPlayListing(context: Context) {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PACKAGE")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(market) }.onFailure {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$PACKAGE"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Full-screen and not dismissible: this build is too old to keep using. */
@Composable
fun UpdateRequiredScreen() {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(RinkBackdrop).padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("UPDATE\nREQUIRED", fontFamily = BarlowCondensed, fontSize = 48.sp, lineHeight = 46.sp,
                textAlign = TextAlign.Center, color = androidx.compose.ui.graphics.Color.White)
            Text("This version of FPPuck is too old to keep using. Update from Google Play to get back to scores, schedules and alerts.",
                textAlign = TextAlign.Center, color = androidx.compose.ui.graphics.Color(0xFFB8C6DD))
            Button(onClick = { openPlayListing(context) }, shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FppuckAccent)) { Text("Update on Google Play") }
        }
    }
}

/** A gentle prompt, shown once per new release. */
@Composable
fun UpdateAvailableDialog(onLater: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text("Update available") },
        text = { Text("A new version of FPPuck is on Google Play. Updating keeps you on the newest features and fixes.") },
        confirmButton = { TextButton(onClick = { onLater(); openPlayListing(context) }) { Text("Update") } },
        dismissButton = { TextButton(onClick = onLater) { Text("Later") } },
    )
}
