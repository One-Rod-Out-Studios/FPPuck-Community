package org.fppuck.community.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.fppuck.community.data.AccountFavoritesStore
import org.fppuck.community.data.AchievementProgress
import org.fppuck.community.data.Achievements

private val LockedFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Sidebar page listing the 10 local achievements, unlocked first. */
@Composable
fun AchievementsPage() {
    val context = LocalContext.current
    val state = remember(AchievementProgress.revision.intValue, AccountFavoritesStore.revision.intValue) {
        AchievementProgress.state(context)
    }
    val unlocked = Achievements.unlockedCount(state)

    Text("$unlocked of ${Achievements.ALL.size} unlocked", style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold, modifier = Modifier.testTag("achievements-count"))
    Text("Achievements are saved on this device as you use FPPuck.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    Achievements.ALL.sortedBy { !it.unlocked(state) }.forEach { achievement ->
        val done = achievement.unlocked(state)
        val current = achievement.current(state)
        Card(
            modifier = Modifier.fillMaxWidth().testTag("achievement-${achievement.id}")
                .semantics { contentDescription = "${achievement.title}, ${if (done) "unlocked" else "locked"}" },
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(achievement.icon), contentDescription = null,
                    modifier = Modifier.size(48.dp).alpha(if (done) 1f else 0.45f),
                    colorFilter = if (done) null else LockedFilter)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(achievement.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(achievement.criteria, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (done) {
                        Text("Unlocked", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    } else if (achievement.goal > 1) {
                        LinearProgressIndicator(progress = { current / achievement.goal.toFloat() },
                            modifier = Modifier.fillMaxWidth())
                        Text("$current / ${achievement.goal}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
