package rw.diamondhouse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import rw.diamondhouse.ui.DiamondHouseApp
import rw.diamondhouse.ui.theme.DiamondHouseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { DiamondHouseTheme { DiamondHouseApp() } }
    }
}
