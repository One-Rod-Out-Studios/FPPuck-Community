package org.fppuck.community.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.fppuck.community.R
import org.fppuck.community.data.DevelopmentRoadmap
import org.fppuck.community.data.RoadmapCategory
import org.fppuck.community.data.RoadmapEntry
import org.fppuck.community.data.publicRoadmapEntries
import org.fppuck.community.data.publicStatusLabel

@Composable
fun DevelopmentRoadmapScreen(modifier: Modifier = Modifier) {
    val groups = remember {
        RoadmapCategory.entries.map { it to publicRoadmapEntries(DevelopmentRoadmap.entries, it) }
    }
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().testTag("roadmap-scroll").verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier.widthIn(max = 960.dp).fillMaxWidth().align(Alignment.CenterHorizontally).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(DevelopmentRoadmap.heading, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.semantics { heading() })
                Text(DevelopmentRoadmap.introduction, style = MaterialTheme.typography.bodyLarge)
                Text(DevelopmentRoadmap.disclaimer, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                groups.forEach { (category, entries) ->
                    key(category.name) { RoadmapCategoryCard(category, entries) }
                }
            }
        }
    }
}

@Composable
private fun RoadmapCategoryCard(category: RoadmapCategory, entries: List<RoadmapEntry>) {
    var expanded by rememberSaveable(category.name) { mutableStateOf(false) }
    val angle by animateFloatAsState(if (expanded) 180f else 0f, tween(180), label = "Roadmap expansion")
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .testTag("roadmap-header-${category.name}")
                    .semantics(mergeDescendants = true) {
                        heading()
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                    .clickable(role = Role.Button, onClickLabel = "${if (expanded) "Collapse" else "Expand"} ${category.title}") {
                        expanded = !expanded
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(category.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${entries.size} ${if (entries.size == 1) "entry" else "entries"}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("roadmap-count-${category.name}"))
                }
                Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null,
                    modifier = Modifier.size(24.dp).rotate(angle), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(180)) + fadeIn(tween(120)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(100)),
            ) {
                Column(Modifier.fillMaxWidth().testTag("roadmap-items-${category.name}").padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(category.description, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    entries.forEach { entry ->
                        key(entry.id) {
                            Column(Modifier.fillMaxWidth().testTag("roadmap-entry-${entry.id}").semantics(mergeDescendants = true) {},
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(entry.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                entry.description?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                entry.publicStatusLabel?.let {
                                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
