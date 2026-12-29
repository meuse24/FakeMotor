package info.meuse24.fakemotor

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Hält den Motor im App-Prozess, damit Android Auto ihn auch ohne offenes App-Fenster starten kann. */
class FakeMotorApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch { RecordingFiles(this@FakeMotorApplication).cleanExports() }
    }

    /** Nur im Haupt-Thread benutzen. */
    val model by lazy { EngineViewModel(this) }
}
