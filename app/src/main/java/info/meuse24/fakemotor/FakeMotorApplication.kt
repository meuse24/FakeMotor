package info.meuse24.fakemotor

import info.meuse24.fakemotor.sprint.SprintStore
import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.MainScope

/** Hält den Motor im App-Prozess, damit Android Auto ihn auch ohne offenes App-Fenster starten kann. */
class FakeMotorApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch { RecordingFiles(this@FakeMotorApplication).cleanExports() }
    }

    /** Nur im Haupt-Thread benutzen. */
    val model by lazy {
        val scope = MainScope()
        val phone = PhoneSensors(this)
        EngineViewModel(
            application = this,
            scope = scope,
            phone = phone,
            audio = EngineAudio(this, phone.inbox),
            store = SettingsStore(this),
            sprints = SprintStore(this),
            song = ThemeSong(this, scope),
            obd = ObdConnection(this, phone, scope),
        )
    }
}
