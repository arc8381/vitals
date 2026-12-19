package dev.vitals

import kotlinx.serialization.Serializable

@Serializable data class Core(val load: Float? = null, val clock: Float? = null, val temp: Float? = null)
@Serializable data class Cpu(
    val name: String = "", val load: Float? = null, val clock: Float? = null, val temp: Float? = null,
    val power: Float? = null, val voltage: Float? = null, val cores: List<Core> = emptyList(),
)
@Serializable data class Gpu(
    val name: String = "", val load: Float? = null, val temp: Float? = null, val clock: Float? = null,
    val memClock: Float? = null, val vramUsed: Float? = null, val vramTotal: Float? = null,
    val power: Float? = null, val fan: Float? = null,
)
@Serializable data class Mem(
    val load: Float? = null, val usedGb: Float? = null, val totalGb: Float? = null,
    val swapUsedGb: Float? = null, val swapTotalGb: Float? = null,
)
@Serializable data class Net(val down: Float? = null, val up: Float? = null)
@Serializable data class Disk(
    val name: String = "", val usedPct: Float? = null, val readBps: Float? = null,
    val writeBps: Float? = null, val temp: Float? = null,
)
@Serializable data class Battery(
    val percent: Int = 0, val charging: Boolean = false, val watts: Float? = null, val health: Float? = null,
)
@Serializable data class Sensor(val hw: String = "", val type: String = "", val name: String = "", val value: Float = 0f)
@Serializable data class Proc(val name: String = "", val cpu: Float = 0f, val memMb: Float = 0f)
@Serializable data class Procs(val cpu: List<Proc> = emptyList(), val mem: List<Proc> = emptyList())
@Serializable data class Snapshot(
    val v: Int = 1, val t: Long = 0, val host: String = "", val os: String = "",
    val cpu: Cpu? = null, val gpu: Gpu? = null, val mem: Mem? = null, val net: Net? = null,
    val disks: List<Disk> = emptyList(), val battery: Battery? = null,
    val sensors: List<Sensor> = emptyList(), val procs: Procs = Procs(),
)
@Serializable data class DiscoveryReply(val app: String = "", val name: String = "", val os: String = "", val port: Int = 8765)

data class Host(val name: String, val address: String, val port: Int = 8765)

sealed interface Conn {
    data object Idle : Conn
    data class Connecting(val host: String) : Conn
    data class Live(val host: String) : Conn
    data class Failed(val host: String, val reason: String) : Conn
    data object Demo : Conn
}
