package rw.diamondhouse

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import rw.diamondhouse.data.NudgeWorker
import rw.diamondhouse.ui.DiamondHouseApp
import rw.diamondhouse.ui.theme.DiamondHouseTheme

class MainActivity : ComponentActivity() {
    /** The page a tapped notification asks for, until the app has opened it. */
    private val opened = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always light, so it needs dark bar icons even when the phone is in dark mode.
        val light = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = light, navigationBarStyle = light)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) opened.value = intent?.getStringExtra(NudgeWorker.OPEN)
        // Android 13 and up asks once before the app may show notifications.
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        setContent { DiamondHouseTheme { DiamondHouseApp(opened = opened.value, onOpened = { opened.value = null }) } }
    }

    public override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(NudgeWorker.OPEN)?.let { opened.value = it }
    }
}
