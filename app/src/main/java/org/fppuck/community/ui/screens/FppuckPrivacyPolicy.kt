package org.fppuck.community.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Concise in-app privacy page for FPPuck.
 *
 * Explains the local/profile, account-name, private sign-in directory and push
 * boundaries. The public policy/deletion URLs are deployment release gates.
 */

private const val POLICY_CONTENT_DESCRIPTION = "FPPuck privacy policy"

@Composable
fun FppuckPrivacyPolicy() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = POLICY_CONTENT_DESCRIPTION },
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Guest favorites and settings are stored on this device. Signed-in favorite teams and players sync privately through the FPPuck account service. Android may back up known appearance, alert and guest favorite settings under your device backup settings; Signing in syncs account favorites; appearance and notification choices remain device-local. Optional Google sign-in uses Firebase Authentication; FPPuck’s private account service stores your registered name, synced favorite teams and players, account-wide badge awards and recorded FPPuck sessions against your Firebase account ID. A registered account name represents you in community features. Your Google email and private sign-in history are visible only to you and FPPuck admins; they are not a public profile. FPPuck never receives your Google password.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = "FPPuck caches news headlines on this device. Guest reading history stays on this device. When you sign in, our news service stores opened headline IDs with a hashed account ID so your reading history follows you across devices. Links open in your browser, where the publisher’s privacy policy applies.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = "Firebase Cloud Messaging processes installation and delivery information for optional team alerts. Sports-data providers receive network requests such as your IP address. FPPuck has no advertising or analytics SDK and does not request location permission.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text("Delete your FPPuck account and account-wide badges under Settings > Account & Badges, or through the deletion page of whoever runs the account server this build uses. Account deletion removes synced favorites; separate guest favorites remain on the device and can be removed under Manage Favorites while signed out. If you publish your own build, replace this page with your own privacy policy.")
        }
    }
}
