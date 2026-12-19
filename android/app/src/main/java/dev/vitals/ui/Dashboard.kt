package dev.vitals.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vitals.*
import dev.vitals.data.Settings

@Composable
fun StatusLine(conn: Conn, snap: Snapshot?, ping: Int?) {
    val p = LocalPalette.current
    val (txt, col) = when (conn) {
        is Conn.Live -> "Live · ${snap?.host ?: conn.host}" to p.gpu
        is Conn.Demo -> "Demo mode" to p.mem
        is Conn.Connecting -> "Connecting to ${conn.host}…" to p.mem
        is Conn.Failed -> "Reconnecting · ${conn.reason}" to p.alarm
        else -> "Not connected" to p.sub
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("●", color = col, fontSize = 12.sp)
        Text(txt, color = p.text, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp).weight(1f))
        if (ping != null) Text("$ping ms", color = p.sub, fontSize = 13.sp)
    }
}

@Composable
fun CpuTile(s: Snapshot, h: History, st: Settings, modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val c = s.cpu ?: return
    val hot = st.alarmsOn && (c.temp ?: 0f) >= st.cpuAlarm
    Tile(p.cpu, modifier, "CPU", hot) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(c.load, p.cpu) { Big(c.load.n0(), "%", size = 28) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.name, color = p.sub, fontSize = 12.sp, maxLines = 1)
                Row { Stat("Clock", "${c.clock.n1()} GHz", Modifier.weight(1f)); Stat("Temp", c.temp.temp(st.fahrenheit), Modifier.weight(1f)) }
                Row { Stat("Power", "${c.power.n0()} W", Modifier.weight(1f)); Stat("Vcore", "${c.voltage.n1()} V", Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Histogram(h.cpu, p.cpu, max = 100f)
    }
}

@Composable
fun CoresTile(s: Snapshot, st: Settings, modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val cores = s.cpu?.cores.orEmpty()
    if (cores.isEmpty()) return
    Tile(p.cpu, modifier, "CORES") {
        cores.forEachIndexed { i, c ->
            BarRow("#${i + 1}", c.load, p.cpu, "${c.load.n0()}% ${c.clock?.let { "%.1f".format(it / 1000) } ?: "--"}G")
        }
    }
}

@Composable
fun GpuTile(s: Snapshot, h: History, st: Settings, modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val g = s.gpu ?: return
    val hot = st.alarmsOn && (g.temp ?: 0f) >= st.gpuAlarm
    Tile(p.gpu, modifier, "GPU", hot) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(g.load, p.gpu) { Big(g.load.n0(), "%", size = 28) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(g.name, color = p.sub, fontSize = 12.sp, maxLines = 1)
                Row { Stat("Core", "${g.clock.n0()} MHz", Modifier.weight(1f)); Stat("Temp", g.temp.temp(st.fahrenheit), Modifier.weight(1f)) }
                Row { Stat("VRAM", "${g.vramUsed.n1()}/${g.vramTotal.n1()} GB", Modifier.weight(1f)); Stat("Power", "${g.power.n0()} W", Modifier.weight(1f)) }
                Row { Stat("Mem clk", "${g.memClock.n0()} MHz", Modifier.weight(1f)); Stat("Fan", "${g.fan.n0()} rpm", Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Histogram(h.gpu, p.gpu, max = 100f)
    }
}

@Composable
fun MemTile(s: Snapshot, h: History, modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val m = s.mem ?: return
    Tile(p.mem, modifier, "MEMORY") {
        Big(m.load.n0(), "%")
        Text("${m.usedGb.n1()} / ${m.totalGb.n1()} GB", color = p.sub, fontSize = 13.sp)
        if ((m.swapTotalGb ?: 0f) > 0f) Text("Swap ${m.swapUsedGb.n1()} / ${m.swapTotalGb.n1()} GB", color = p.sub, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Histogram(h.ram, p.mem, max = 100f)
    }
}

@Composable
fun NetTile(s: Snapshot, h: History, ping: Int?, modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val n = s.net ?: return
    Tile(p.net, modifier, "NETWORK") {
        Row {
            Column(Modifier.weight(1f)) { Text("↓ Download", color = p.sub, fontSize = 11.sp); Text(rate(n.down), color = p.text, fontSize = 18.sp) }
            Column(Modifier.weight(1f)) { Text("↑ Upload", color = p.sub, fontSize = 11.sp); Text(rate(n.up), color = p.text, fontSize = 18.sp) }
            if (ping != null) Stat("Ping", "$ping ms")
        }
        Spacer(Modifier.height(10.dp))
        Histogram(h.down, p.net)
    }
}

@Composable
fun StorageTile(s: Snapshot, st: Settings, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    if (s.disks.isEmpty()) return
    Tile(p.disk, modifier, "STORAGE") {
        s.disks.forEach { d ->
            Text(d.name, color = p.text, fontSize = 13.sp, maxLines = 1)
            BarRow("Used", d.usedPct, p.disk, "${d.usedPct.n0()}%")
            Row(Modifier.padding(bottom = 8.dp)) {
                Stat("Read", rate(d.readBps), Modifier.weight(1f)); Stat("Write", rate(d.writeBps), Modifier.weight(1f))
                Stat("Temp", d.temp.temp(st.fahrenheit))
            }
        }
    }
}

@Composable
fun BatteryTile(s: Snapshot, modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val b = s.battery ?: return
    Tile(p.bat, modifier, "BATTERY") {
        Big("${b.percent}", "%")
        Text(if (b.charging) "Charging" else "On battery", color = p.sub, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row { Stat("Power", "${b.watts.n1()} W", Modifier.weight(1f)); Stat("Health", "${b.health.n0()}%") }
    }
}

/** Portrait bento grid. */
@Composable
fun Dashboard(conn: Conn, s: Snapshot?, h: History, st: Settings, ping: Int?) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatusLine(conn, s, ping)
        if (s == null) { EmptyState(); return@Column }
        CpuTile(s, h, st, Modifier.fillMaxWidth())
        GpuTile(s, h, st, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MemTile(s, h, Modifier.weight(1f))
            if (s.battery != null) BatteryTile(s, Modifier.weight(1f))
        }
        NetTile(s, h, ping, Modifier.fillMaxWidth())
        StorageTile(s, st, Modifier.fillMaxWidth())
        CoresTile(s, st, Modifier.fillMaxWidth())
    }
}

@Composable
fun EmptyState() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
        Text("Open Settings to connect to your PC\nor try demo mode.", color = p.sub, fontSize = 15.sp)
    }
}
