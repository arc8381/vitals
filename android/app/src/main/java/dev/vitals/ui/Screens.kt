package dev.vitals.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vitals.*
import dev.vitals.data.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorsScreen(s: Snapshot?, st: Settings) {
    val p = LocalPalette.current
    val filters = listOf("All", "Temperature", "Fan", "Voltage", "Power", "Load", "Clock")
    var sel by remember { mutableStateOf("All") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        LazyRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters) { f ->
                FilterChip(sel == f, { sel = f }, { Text(when (f) { "Temperature" -> "Temps"; "Voltage" -> "Volts"; else -> f }) })
            }
        }
        val list = s?.sensors.orEmpty().filter { sel == "All" || it.type == sel }.groupBy { it.hw }
        if (list.isEmpty()) { Text("No sensors", color = p.sub, modifier = Modifier.padding(24.dp)); return }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
            list.forEach { (hw, sensors) ->
                item { Text(hw, color = p.cpu, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) }
                items(sensors) { x ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(x.name, color = p.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(sensorValue(x, st.fahrenheit), color = p.sub, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

private fun sensorValue(x: Sensor, f: Boolean) = when (x.type) {
    "Temperature" -> x.value.temp(f)
    "Fan" -> "${x.value.n0()} rpm"
    "Voltage" -> "${x.value.n1()} V"
    "Power" -> "${x.value.n1()} W"
    "Load", "Level", "Control" -> "${x.value.n1()} %"
    "Clock" -> "${x.value.n0()} MHz"
    "Throughput" -> rate(x.value)
    "Data" -> "${x.value.n1()} GB"
    "SmallData" -> "${x.value.n0()} MB"
    else -> x.value.n1()
}

@Composable
fun ProcessesScreen(s: Snapshot?) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (s == null) { EmptyState(); return@Column }
        Tile(p.cpu, Modifier.fillMaxWidth(), "TOP CPU") {
            s.procs.cpu.forEach { ProcRow(it.name, "${it.cpu.n1()}%", "${it.memMb.n0()} MB") }
        }
        Tile(p.mem, Modifier.fillMaxWidth(), "TOP MEMORY") {
            s.procs.mem.forEach { ProcRow(it.name, "${it.memMb.n0()} MB", "${it.cpu.n1()}% CPU") }
        }
    }
}

@Composable private fun ProcRow(name: String, a: String, b: String) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = p.text, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Column(horizontalAlignment = Alignment.End) { Text(a, color = p.text, fontSize = 15.sp); Text(b, color = p.sub, fontSize = 11.sp) }
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel, st: Settings, conn: Conn) {
    val p = LocalPalette.current
    val found by vm.found.collectAsState()
    val scanning by vm.scanning.collectAsState()
    var host by remember { mutableStateOf(st.lastHost) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(p.cpu, Modifier.fillMaxWidth(), "CONNECTION") {
            OutlinedTextField(host, { host = it }, label = { Text("PC address (192.168.x.x)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ vm.connect(host) }) { Text("Connect") }
                OutlinedButton({ vm.scan() }, enabled = !scanning) { Text(if (scanning) "Scanning…" else "Scan LAN") }
                if (conn != Conn.Idle) TextButton({ vm.disconnect() }) { Text("Disconnect") }
            }
            found.forEach { h ->
                Text("${h.name}  ·  ${h.address}", color = p.text, modifier = Modifier.fillMaxWidth().clickable { host = h.address; vm.connect(h.address, h.port) }.padding(vertical = 10.dp))
            }
            TextButton({ vm.startDemo() }) { Text("Try demo mode") }
        }
        Tile(p.gpu, Modifier.fillMaxWidth(), "DISPLAY") {
            SwitchRow("Fahrenheit", st.fahrenheit) { v -> vm.update { it.copy(fahrenheit = v) } }
            SwitchRow("Keep screen on", st.keepAwake) { v -> vm.update { it.copy(keepAwake = v) } }
            Text("Theme", color = p.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("System", "Light", "Dark").forEachIndexed { i, l -> FilterChip(st.theme == i, { vm.update { it.copy(theme = i) } }, { Text(l) }) }
            }
        }
        Tile(p.alarm, Modifier.fillMaxWidth(), "THERMAL ALARMS") {
            SwitchRow("Pulse tile when too hot", st.alarmsOn) { v -> vm.update { it.copy(alarmsOn = v) } }
            Text("CPU limit: ${st.cpuAlarm}°C", color = p.text, fontSize = 13.sp)
            Slider(st.cpuAlarm.toFloat(), { v -> vm.update { it.copy(cpuAlarm = v.toInt()) } }, valueRange = 50f..105f)
            Text("GPU limit: ${st.gpuAlarm}°C", color = p.text, fontSize = 13.sp)
            Slider(st.gpuAlarm.toFloat(), { v -> vm.update { it.copy(gpuAlarm = v.toInt()) } }, valueRange = 50f..105f)
        }
        Text("Vitals 0.1 · MIT · data stays on your LAN", color = p.sub, fontSize = 12.sp)
    }
}

@Composable private fun SwitchRow(label: String, on: Boolean, change: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.text, modifier = Modifier.weight(1f)); Switch(on, change)
    }
}
