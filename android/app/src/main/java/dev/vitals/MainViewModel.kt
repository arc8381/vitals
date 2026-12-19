package dev.vitals

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.vitals.data.Prefs
import dev.vitals.data.Settings
import dev.vitals.net.DemoSource
import dev.vitals.net.Discovery
import dev.vitals.net.VitalsClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

const val HISTORY = 60

data class History(
    val cpu: List<Float> = emptyList(), val gpu: List<Float> = emptyList(), val ram: List<Float> = emptyList(),
    val down: List<Float> = emptyList(), val up: List<Float> = emptyList(),
    val cpuTemp: List<Float> = emptyList(), val gpuTemp: List<Float> = emptyList(),
)

private fun List<Float>.push(v: Float?) = (this + (v ?: 0f)).takeLast(HISTORY)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val client = VitalsClient()
    private var job: Job? = null

    val settings = prefs.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val snapshot = MutableStateFlow<Snapshot?>(null)
    val history = MutableStateFlow(History())
    val found = MutableStateFlow<List<Host>>(emptyList())
    val scanning = MutableStateFlow(false)
    val conn = MutableStateFlow<Conn>(Conn.Idle)
    val ping = client.pingMs

    init {
        viewModelScope.launch { client.state.collect { if (conn.value != Conn.Demo) conn.value = it } }
        // auto-reconnect to the last host
        viewModelScope.launch {
            val s = prefs.flow.first()
            if (s.lastHost.isNotBlank()) connect(s.lastHost, remember = false)
        }
    }

    private fun collectFrom(f: Flow<Snapshot>) {
        job?.cancel()
        history.value = History()
        job = viewModelScope.launch {
            f.collect { s ->
                snapshot.value = s
                val h = history.value
                history.value = History(
                    h.cpu.push(s.cpu?.load), h.gpu.push(s.gpu?.load), h.ram.push(s.mem?.load),
                    h.down.push(s.net?.down), h.up.push(s.net?.up), h.cpuTemp.push(s.cpu?.temp), h.gpuTemp.push(s.gpu?.temp),
                )
            }
        }
    }

    fun connect(host: String, port: Int = 8765, remember: Boolean = true) {
        val h = host.trim().removePrefix("ws://").substringBefore("/").substringBefore(":")
        if (h.isBlank()) return
        conn.value = Conn.Connecting(h)
        collectFrom(client.stream(h, port))
        if (remember) viewModelScope.launch { prefs.update { it.copy(lastHost = h) } }
    }

    fun startDemo() { conn.value = Conn.Demo; collectFrom(DemoSource.stream()) }

    fun disconnect() {
        job?.cancel(); snapshot.value = null; history.value = History(); conn.value = Conn.Idle
        viewModelScope.launch { prefs.update { it.copy(lastHost = "") } }
    }

    fun scan() {
        if (scanning.value) return
        viewModelScope.launch { scanning.value = true; found.value = Discovery.scan(); scanning.value = false }
    }

    fun update(block: (Settings) -> Settings) { viewModelScope.launch { prefs.update(block) } }
}
