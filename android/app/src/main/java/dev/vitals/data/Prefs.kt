package dev.vitals.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("vitals")

data class Settings(
    val lastHost: String = "", val fahrenheit: Boolean = false,
    val cpuAlarm: Int = 85, val gpuAlarm: Int = 85, val alarmsOn: Boolean = false,
    val theme: Int = 0, // 0 system, 1 light, 2 dark
    val keepAwake: Boolean = true,
)

class Prefs(private val ctx: Context) {
    private object K {
        val host = stringPreferencesKey("host"); val f = booleanPreferencesKey("f")
        val cpuA = intPreferencesKey("cpuA"); val gpuA = intPreferencesKey("gpuA"); val alarms = booleanPreferencesKey("alarms")
        val theme = intPreferencesKey("theme"); val awake = booleanPreferencesKey("awake")
    }
    val flow: Flow<Settings> = ctx.store.data.map {
        Settings(it[K.host] ?: "", it[K.f] ?: false, it[K.cpuA] ?: 85, it[K.gpuA] ?: 85, it[K.alarms] ?: false, it[K.theme] ?: 0, it[K.awake] ?: true)
    }
    suspend fun update(block: (Settings) -> Settings) {
        ctx.store.edit { p ->
            val cur = Settings(p[K.host] ?: "", p[K.f] ?: false, p[K.cpuA] ?: 85, p[K.gpuA] ?: 85, p[K.alarms] ?: false, p[K.theme] ?: 0, p[K.awake] ?: true)
            val n = block(cur)
            p[K.host] = n.lastHost; p[K.f] = n.fahrenheit; p[K.cpuA] = n.cpuAlarm; p[K.gpuA] = n.gpuAlarm
            p[K.alarms] = n.alarmsOn; p[K.theme] = n.theme; p[K.awake] = n.keepAwake
        }
    }
}
