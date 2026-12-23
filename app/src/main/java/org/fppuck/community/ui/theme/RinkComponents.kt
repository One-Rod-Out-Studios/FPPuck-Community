package org.fppuck.community.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Navy arena gradient behind every screen. */
val RinkBackdrop: Brush
    get() = Brush.verticalGradient(0f to FppuckBackgroundTop, 0.35f to FppuckBackground, 1f to FppuckBackground)

/**
 * Ice-white card. Content inside reads the card's own ink through the usual
 * theme colours, so existing rows (FphlText, FphlMutedText) need no changes.
 * [stripe] draws the away/home team colours along the top edge.
 */
@Composable
fun IceCard(
    modifier: Modifier = Modifier,
    stripe: Pair<Color, Color>? = null,
    favorite: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = RinkIce, contentColor = RinkInk),
        border = if (favorite) BorderStroke(2.dp, FppuckGold) else null,
    ) {
        Column {
            stripe?.let { (away, home) ->
                Row(Modifier.fillMaxWidth().height(5.dp)) {
                    Box(Modifier.weight(1f).height(5.dp).background(away))
                    Box(Modifier.weight(1f).height(5.dp).background(home))
                }
            }
            MaterialTheme(
                colorScheme = scheme.copy(
                    background = RinkIce, surface = RinkIce,
                    onBackground = RinkInk, onSurface = RinkInk, onSurfaceVariant = RinkInkMuted,
                ),
                typography = MaterialTheme.typography,
                shapes = MaterialTheme.shapes,
                content = content,
            )
        }
    }
}
