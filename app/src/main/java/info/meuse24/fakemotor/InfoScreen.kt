package info.meuse24.fakemotor

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink

/** Kurzanleitung, Mitwirkende und Technik. */
@Composable
fun InfoScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    ScreenColumn(modifier) {
        M24Logo(Modifier.fillMaxWidth(.7f))
        Title(stringResource(R.string.app_name))
        Note(stringResource(R.string.info_version, version.orEmpty()))
        Paragraph(stringResource(R.string.info_intro))
        Link(stringResource(R.string.info_homepage), stringResource(R.string.homepage_url))

        Section(stringResource(R.string.privacy_title))
        Step(stringResource(R.string.privacy_location_title), stringResource(R.string.privacy_location))
        Step(stringResource(R.string.privacy_weather_title), stringResource(R.string.privacy_weather))
        Step(stringResource(R.string.privacy_obd_title), stringResource(R.string.privacy_obd))
        Step(stringResource(R.string.privacy_drives_title), stringResource(R.string.privacy_drives))
        Step(stringResource(R.string.privacy_share_title), stringResource(R.string.privacy_share))
        Link(stringResource(R.string.info_privacy), "https://github.com/meuse24/FakeMotor/blob/master/PRIVACY.md")

        Section(stringResource(R.string.info_features))
        Step(stringResource(R.string.feature_sound_title), stringResource(R.string.feature_sound))
        Step(stringResource(R.string.feature_real_title), stringResource(R.string.feature_real))
        Step(stringResource(R.string.feature_car_title), stringResource(R.string.feature_car))
        Step(stringResource(R.string.feature_v_twin_title), stringResource(R.string.feature_v_twin))
        Step(stringResource(R.string.feature_tracer_title), stringResource(R.string.feature_tracer))
        Step(stringResource(R.string.feature_starship_title), stringResource(R.string.feature_starship))
        Step(stringResource(R.string.feature_brake_title), stringResource(R.string.feature_brake))
        Step(stringResource(R.string.feature_cold_title), stringResource(R.string.feature_cold))
        Step(stringResource(R.string.feature_heat_title), stringResource(R.string.feature_heat))
        Step(stringResource(R.string.feature_power_title), stringResource(R.string.feature_power))
        Step(stringResource(R.string.feature_tuning_title), stringResource(R.string.feature_tuning))
        Step(stringResource(R.string.feature_polite_title), stringResource(R.string.feature_polite))
        Step(stringResource(R.string.feature_scope_title), stringResource(R.string.feature_scope))
        Step(stringResource(R.string.feature_free_title), stringResource(R.string.feature_free))

        Section(stringResource(R.string.info_sensors))
        Step(stringResource(R.string.sensor_fusion_title), stringResource(R.string.sensor_fusion))
        Step(stringResource(R.string.sensor_gps_title), stringResource(R.string.sensor_gps))
        Step(stringResource(R.string.sensor_acceleration_title), stringResource(R.string.sensor_acceleration))
        Step(stringResource(R.string.sensor_gyroscope_title), stringResource(R.string.sensor_gyroscope))
        Step(stringResource(R.string.sensor_hill_title), stringResource(R.string.sensor_hill))
        Step(stringResource(R.string.sensor_weather_title), stringResource(R.string.sensor_weather))
        Step(stringResource(R.string.sensor_recorder_title), stringResource(R.string.sensor_recorder))

        Section(stringResource(R.string.info_guide))
        Step(stringResource(R.string.guide_start_title), stringResource(R.string.guide_start))
        Step(stringResource(R.string.guide_layout_title), stringResource(R.string.guide_layout))
        Step(stringResource(R.string.guide_engine_title), stringResource(R.string.guide_engine))
        Step(stringResource(R.string.guide_trip_title), stringResource(R.string.guide_trip))
        Step(stringResource(R.string.guide_shift_title), stringResource(R.string.guide_shift))
        Step(stringResource(R.string.guide_neutral_title), stringResource(R.string.guide_neutral))
        Step(stringResource(R.string.sprint_on), stringResource(R.string.guide_sprint))
        Step(stringResource(R.string.guide_records_title), stringResource(R.string.guide_records))
        Step(stringResource(R.string.board), stringResource(R.string.sprint_record_help))
        Step(stringResource(R.string.lights), stringResource(R.string.lights_help))
        Step(stringResource(R.string.guide_real_title), stringResource(R.string.guide_real))
        Step(stringResource(R.string.obd_section), stringResource(R.string.guide_obd))
        Step(stringResource(R.string.guide_temperature_title), stringResource(R.string.guide_temperature))
        Step(stringResource(R.string.guide_road_title), stringResource(R.string.guide_road))
        Step("Android Auto", stringResource(R.string.guide_car))
        Step(stringResource(R.string.guide_record_title), stringResource(R.string.guide_record))
        Step(stringResource(R.string.drives_title), stringResource(R.string.guide_drives))
        Step(stringResource(R.string.guide_sound_title), stringResource(R.string.guide_sound))
        Step(stringResource(R.string.guide_song_title), stringResource(R.string.guide_song))
        Paragraph(stringResource(R.string.info_safety), MaterialTheme.colorScheme.error)

        Section(stringResource(R.string.info_credits_title))
        Paragraph("© 2026 MEUSE24 Günther Meusburger")
        Paragraph(stringResource(R.string.info_credits))
        Link("github.com/meuse24/FakeMotor", "https://github.com/meuse24/FakeMotor")
        Paragraph(stringResource(R.string.info_song_credit))
        Paragraph(stringResource(R.string.info_weather_credit))

        Section(stringResource(R.string.info_technology))
        Value(stringResource(R.string.info_language), "Kotlin")
        Value(stringResource(R.string.info_interface), "Jetpack Compose")
        Value(stringResource(R.string.section_output), "Android AudioTrack")
        Value("Android", stringResource(R.string.info_android))
        Note(stringResource(R.string.info_technology_note))
    }
}

@Composable
private fun Step(title: String, text: String) {
    Text(title, Modifier.fillMaxWidth(), color = Lime, style = MaterialTheme.typography.titleSmall)
    Paragraph(text)
}

@Composable
private fun Paragraph(text: String, color: Color = MaterialTheme.colorScheme.onSurface) =
    Text(text, Modifier.fillMaxWidth(), color = color, style = MaterialTheme.typography.bodyMedium)

/** Öffnet die Adresse im Browser. */
@Composable
private fun Link(label: String, address: String) {
    val style = SpanStyle(color = Lime, textDecoration = TextDecoration.Underline)
    val text = buildAnnotatedString {
        withLink(LinkAnnotation.Url(address, TextLinkStyles(style))) { append(label) }
    }
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Note(text: String) = Paragraph(text, MaterialTheme.colorScheme.onSurfaceVariant)
