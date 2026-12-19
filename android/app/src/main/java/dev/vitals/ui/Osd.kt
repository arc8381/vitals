package dev.vitals.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vitals.*
import dev.vitals.data.Settings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

/** Landscape desk display: 4 always-on columns. */
@Composable
fun Osd(conn: Conn, s: Snapshot?, h: History, st: Settings, ping: Int?) {
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusLine(conn, s, ping)
        if (s == null) { EmptyState(); return@Column }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CpuTile(s, h, st, Modifier.fillMaxWidth())
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GpuTile(s, h, st, Modifier.fillMaxWidth())
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MemTile(s, h, Modifier.fillMaxWidth())
                NetTile(s, h, ping, Modifier.fillMaxWidth())
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DeskClock(s, ping, Modifier.fillMaxWidth())
                StorageTile(s, st, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun DeskClock(s: Snapshot, ping: Int?, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    Tile(p.bat, modifier, "DESK") {
        Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), color = p.text, fontSize = 44.sp)
        Text(SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now), color = p.sub, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Row {
            if (s.battery != null) Stat("Battery", "${s.battery.percent}%", Modifier.weight(1f))
            Stat("Ping", ping?.let { "$it ms" } ?: "--", Modifier.weight(1f))
        }
    }
}
