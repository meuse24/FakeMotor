package info.meuse24.fakemotor

import android.os.Bundle
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.activity.compose.BackHandler
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val model get() = (application as FakeMotorApplication).model

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { FakeMotorApp(model) }
    }

    override fun onStart() {
        super.onStart()
        model.enterForeground()
    }

    override fun onStop() {
        super.onStop()
        // Beim Drehen des Handys laufen Motor und Titelsong weiter.
        if (!isChangingConfigurations) model.leaveForeground()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Mit „Zurück“ verlassen. Eine Fahrt aus Android Auto läuft weiter.
        if (isFinishing && !model.belongsToCar) model.stopEngine()
    }
}

internal enum class Screen(@param:StringRes val label: Int) {
    DRIVE(R.string.screen_drive),
    SOUND(R.string.screen_sound),
    WORKSHOP(R.string.screen_workshop),
    SETTINGS(R.string.screen_settings),
    DIAGNOSTICS(R.string.screen_diagnostics),
    INFO(R.string.screen_info),
}

@Composable
private fun FakeMotorApp(model: EngineViewModel) {
    val colors = darkColorScheme(
        primary = Lime, onPrimary = Ink, background = Ink, surface = Ink,
        surfaceContainer = Panel, surfaceVariant = Steel, onSurfaceVariant = Mist,
        secondaryContainer = Steel, onSecondaryContainer = Lime, secondary = Lime,
        primaryContainer = Steel, onPrimaryContainer = Lime, error = Coral,
    )
    MaterialTheme(colorScheme = colors) {
        var screen by rememberSaveable { mutableStateOf(Screen.DRIVE) }
        var splash by rememberSaveable { mutableStateOf(true) }
        LaunchedEffect(model, screen) { model.showDriveScreen(screen == Screen.DRIVE) }
        LaunchedEffect(model) {
            while (true) withFrameNanos { model.refreshStatus() }
        }
        if (splash) {
            SplashScreen { splash = false }
            return@MaterialTheme
        }
        var tour by rememberSaveable {
            mutableStateOf(model.needsCockpitTour() && !model.controls.ignitionOn && !model.belongsToCar)
        }
        val back = { screen = if (screen == Screen.SOUND) Screen.SETTINGS else Screen.DRIVE }
        BackHandler(enabled = screen != Screen.DRIVE, onBack = back)
        Scaffold { padding ->
            val modifier = Modifier.padding(padding)
            when (screen) {
                Screen.DRIVE -> CockpitTour(model, modifier, tour, onClose = {
                    model.finishCockpitTour()
                    tour = false
                }) {
                    DriveScreen(model, Modifier) { screen = it }
                }
                Screen.SETTINGS -> SubPage(screen, modifier, back) {
                    SettingsScreen(model, openSound = { screen = Screen.SOUND }, openTour = {
                        tour = true
                        screen = Screen.DRIVE
                    })
                }
                Screen.WORKSHOP -> SubPage(screen, modifier, back) { WorkshopScreen(model) }
                Screen.SOUND -> SubPage(screen, modifier, back) { SoundScreen(model) }
                Screen.DIAGNOSTICS -> DiagnosticsScreen(model, modifier, back)
                Screen.INFO -> SubPage(screen, modifier, back) { InfoScreen() }
            }
        }
    }
}

@Composable
internal fun SubPage(screen: Screen, modifier: Modifier, back: () -> Unit, content: @Composable () -> Unit) {
    Column(modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Lime)
            }
            Text(stringResource(screen.label), style = MaterialTheme.typography.titleLarge)
        }
        content()
    }
}

@Composable
internal fun ScreenIcon(screen: Screen) {
    val tint = Lime
    if (screen == Screen.WORKSHOP) {
        Icon(Icons.Default.Build, null, tint = tint)
        return
    }
    if (screen == Screen.SETTINGS) {
        Icon(Icons.Default.Settings, null, tint = tint)
        return
    }
    Canvas(Modifier.size(22.dp)) {
        val unit = size.width / 24
        fun line(x: Int, y: Int, endX: Int, endY: Int) =
            drawLine(tint, Offset(x * unit, y * unit), Offset(endX * unit, endY * unit), unit * 2, StrokeCap.Round)
        when (screen) {
            Screen.SOUND -> {
                line(2, 10, 2, 14)
                line(7, 5, 7, 19)
                line(12, 2, 12, 22)
                line(17, 7, 17, 17)
                line(22, 10, 22, 14)
            }
            Screen.DIAGNOSTICS -> {
                line(1, 13, 6, 13)
                line(6, 13, 10, 3)
                line(10, 3, 14, 21)
                line(14, 21, 18, 11)
                line(18, 11, 23, 11)
            }
            Screen.INFO -> {
                drawCircle(tint, unit * 10, style = Stroke(unit * 2))
                line(12, 7, 12, 7)
                line(12, 11, 12, 17)
            }
            Screen.DRIVE, Screen.SETTINGS, Screen.WORKSHOP -> Unit
        }
    }
}
