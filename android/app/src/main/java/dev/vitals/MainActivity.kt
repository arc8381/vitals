package dev.vitals

import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vitals.ui.*

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            val st by vm.settings.collectAsStateWithLifecycle()
            val conn by vm.conn.collectAsStateWithLifecycle()
            val snap by vm.snapshot.collectAsStateWithLifecycle()
            val hist by vm.history.collectAsStateWithLifecycle()
            val ping by vm.ping.collectAsStateWithLifecycle()
            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val active = conn is Conn.Live || conn is Conn.Demo
            val osd = landscape && active

            SideEffect {
                if (st.keepAwake && active) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val c = WindowInsetsControllerCompat(window, window.decorView)
                if (osd) { c.hide(WindowInsetsCompat.Type.systemBars()); c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
                else c.show(WindowInsetsCompat.Type.systemBars())
            }

            VitalsTheme(st.theme) {
                val p = LocalPalette.current
                SideEffect { WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !p.dark }
                Box(Modifier.fillMaxSize().background(p.bg)) {
                    if (osd) Osd(conn, snap, hist, st, ping)
                    else Main(conn, snap, hist, st, ping)
                }
            }
        }
    }

    @Composable
    private fun Main(conn: Conn, snap: Snapshot?, hist: History, st: dev.vitals.data.Settings, ping: Int?) {
        val p = LocalPalette.current
        var tab by remember { mutableIntStateOf(0) }
        Scaffold(
            containerColor = p.bg,
            bottomBar = {
                NavigationBar(containerColor = p.surface) {
                    listOf("Dashboard" to Icons.Rounded.Dashboard, "Sensors" to Icons.Rounded.Thermostat,
                        "Processes" to Icons.Rounded.Apps, "Settings" to Icons.Rounded.Settings).forEachIndexed { i, (l, ic) ->
                        NavigationBarItem(tab == i, { tab = i }, { Icon(ic, l) }, label = { Text(l) })
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad).statusBarsPadding()) {
                when (tab) {
                    0 -> Dashboard(conn, snap, hist, st, ping)
                    1 -> SensorsScreen(snap, st)
                    2 -> ProcessesScreen(snap)
                    else -> SettingsScreen(vm, st, conn)
                }
            }
        }
    }
}
