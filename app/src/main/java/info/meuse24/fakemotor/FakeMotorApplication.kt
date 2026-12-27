package info.meuse24.fakemotor

import android.app.Application

/** Hält den Motor im App-Prozess, damit Android Auto ihn auch ohne offenes App-Fenster starten kann. */
class FakeMotorApplication : Application() {
    /** Nur im Haupt-Thread benutzen. */
    val model by lazy { EngineViewModel(this) }
}
