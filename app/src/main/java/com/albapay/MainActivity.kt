package com.albapay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.albapay.data.AlbaStore
import com.albapay.ui.CalendarScreen
import com.albapay.ui.HomeScreen
import com.albapay.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val store = remember { AlbaStore.get(applicationContext) }
            AlbaPayApp(store)
        }
    }
}

private val AlbaColors = darkColorScheme(
    primary = Color(0xFF3DE0A0),
    onPrimary = Color(0xFF0A2E1F),
    primaryContainer = Color(0xFF16362A),
    onPrimaryContainer = Color(0xFFA5EFD0),
    secondary = Color(0xFF9AB8AA),
    onSecondary = Color(0xFF10201A),
    secondaryContainer = Color(0xFF25302B),
    onSecondaryContainer = Color(0xFFC4D6CC),
    background = Color(0xFF131619),
    onBackground = Color(0xFFF3F6F4),
    surface = Color(0xFF131619),
    onSurface = Color(0xFFF3F6F4),
    surfaceVariant = Color(0xFF1E2328),
    onSurfaceVariant = Color(0xFF8B959B),
    surfaceContainer = Color(0xFF1A1E22),
    surfaceContainerLow = Color(0xFF1E2328),
    surfaceContainerLowest = Color(0xFF16191C),
    surfaceContainerHigh = Color(0xFF242A2F),
    surfaceContainerHighest = Color(0xFF2A3137),
    outline = Color(0xFF3A4148),
    outlineVariant = Color(0xFF2A3036),
    error = Color(0xFFFF7B72),
    onError = Color(0xFF3B0D0A)
)

@Composable
fun AlbaPayApp(store: AlbaStore) {
    MaterialTheme(colorScheme = AlbaColors) {
        var tab by rememberSaveable { mutableIntStateOf(0) }
        Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text("홈") }
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                        label = { Text("달력") }
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text("설정") }
                    )
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (tab) {
                    0 -> HomeScreen(store)
                    1 -> CalendarScreen(store)
                    else -> SettingsScreen(store)
                }
            }
        }
    }
}
