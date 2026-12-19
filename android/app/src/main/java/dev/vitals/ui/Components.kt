package dev.vitals.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vitals.HISTORY
import java.util.Locale

// ---- formatting ----
fun Float?.n0() = this?.let { String.format(Locale.US, "%.0f", it) } ?: "--"
fun Float?.n1() = this?.let { String.format(Locale.US, "%.1f", it) } ?: "--"
fun Float?.temp(f: Boolean) = this?.let { if (f) String.format(Locale.US, "%.0f°F", it * 9 / 5 + 32) else String.format(Locale.US, "%.0f°C", it) } ?: "--"
fun rate(bps: Float?): String {
    val b = bps ?: return "--"
    return when {
        b >= 1e9 -> String.format(Locale.US, "%.1f GB/s", b / 1e9)
        b >= 1e6 -> String.format(Locale.US, "%.1f MB/s", b / 1e6)
        b >= 1e3 -> String.format(Locale.US, "%.0f KB/s", b / 1e3)
        else -> String.format(Locale.US, "%.0f B/s", b)
    }
}

// ---- tile ----
@Composable
fun Tile(
    tint: Color, modifier: Modifier = Modifier, title: String? = null, alarm: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    val pulse by rememberInfiniteTransition(label = "alarm").animateFloat(
        0.25f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .background(p.surface)
            .background(tint.copy(alpha = if (p.dark) 0.12f else 0.10f))
            .then(if (alarm) Modifier.border(2.dp, p.alarm.copy(alpha = pulse), shape) else Modifier)
            .padding(16.dp),
    ) {
        if (title != null) {
            Text(title, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(8.dp))
        }
        content()
    }
}

@Composable fun Big(text: String, unit: String? = null, color: Color = LocalPalette.current.text, size: Int = 40) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.Bold, lineHeight = size.sp)
        if (unit != null) Text(unit, color = LocalPalette.current.sub, fontSize = (size / 2.6).sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
    }
}

@Composable fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier) {
        Text(label, color = p.sub, fontSize = 11.sp)
        Text(value, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

// ---- ring gauge ----
@Composable
fun Ring(value: Float?, color: Color, size: Dp = 96.dp, stroke: Dp = 10.dp, content: @Composable () -> Unit = {}) {
    val target = ((value ?: 0f) / 100f).coerceIn(0f, 1f)
    val v by animateFloatAsState(target, tween(450), label = "ring")
    val track = LocalPalette.current.sub.copy(alpha = 0.18f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val d = Size(this.size.width - s, this.size.height - s)
            val tl = Offset(s / 2, s / 2)
            drawArc(track, 135f, 270f, false, tl, d, style = Stroke(s, cap = StrokeCap.Round))
            drawArc(color, 135f, 270f * v, false, tl, d, style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

// ---- histogram / sparkline bars ----
@Composable
fun Histogram(values: List<Float>, color: Color, modifier: Modifier = Modifier, max: Float? = null) {
    Canvas(modifier.fillMaxWidth().height(44.dp)) {
        if (values.isEmpty()) return@Canvas
        val top = max ?: values.max().coerceAtLeast(1f)
        val slots = HISTORY
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (slots - 1)) / slots
        val off = slots - values.size
        values.forEachIndexed { i, v ->
            val h = (v / top).coerceIn(0.03f, 1f) * size.height
            drawRoundRect(color.copy(alpha = 0.35f + 0.65f * (i + 1) / values.size),
                Offset((off + i) * (w + gap), size.height - h), Size(w, h), CornerRadius(w / 2))
        }
    }
}

@Composable
fun BarRow(label: String, value: Float?, color: Color, trailing: String) {
    val p = LocalPalette.current
    val v by animateFloatAsState(((value ?: 0f) / 100f).coerceIn(0f, 1f), tween(400), label = "bar")
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Text(label, color = p.sub, fontSize = 11.sp, modifier = Modifier.width(30.dp))
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(p.sub.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(v).clip(RoundedCornerShape(4.dp)).background(color))
        }
        Text(trailing, color = p.text, fontSize = 11.sp, modifier = Modifier.width(58.dp).padding(start = 8.dp))
    }
}
