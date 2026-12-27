package info.meuse24.fakemotor

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.assertTrue

private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
private val context get() = instrumentation.targetContext
private val audioManager get() = context.getSystemService(AudioManager::class.java)

internal val model get() = (context.applicationContext as FakeMotorApplication).model

internal fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

internal fun await(what: String, condition: () -> Boolean) {
    val end = SystemClock.uptimeMillis() + 8000
    while (!condition()) {
        assertTrue(what, SystemClock.uptimeMillis() < end)
        SystemClock.sleep(50)
    }
}

/** Sonst legte sich die Frage nach einer Berechtigung über die App. */
internal fun grantPermissions() {
    fun grant(name: String) = instrumentation.uiAutomation.grantRuntimePermission(context.packageName, name)
    grant(Manifest.permission.ACCESS_FINE_LOCATION)
    if (Build.VERSION.SDK_INT >= 33) grant(Manifest.permission.POST_NOTIFICATIONS)
}

/** Öffnet die App am Handy; mit [action] so, wie es eine andere App täte. */
internal fun openApp(action: String? = null) {
    val intent = if (action == null) Intent(context, MainActivity::class.java) else Intent(action).setPackage(context.packageName)
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    await("App offen") { activities(Stage.RESUMED).isNotEmpty() }
}

internal fun closeApp() {
    onMain { openActivities().forEach { it.finish() } }
    await("App geschlossen") { openActivities().isEmpty() }
}

internal fun openActivities() = Stage.entries.filter { it != Stage.DESTROYED }.flatMap(::activities).distinct()

private fun activities(stage: Stage): List<Activity> {
    var found = emptyList<Activity>()
    val read = { found = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(stage).toList() }
    if (Looper.myLooper() == Looper.getMainLooper()) read() else onMain(read)
    return found
}

/** Bei ausgeschaltetem Motor kann das nur der Titelsong sein, solange keine andere App Musik spielt. */
internal fun songPlays() =
    audioManager.activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA }

/** Radio am Auto oder eine Musik-App am Handy: beansprucht den Ton. */
internal class OtherSound {
    @Volatile var hasFocus = false
        private set
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setOnAudioFocusChangeListener({ hasFocus = it == AudioManager.AUDIOFOCUS_GAIN }, Handler(Looper.getMainLooper()))
        .build()

    fun take() {
        hasFocus = audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        assertTrue("Ton übernommen", hasFocus)
    }

    fun release() {
        audioManager.abandonAudioFocusRequest(request)
    }
}

/** Zugriff auf Zustände, die sich im Test sonst nicht herstellen lassen, etwa Stunden Pause oder ein Tonfehler. */
internal fun hidden(owner: Any, name: String) = owner.javaClass.getDeclaredField(name).apply { isAccessible = true }

private val audio get() = hidden(model, "audio").get(model)!!

/** Der Motor klingt nach dem Abstellen kurz aus. */
internal fun awaitSilence() = await("Ton aus") { !hidden(audio, "playing").getBoolean(audio) }

internal fun failAudio() {
    hidden(audio, "trackStatus").set(audio, AudioStatus(error = "Test"))
}
