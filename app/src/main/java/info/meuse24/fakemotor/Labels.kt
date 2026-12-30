package info.meuse24.fakemotor

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.ThermalState
import info.meuse24.fakemotor.core.DriveState
import info.meuse24.fakemotor.core.DriveStyle
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.Scenario
import kotlin.math.roundToInt

// `:core` kennt keine Sprachen. Hier bekommen seine Begriffe ihren Text aus strings.xml.

internal val ThermalState.label: Int
    get() = when (this) {
        ThermalState.COLD -> R.string.temp_cold
        ThermalState.WARMING -> R.string.temp_warming
        ThermalState.NORMAL -> R.string.temp_normal
        ThermalState.HOT -> R.string.temp_hot
        ThermalState.OVERHEATED -> R.string.temp_overheated
    }

internal val EngineProfile.label: Int
    get() = when (this) {
        EngineProfile.ClassicV8 -> R.string.engine_classic_v8
        EngineProfile.SportV8 -> R.string.engine_sport_v8
        EngineProfile.DieselPickup -> R.string.engine_diesel_pickup
        EngineProfile.RumbleV8 -> R.string.engine_rumble_v8
        EngineProfile.VTwin -> R.string.engine_v_twin
        EngineProfile.Starship -> R.string.engine_starship
        EngineProfile.Tracer9 -> R.string.engine_tracer_9
        else -> error("Kein Name für Motor $id")
    }

/** Bild für Android Auto. */
internal val EngineProfile.icon: Int
    get() = when (this) {
        EngineProfile.ClassicV8 -> R.drawable.engine_classic_v8
        EngineProfile.SportV8 -> R.drawable.engine_sport_v8
        EngineProfile.DieselPickup -> R.drawable.engine_diesel_pickup
        EngineProfile.RumbleV8 -> R.drawable.engine_rumble_v8
        EngineProfile.VTwin -> R.drawable.engine_v_twin
        EngineProfile.Starship -> R.drawable.engine_starship
        EngineProfile.Tracer9 -> R.drawable.engine_tracer_9
        else -> error("Kein Bild für Motor $id")
    }

internal val DriveMode.label: Int
    get() = when (this) {
        DriveMode.DRIVE -> R.string.mode_drive
        DriveMode.REAL -> R.string.mode_real
        DriveMode.MANUAL -> R.string.mode_manual
    }

internal val Scenario.label: Int
    get() = when (this) {
        Scenario.CITY -> R.string.trip_city
        Scenario.FULL_THROTTLE -> R.string.trip_full_throttle
        Scenario.COUNTRY -> R.string.trip_country
        Scenario.HIGHWAY -> R.string.trip_highway
        Scenario.TUNNEL -> R.string.trip_tunnel
    }

internal val DriveStyle.label: Int
    get() = when (this) {
        DriveStyle.COMFORT -> R.string.style_comfort
        DriveStyle.NORMAL -> R.string.style_normal
        DriveStyle.SPORT -> R.string.style_sport
    }

internal val DriveState.label: Int
    get() = when (this) {
        DriveState.IDLE -> R.string.state_idle
        DriveState.ACCELERATING -> R.string.state_accelerating
        DriveState.CRUISING -> R.string.state_cruising
        DriveState.COASTING -> R.string.state_coasting
        DriveState.BRAKING -> R.string.state_braking
    }

@Composable
internal fun AudioStatus.routedLabel(): String {
    if (routedType == null) return "–"
    val choice = OutputChoice.entries.firstOrNull { isRoutedTo(it) }
    return if (choice != null) stringResource(choice.label) else stringResource(R.string.output_other, routedType)
}

/** Seit einigen Sekunden kein GPS-Wert mehr. */
internal fun PhoneStatus.isStale() =
    fix != null && SystemClock.elapsedRealtimeNanos() - fix.timestampNanos > 3_000_000_000L

@Composable
internal fun PhoneStatus.label(): String = when {
    !permitted -> stringResource(R.string.gps_no_permission)
    !gpsOn -> stringResource(R.string.gps_switched_off)
    fix == null -> stringResource(R.string.gps_searching)
    isStale() -> stringResource(R.string.no_reception)
    else -> fix.accuracy?.let { "±${it.roundToInt()} m" } ?: stringResource(R.string.available)
}
