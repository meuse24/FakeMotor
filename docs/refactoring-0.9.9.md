# FakeMotor 0.9.9 · Build 20

Der Branch `refactor/0.9.9` baut auf dem gesicherten Arbeitsstand `34db9b9` auf. Dieser enthält bereits die Korrekturen für Lint und Tests, das neue Feuerwerk und die feste OK-Schaltfläche. Die veröffentlichte 0.9.8 bleibt davon unabhängig.

## Zuständigkeiten

- `FakeMotorApplication.model` erstellt beim ersten Zugriff genau eine Sitzung pro App-Prozess. Smartphone und `CarMediaService` verwenden dieselbe Instanz. Audio und OBD erhalten Zugriff auf dieselben Telefonsensoren. Die Sitzung, OBD und Musik benutzen denselben Coroutine-Scope.
- `EngineViewModel` bleibt die Schnittstelle für Compose und Android Auto. Es koordiniert Zündung, Audio, Sensoren, Hintergrundbetrieb und Temperatur. Seine Lebensdauer ist an den Prozess gebunden. Ein Wechsel der Activity darf den Motor im Auto nicht beenden.
- `sprint/SprintManager` prüft die Zugehörigkeit eines Messwerts zur laufenden Challenge, steuert die Auswahl der Vergleichsfahrt und hält die Referenzzeit bis zum nächsten Lauf stabil. Die Simulation liefert für ein bereits gemeldetes Ziel dasselbe Ergebnisarray. Ein neuer Lauf mit identischer Zeit hat ein neues Array und zählt separat.
- `sprint/SprintStore` behält Dateinamen, Schlüssel und Format von Ranglisten und Bestzeiten bei.
- `settings/SessionSettings` verwaltet die beobachtbaren Einstellungen für Ausgabe, Musik, Aufzeichnung, Temperatur und OBD. Bei Profilwechsel lädt es die gespeicherte Abstimmung. Bei Adapterwechsel verwirft es die vorherige Kalibrierung. `SettingsStore` bleibt für das Speicherformat und Migrationen zuständig.

## Laufzeit

Die Audio- und Simulationsschleifen in `:core` sowie `EngineAudio` sind gegenüber dem Ausgangscommit unverändert. Die neuen Objekte entstehen einmal je Sitzung. Der Statuspfad führt keine zusätzliche Coroutine, Flow-Sammlung oder Kopie des Ergebnisarrays ein. Pedaländerungen lösen keine Speicherung der Einstellungen aus.

### Vergleich im API-35-Emulator

Je Stand drei Instrumentierungsläufe mit vorkompilierten Debug- und Testpaketen (`cmd package compile -f -m speed`). Pro Lauf vier Aufwärmblöcke und neun Messblöcke zu je 1.000 Durchläufen im Hauptthread bei ausgeschaltetem Motor. Gemessen wurde die Thread-CPU-Zeit mit `Debug.threadCpuTimeNanos()`. Die temporäre Messung führte pro Durchlauf diese beiden Aufrufe aus.

```kotlin
model.change { c -> c.copy(brake = 1f - c.brake) }
model.refreshStatus()
```

| Stand | Median der 27 Blockmittel | Kleinster bis größter Blockmittelwert |
| --- | ---: | ---: |
| 34db9b9 | 84,96 µs | 61,04–155,25 µs |
| 970a1b4 | 72,51 µs | 54,68–97,62 µs |

Die Wertebereiche überlappen sich. Der Versuch zeigt keinen erkennbaren Mehraufwand in diesem Pfad. Er erlaubt keine Aussage über Bildrate, Audioverzögerung oder Akkulaufzeit auf dem A53. Beim ersten Vorversuch vor dem Umbau trat ein nativer Absturz im Emulator mit einem JIT-Frame in `Workshop.power` auf. Ursache ungeklärt. Die sechs vorkompilierten Vergleichsläufe waren erfolgreich.

## Testprotokoll

1. Nach der Umstellung auf Konstruktorübergabe liefen der Debug-Build und die Kompilierung der Instrumentierungstests durch.
2. Nach Auslagerung der Sprintlogik bestanden 15 Speichertests und der UI-Test für Start, Ziel, Rangliste, Auswertung und Neustart.
3. Vier neue Tests in `SettingsStoreTest` decken Mehrfachmeldungen desselben Ergebnisses, Referenzzeit und Neustart, Gangwahl und Pedale, Speicherung bei Bedienänderungen sowie OBD-Kalibrierung ab.
4. `:core:test --rerun` bestand mit 140 Tests. Für `:app:testDebugUnitTest` gibt es keine lokalen Testquellen. Die Android-Tests laufen als Instrumentierung direkt auf dem virtuellen Gerät.
5. Debug- und Release-Build erfolgreich. Beide Lint-Berichte melden keine Befunde. Der Compiler weist in `CarMediaService.kt` auf ein überflüssiges `!!` hin. Gradle meldet veraltete Kotlin-Optionen.
6. Erster Gesamtlauf auf M24TabletStore, API 35, während der Build lief. 54 von 55 Tests bestanden. `engineKeepsStreamingWithDisplayOff` erreichte beim Motorstart innerhalb der acht Sekunden den Zustand `playing` zu spät oder gar nicht. Das Zeitlimit blieb unverändert.
7. Wiederholung nach Abschluss des Builds auf demselben Emulator ohne Änderungen am Code oder den Tests. Alle 55 Tests bestanden in 125,8 Sekunden, einschließlich 13 Android-Auto-Diensttests und acht Bedienungstests. Der genaue Grund für das erste Timeout bleibt offen.
8. Die lokale Release-APK bestand die Signaturprüfung mit `apksigner verify`. Für den Update-Test wurde die archivierte signierte Version 0.9.8 im Emulator mit 1080 × 2400 Pixeln und 540 dpi installiert. Der erste Startbefehl nach dem Auflösungswechsel scheiterte mit einem ADB-Kommunikationsfehler. Beim erneuten Start ließ sich die Einführung überspringen und der manuelle Modus wählen. Nach Installation von 0.9.9 mit `adb install -r` bestätigte der Paketmanager die neue Version. Der Kaltstart führte direkt ins Cockpit mit weiterhin aktiver Handschaltung. Nach dem Motorstart und der Drehung ins Querformat zeigte das Cockpit 800 U/min im Leerlauf.

## Offene Praxisprüfung

Die Tests liefen im Emulator. Vor einer Freigabe am A53 unter realer Audiolast prüfen, insbesondere Motorstart, Display aus und wieder an, laufender Sprint und Wechsel zwischen Hoch- und Querformat. Android Auto mit echter Head Unit, Audiofokus, Wiederverbindung und OBD-Daten vom Fahrzeug bleiben separat zu prüfen.
