package org.fppuck.community.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fppuck.community.data.AccountBadge
import org.fppuck.community.data.Ribbons
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val SilverFill = Color(0xFFD9DEE5)
private val SilverEdge = Color(0xFF6B7380)
private val GoldFill = Color(0xFFF4C542)
private val GoldEdge = Color(0xFF8A6A10)

/** One award ribbon (3:1, like a service ribbon) with its fabric weave, sheen and stars. */
@Composable
fun AwardRibbon(code: String, count: Int, width: Dp, modifier: Modifier = Modifier) {
    val spec = Ribbons.spec(code) ?: return
    val stars = Ribbons.stars(count)
    Box(modifier.size(width, width / 3).clip(RoundedCornerShape(width / 75))
        .semantics { contentDescription = "${spec.title}, ${Ribbons.deviceLabel(count)}" }) {
        Image(painterResource(spec.art), contentDescription = null, contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            // Woven grosgrain: fine vertical threads, then a top-lit sheen.
            val step = size.width / 60f
            var x = 0f
            while (x < size.width) {
                drawRect(Color.Black.copy(alpha = 0.10f), topLeft = Offset(x, 0f),
                    size = androidx.compose.ui.geometry.Size(step / 3f, size.height))
                x += step
            }
            drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.28f), 0.45f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.30f)))
            drawRect(Color.Black.copy(alpha = 0.35f), style = Stroke(width = size.width / 150f))
            val n = if (stars.gold > 0) 1 else stars.silver
            val gap = size.width * (if (n < 4) 13f else 11f) / 90f
            val r = size.height * (if (n < 4) 8.5f else 7f) / 30f
            for (i in 0 until n) {
                val cx = size.width / 2f + (i - (n - 1) / 2f) * gap
                if (stars.gold > 0) star(cx, size.height / 2f, r, GoldFill, GoldEdge)
                else star(cx, size.height / 2f, r, SilverFill, SilverEdge)
            }
        }
    }
}

private fun DrawScope.star(cx: Float, cy: Float, r: Float, fill: Color, edge: Color) {
    val path = Path()
    for (k in 0 until 10) {
        val a = -PI / 2 + k * PI / 5
        val rr = if (k % 2 == 0) r else r * 0.42f
        val px = cx + (rr * cos(a)).toFloat()
        val py = cy + (rr * sin(a)).toFloat()
        if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, fill)
    drawPath(path, edge, style = Stroke(width = r * 0.08f))
}

/**
 * A sailor's ribbon rack: rows of three with no gaps, senior ribbons on top and to the
 * wearer's right (the viewer's left), and the short row on top, centered.
 */
@Composable
fun RibbonRack(badges: List<AccountBadge>, ribbonWidth: Dp, modifier: Modifier = Modifier) {
    val rows = Ribbons.rackRows(Ribbons.ordered(badges))
    if (rows.isEmpty()) return
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                row.forEach { AwardRibbon(it.code, it.count, ribbonWidth) }
            }
        }
    }
}
