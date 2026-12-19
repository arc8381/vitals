package dev.vitals.net

import dev.vitals.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.math.sin
import kotlin.random.Random

/** Offline demo: synthetic data so every gauge can be tried without a PC. */
object DemoSource {
    fun stream(): Flow<Snapshot> = flow {
        val t0 = System.currentTimeMillis()
        while (true) {
            val t = (System.currentTimeMillis() - t0) / 1000.0
            fun w(base: Double, amp: Double, per: Double) =
                (base + amp * sin(t / per) + Random.nextDouble(-3.0, 3.0)).coerceIn(0.0, 100.0).toFloat()
            emit(Snapshot(
                t = System.currentTimeMillis(), host = "DEMO-PC", os = "Windows",
                cpu = Cpu("Demo CPU 8C/16T", w(35.0, 30.0, 5.0), 4.2f + Random.nextFloat() * .3f, w(60.0, 12.0, 7.0), w(70.0, 40.0, 6.0), 1.21f,
                    List(16) { Core(w(30.0, 25.0, 3.0 + it), 4200f + Random.nextInt(-200, 300), 55f + Random.nextInt(-3, 9)) }),
                gpu = Gpu("Demo GPU", w(55.0, 40.0, 4.0), w(62.0, 15.0, 9.0), 1850f, 10500f, 6.2f, 12f, w(150.0, 90.0, 5.0), 1400f),
                mem = Mem(w(55.0, 5.0, 20.0), 17.6f, 32f, 1.2f, 8f),
                net = Net((2_000_000 + 1_500_000 * sin(t / 2)).toFloat().coerceAtLeast(0f), (300_000 + 200_000 * sin(t / 3)).toFloat().coerceAtLeast(0f)),
                disks = listOf(Disk("Demo NVMe 1TB", 62f, Random.nextFloat() * 5e6f, Random.nextFloat() * 2e6f, 41f)),
                battery = Battery(78, false, 11.5f, 93f),
                sensors = listOf(Sensor("Demo CPU", "Temperature", "CPU Package", 60.1f), Sensor("Demo Board", "Fan", "Fan #1", 980f),
                    Sensor("Demo Board", "Voltage", "+12V", 12.1f), Sensor("Demo GPU", "Power", "GPU Package", 150f)),
                procs = Procs(listOf(Proc("game", 22.4f, 3100f), Proc("obs64", 8.1f, 900f)), listOf(Proc("chrome", 3.1f, 4200f), Proc("game", 22.4f, 3100f))),
            ))
            delay(500)
        }
    }
}
