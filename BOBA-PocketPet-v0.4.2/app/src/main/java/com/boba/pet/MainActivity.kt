package com.boba.pet

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

class MainActivity : ComponentActivity() {
    private var on by mutableStateOf(false)
    private var auto by mutableStateOf(true)
    private var aware by mutableStateOf(false)
    private var allowed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF9C6234))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFFFFF4E3)) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("BOBA", fontSize = 36.sp, color = Color(0xFF5A3420))
                        AndroidView({ BobaView(it).apply { start(); setOnClickListener { react(State.HAPPY) } } },
                            Modifier.size(220.dp, 253.dp))
                        Text(when {
                            !allowed -> "Izinkan BOBA tampil di atas aplikasi lain"
                            on -> "BOBA sedang melayang"
                            else -> "BOBA sedang di rumah"
                        })
                        if (allowed) Switch(checked = on, onCheckedChange = { toggle(it) })
                        if (allowed) Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Pindah posisi otomatis  ")
                            Switch(checked = auto, onCheckedChange = {
                                auto = it
                                getSharedPreferences("boba", MODE_PRIVATE).edit().putBoolean("auto", it).apply()
                            })
                        }
                        if (allowed && !aware) {
                            Text("Opsional: izinkan Akses Penggunaan agar BOBA tahu jenis aplikasi yang terbuka. Hanya nama paket yang dibaca, bukan isinya. Tanpa izin ini, BOBA diam di posisi aman umum.")
                            OutlinedButton(onClick = { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
                                Text("Aktifkan kesadaran layar")
                            }
                        }
                        if (!allowed) Button(onClick = {
                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                        }) { Text("Beri izin") }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        allowed = Settings.canDrawOverlays(this)
        on = PetService.running
        aware = ScreenContext.hasAccess(this)
        auto = getSharedPreferences("boba", MODE_PRIVATE).getBoolean("auto", true)
    }

    // Closing the notification shade does not call onResume
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) on = PetService.running
    }

    private fun toggle(enable: Boolean) {
        val i = Intent(this, PetService::class.java)
        if (enable) startForegroundService(i) else stopService(i)
        on = enable
    }
}
