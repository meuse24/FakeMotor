# OBD2 in M24 FakeMotor

Technische Dokumentation für **0.9.8** (Build 19) · Stand 01.01.2027

**Der Adapter ist optional.** Im Modus Live liefert er Fahrzeugtempo und Fahrpedalstellung. GPS und Bewegungssensoren des Handys laufen parallel. Die App entscheidet für jeden Wert einzeln, welche Quelle sie verwendet. Das Drehmoment des Elroq wird nur bei einer Fahrtaufzeichnung zusätzlich abgefragt. Es beeinflusst weder die Motorlast noch die Gangwahl.

[Einrichtung und Testfahrt](../README.de.md#obd2-livedaten-beta) · [Datenfluss](#datenfluss) · [Abfragen](#abfragen) · [Rückfall aufs Handy](#rückfall-aufs-handy) · [Fehlersuche](#fehlersuche) · [Tests und Erweiterungen](#tests-und-erweiterungen)

## Adapter auswählen

| Verbindung | Vor dem Test | Wenn der Adapter fehlt |
|---|---|---|
| Bluetooth Classic | In den Android-Bluetooth-Einstellungen koppeln. | Kopplung prüfen und andere OBD-Apps schließen. |
| Bluetooth Low Energy (BLE) | In FakeMotor unter **Setup → OBD2-Livedaten → Adapter testen und übernehmen** suchen. | Ab Android 12 „Geräte in der Nähe“ prüfen. Bis Android 11 benötigt die BLE-Suche die Standortfreigabe. |

Ein Adapter kann zweimal auftauchen. Beim getesteten Vgate iCar Pro 2S steht **Android-Vlink** für Classic und **IOS-Vlink** für BLE. Beide Einträge lassen sich unter Android verwenden. Die Namen können bei anderen Modellen abweichen.

Teste im Stand bei ausgeschaltetem virtuellem Motor. Lass das Fahrpedal los. Ein gültiger Messwert von null ist im Stand normal. Ob der Adapter antwortet, erkennst du am Testbericht und später am steigenden OBD2-Zähler in Live.

## Datenfluss

```mermaid
flowchart TD
    UI["Setup · Profil und Kalibrierung"] --> VM["EngineViewModel"]
    VM --> BT["ObdConnection · Classic / BLE"]
    VM --> Phone["PhoneSensors · GPS und Bewegung"]
    BT <--> ELM["ELM327 · Fahrzeug"]
    BT --> Session["ObdSession · Tempo und Pedal"]
    Session --> Inbox["SensorInbox · Auswahl je Wert"]
    Phone --> Inbox
    Inbox --> Motion["MotionEstimator"]
    Motion --> State["DriveStateMachine"]
    State --> Gear["Drivetrain · Gang, Drehzahl, Last"]
    Motion --> Gear
    Gear --> Sound["Motorklang"]
    BT --> Capture["ObdCapture · nur bei Aufnahme"]
    Capture --> CSV["DriveRecording · CSV"]
    Phone --> CSV
    CSV --> Analysis["DriveAnalysis · lokale Auswertung"]
    CSV --> Export["DriveExport · ZIP"]
```

Drei Abläufe teilen sich denselben Adapter. Der **Standtest** prüft die verfügbaren Abfragen. Der **Pedalabgleich** bestimmt den oberen Messwert. **Live** liest die gewählten Signale fortlaufend. Ein Mutex in [ObdConnection.kt](../app/src/main/java/info/meuse24/fakemotor/ObdConnection.kt) verhindert, dass sich Befehle verschiedener Abläufe auf dem Socket überholen.

| Aufgabe | Einstieg im Quellcode |
|---|---|
| Profil, Bluetooth-Auswahl, Test und Übernahme | [ObdSettings.kt](../app/src/main/java/info/meuse24/fakemotor/ObdSettings.kt), [SettingsStore.kt](../app/src/main/java/info/meuse24/fakemotor/SettingsStore.kt) |
| Start, Stopp und Hintergrundbetrieb | [EngineViewModel.updatePhone](../app/src/main/java/info/meuse24/fakemotor/EngineViewModel.kt), [DriveService.kt](../app/src/main/java/info/meuse24/fakemotor/DriveService.kt) |
| Befehle, Dekodierung, Kalibrierung und Abfragerunden | [Obd.kt](../core/src/main/kotlin/info/meuse24/fakemotor/core/Obd.kt) |
| Identifikation und zusätzliche MEB-Signale | [ObdVehicle.kt](../core/src/main/kotlin/info/meuse24/fakemotor/core/ObdVehicle.kt), [MebSignal.kt](../core/src/main/kotlin/info/meuse24/fakemotor/core/MebSignal.kt) |
| Testauswertung und Textbericht | [ObdDiagnosis.kt](../core/src/main/kotlin/info/meuse24/fakemotor/core/ObdDiagnosis.kt), [ObdReport.kt](../app/src/main/java/info/meuse24/fakemotor/ObdReport.kt) |

### Start und Verbindung

1. `EngineViewModel.updatePhone()` aktiviert OBD, wenn Live läuft, der virtuelle Motor eingeschaltet ist, die genaue Standortfreigabe vorliegt und OBD mit einer Adapteradresse aktiviert ist. Die Standortfreigabe benötigt die App für die parallele Handyberechnung. Der Standtest ist davon unabhängig.
2. Android stellt bereits gekoppelte Classic- und Dual-Mode-Geräte zur Auswahl. Ab Android 12 prüft die App `BLUETOOTH_CONNECT`. Der Transport verwendet RFCOMM mit dem Serial Port Profile (SPP), UUID `00001101-0000-1000-8000-00805f9b34fb`. Für BLE gibt es eine eigene Suche im selben Dialog.
3. Bei Classic verwenden Standtest und Abgleich zunächst gesichertes RFCOMM. Beide versuchen zweimal eine gesicherte und zuletzt eine ungesicherte RFCOMM-Verbindung. Live merkt sich die erfolgreiche Variante und wechselt bei jedem dritten Fehlversuch zur anderen. Nach einem Verbindungsfehler leert die App die OBD-Werte und wartet acht Sekunden vor dem Neuaufbau.
4. Ein- und Ausgabe laufen auf `Dispatchers.IO`. Ein Wächter prüft alle 250 ms die Frist und schließt bei Überschreitung oder Abbruch den Socket. Die Fristen betragen 15 s für den Verbindungsaufbau, 30 s bei der automatischen Standardsuche und sonst 10 s pro Befehl. Die Gültigkeit eines Messwerts endet wesentlich früher.

### Bluetooth Low Energy

[BlePicker](../app/src/main/java/info/meuse24/fakemotor/BlePicker.kt) sucht nur bei Einrichtung oder Adapterwechsel, höchstens zwölf Sekunden im Vordergrund. Ab Android 12 nutzt die App `BLUETOOTH_SCAN` mit `neverForLocation` und `BLUETOOTH_CONNECT`. Bis Android 11 erfordert der manuell gestartete Scan die Standortfreigabe. Die App verbindet sich nur mit dem ausgewählten Gerät. Die gespeicherte Adresse und `obdBle` bestimmen den Verbindungsweg für Live, Wiederverbindung, Abgleich und erneuten Test. Ohne den neuen Schlüssel bleibt Classic aktiv.

[Adapterauswahl](../core/src/main/kotlin/info/meuse24/fakemotor/core/ObdAdapters.kt) zeigt erkannte OBD-Namen sowie gespeicherte oder erfolgreich getestete Geräte zuerst. **Weitere Geräte anzeigen** öffnet die übrigen Treffer. Die letzten beiden Bytes der Adresse helfen, gleichnamige Geräte zu unterscheiden. Ein Name allein beweist weder das genaue Modell noch die Kompatibilität.

Die App merkt sich höchstens zwölf erfolgreiche Verbindungen getrennt nach Bluetooth-Adresse und Transport. Die aktive Auswahl älterer Builds mit gespeicherten Abfragen gilt als getestet, ohne eine Zeit zu erfinden. Die gespeicherte Verbindung bleibt an erster Stelle, danach folgen BLE und Classic. Bei der Ersteinrichtung steht BLE vorn. Liegen für dasselbe Profil mindestens zwei Messungen mit beiden nutzbaren Signalen vor, markiert die App die kürzeste geschätzte Live-Runde. Messungen ändern die gespeicherte Verbindung nicht automatisch.

[BleObd](../app/src/main/java/info/meuse24/fakemotor/BleObd.kt) verbindet per GATT und prüft nach der Diensterkennung die Eigenschaften der Kanäle. [BleElm](../core/src/main/kotlin/info/meuse24/fakemotor/core/BleElm.kt) kennt FFF0, FFE0, 18F0, FF00 und Nordic UART. Die App aktiviert Benachrichtigungen oder Indikationen über den CCCD und wartet je Befehl auf Schreibbestätigung und ELM-Prompt. Der Bericht enthält den Transport und die gewählten GATT-Kennungen. Die Unterstützung konkreter BLE-Adapter muss am Fahrzeug geprüft werden.

Bei einem Abbruch oder einer Zeitüberschreitung wird der GATT-Client geschlossen. Live fällt auf das Handy zurück. Bei wechselnder BLE-Adresse kann eine erneute Auswahl nötig sein. Die App behält den letzten Bericht bis zum nächsten Testbericht, Zurücksetzen oder Prozessende im Speicher.

### ELM327 und CAN

Die App sendet ASCII mit Wagenrücklauf, ignoriert Nullbytes und liest bis zum Prompt `>`. Nach 1.024 Zeichen ohne Prompt bricht sie ab. Fahrzeugbefehle sind feste Leseabfragen. AT-Befehle konfigurieren den Adapter. FakeMotor codiert keine Fahrzeugsteuergeräte und löscht keine Fehler.

| Schritt | Befehle und Verhalten |
|---|---|
| Initialisierung | `ATZ`, dann `ATE0`, `ATL0`, `ATH0`, `ATS0` für Antworten ohne Echo, Zeilenvorschub, Header und Leerzeichen |
| Antwortzeit | `ATAT1` und `ATST96` versuchen adaptive Wartezeit mit maximal 600 ms. Der Adapter darf beide Einstellungen ablehnen. |
| Protokoll | Standardprofil mit `ATSP0`. Bei festen CAN-Adressen nutzt die App `ATTP7` für 29 Bit und `ATTP6` für 11 Bit. Lehnt der Adapter `ATTP` ab, folgt `ATSP`. |
| Adressierung | `ATCP` setzt bei 29 Bit das erste Adressbyte, `ATSH` die übrige Sendeadresse. `ATCRA` filtert die Antwortadresse. Der Adapter behält die aktuelle Konfiguration bis zum Wechsel. |
| Kurze Antworten | Bei festem Empfangsfilter hängt die App eine `1` als erwartete Antwortzahl an. Auf ein einzelnes `?` wiederholt sie die Abfrage ohne Zusatz und lässt ihn für diese Adapterinstanz weg. |
| Mehrteilige Antworten | Für Identifikation am Antrieb und Batteriestrom versucht die App `ATFCSH<Adresse>`, `ATFCSD300000` und `ATFCSM1`. Nach der Antwort stellt `ATFCSM0` die Automatik wieder her. Fehlt die Unterstützung, versucht sie die Abfrage mit der vorhandenen Adapterkonfiguration. |

## Abfragen

Alle Befehle und CAN-Adressen in den Tabellen sind hexadezimal. Die optionale Antwortzahl ist in den Tabellen weggelassen.

| Profil und Signal | Anfrage | Senden → Empfangen | Verarbeitung |
|---|---|---|---|
| OBD2 · Tempo | `010D` | automatisch | `410D` und ein Byte in km/h |
| OBD2 · relatives Pedal | `015A` | automatisch | `415A` und ein Byte, bevorzugt |
| OBD2 · absolutes Pedal | `0149` | automatisch | `4149` und ein Byte, mit Nullpunkt |
| MEB · Tempo | `22F40D` | `17FC007B` → `17FE007B` | `62F40D` und ein Byte in km/h |
| MEB · absolutes Pedal | `22F449` | `746` → `7B0` | `62F449` und ein Byte, mit Nullpunkt |

**Beispiel einer Elroq-Runde.** Die App sendet `22F40D1`. Die Antwort `62F40D32` ergibt 0x32 = 50 km/h. Der Kern übergibt sofort 50 / 3,6 ≈ 13,89 m/s an die Bewegungsschätzung. Nach dem Wechsel auf die 11-Bit-Adresse sendet sie `22F4491`. Die Antwort `62F44977` ergibt den Rohwert 119. Bei den Beispielgrenzen 37 und 201 entspricht das genau 50 % Pedalweg.

Der Decoder prüft Präfix, Länge und Hexadezimalzeichen. Beim Tempo gilt `FF` als ungültig. Ein gültiger Nullwert im Stand zählt als erfolgreiche Antwort. Die Zuordnung zu einem realen Signal lässt sich erst durch Vergleich mit der Fahrzeugbewegung beurteilen.

### Fahrzeugerkennung und erweiterter Standtest

Der Test liest zuerst Adapterkennung und Bordspannung. Das Standardprofil versucht die Fahrzeug-Identifizierungsnummer (FIN) über `0902`. Das MEB-Profil versucht `22F802`, danach gegebenenfalls `22F190` am Antriebssteuergerät. Systemname, Teilenummer und Softwarestand kommen aus `22F197`, `22F187` und `22F189`. Eine fehlende oder unvollständige Identifikation lässt den Sensortest weiterlaufen, solange die Verbindung besteht.

Die App wertet die FIN lokal aus und lässt die Identifikationsantworten aus der Befehlsmitschrift weg. Bei `TMB`, `WVW`, `WVG`, `1V2`, `WAU`, `WA1` und `VSS` deutet sie die Stellen 7–8 als Typcode und Stelle 10 als Modelljahr. Die Kombination aus `N` an Stelle 4, Typ `NY` und Modelljahr ab 2025 ergibt „vermutlich Elroq“. Auch die Hinweise auf Enyaq, ID.3, ID.4/ID.5, Born und Q4 e-tron sind Schätzungen. Entscheidend für die automatische Übernahme sind die Messwerte.

| Zusätzlicher Messwert | Anfrage | Senden → Empfangen | Verwendung in 0.9.8 |
|---|---|---|---|
| Drehmoment hinten | `22033B` | `17FC0076` → `17FE0076` | Standtest und MEB-Fahrtaufzeichnung |
| Motordrehzahl | `223DF8` | `17FC0076` → `17FE0076` | Standtest |
| Lenkwinkel | `220346` | `17FC0076` → `17FE0076` | Standtest |
| Hochvoltspannung | `221E3B` | `17FC007B` → `17FE007B` | Standtest |
| Hochvoltstrom | `221E3D` | `17FC007B` → `17FE007B` | Standtest, Rohdaten ohne Stromumrechnung |

Die angezeigte Bordspannung aus `ATRV` stammt vom Adapter. Die Hochvoltspannung aus `221E3B` ist eine separate Fahrzeugabfrage.

Ein Häkchen im erweiterten Test bestätigt eine formal passende Antwort. Beim Strom akzeptiert der Decoder vier oder fünf Nutzbytes. Bei einer mehrteiligen Antwort prüft `isoPayload()` die Gesamtlänge und die Reihenfolge der nummerierten Zeilen. Die beobachtete Antwort `008 | 0:621E3D000247` enthält erst sechs der acht angekündigten Bytes. Die Bedeutung des zusätzlichen Nutzbytes ist offen.

### Auswahl und Pedalabgleich

`Obd.testRequests()` legt die Abfragen eines neuen Tests fest. `Obd.candidates()` enthält zusätzlich ältere Adressvarianten, damit gespeicherte Auswahlen lesbar bleiben. `Obd.select()` wählt pro Sensor die erste funktionierende Variante in Profilreihenfolge. Ohne gespeicherte Auswahl startet das MEB-Profil nur mit Tempo. Das absolute Pedal benötigt zuerst den übernommenen Nullpunkt.

Der Test versucht jede Hauptabfrage bis zu dreimal. Bei `UNABLE` endet die Wiederholung dieser Abfrage sofort. Auf eine ungezählte Aufwärmrunde folgt ein Messlauf von etwa zehn Sekunden ohne Live-Pause. Die Zeit einer Abfrage enthält notwendige Adresswechsel. Der Bericht schätzt die Live-Rundendauer aus der Summe der Mittelwerte plus 75 ms. Erst danach folgen die optionalen Zusatzabfragen. Der Messlauf bildet deshalb eine Fahrt mit aktiver Aufnahme nur näherungsweise ab.

**Adapter testen und übernehmen** startet direkt aus dem Setup. Ab Android 12 fragt die App bei Bedarf nach der Bluetooth-Freigabe. Die Standortfreigabe für Live wird separat angeboten. Im Modus **Auto** prüft die App zuerst MEB. Fehlt mindestens ein brauchbares Signal, setzt sie den Adapter mit `ATZ` zurück und prüft auf derselben Bluetooth-Verbindung Standard-OBD2. Manuell ist jedes Profil einzeln testbar. Die Zusatzabfragen sind standardmäßig aus.

[ObdTrial](../core/src/main/kotlin/info/meuse24/fakemotor/core/ObdTrial.kt) bewertet nur im Stand gemessene Signale. Lass das Pedal während des gesamten Tests los.

- Tempo muss 0 km/h betragen. Beim relativen Pedal sind höchstens 5 %, beim absoluten Pedal höchstens 30 % zulässig. Anfangswert und Messreihe dürfen zusammen höchstens fünf Rohwertstufen auseinanderliegen.
- Je Signal sind mindestens drei gültige Messungen und 90 % gültige Antworten nötig. Die geschätzte Live-Runde darf höchstens 900 ms dauern. Unter 150 ms gilt sie als ausgezeichnet, unter 350 ms als sehr gut, unter 600 ms als gut und bis 900 ms als eingeschränkt.
- Das Profil mit mehr brauchbaren Signalen gewinnt, bei Gleichstand die kürzere Runde. Es werden keine Profile gemischt. Der Test prüft die Signaländerung während einer Fahrt nicht.
- Ohne verwertbare Werte oder bei Abbruch oder Fehler bleiben die bisherigen Einstellungen erhalten. Sonst aktiviert die App den Adapter und ersetzt die Auswahl, auch bei nur einem nutzbaren Signal.

Beim absoluten Pedal gilt der erste Rohwert als Nullpunkt, beim relativen 0. Die App speichert keine FIN zum Wiedererkennen. Nach einem Fahrzeugwechsel erneut testen. Jeder erfolgreiche Test setzt den Vollgaswert auf 255 zurück. Beim optionalen Abgleich gilt der zweithöchste Wert aus zehn Sekunden als obere Grenze. Mindestens 60 Rohwertstufen müssen zwischen Nullpunkt und oberer Grenze liegen.

```text
Pedalanteil = begrenze((Rohwert − Nullpunkt) / (Obergrenze − Nullpunkt), 0, 1)
```

[SettingsStore](../app/src/main/java/info/meuse24/fakemotor/SettingsStore.kt) speichert Adapteradresse, Profil, Aktivierung, Abfrageschlüssel sowie `obdZero` und `obdFull` lokal. Beim Wechsel der Adapteradresse oder des Profils verwirft `changeObd()` Auswahl und Abgleich. Bei erfolgreichem Test speichert `applyObdTest()` das vollständige neue Profil in einem Schritt. Der interne Schlüssel `obdElroq` bleibt für bestehende MEB-Einstellungen erhalten.

## Rückfall aufs Handy

[PhoneSensors](../app/src/main/java/info/meuse24/fakemotor/PhoneSensors.kt) liefert parallel GPS und Bewegungsdaten. [SensorInbox](../core/src/main/kotlin/info/meuse24/fakemotor/core/SensorInbox.kt) liest den zuletzt veröffentlichten OBD-Datensatz im Audiothread. Die beiden Zeitstempel beziehen sich auf die monotone Uhr des Handys. Eine neue Antwort aktualisiert nur den eigenen Sensor.

| Situation | Tempoquelle | Lastberechnung |
|---|---|---|
| OBD aus, nicht verbunden oder ohne gültige Werte | Handy-GPS und Bewegungsschätzung | Handyberechnung |
| Beide Werte höchstens 900 ms alt | Fahrzeugtempo und Bewegungsschätzung | Pedal plus geschätzte Last |
| Nur Fahrzeugtempo aktuell | Fahrzeugtempo und Bewegungsschätzung | Handyberechnung |
| Nur Fahrpedal aktuell | Handy-GPS und Bewegungsschätzung | Pedal plus geschätzte Last |
| GPS-Empfang im Tunnel fehlt | Frisches Fahrzeugtempo kann weiter korrigieren | Je nach Aktualität des Pedals |

Bei aktivem OBD-Tempo merkt sich die App einen neueren GPS-Wert. Fällt OBD aus, kann sie ihn sofort verwenden, sofern er jünger als fünf Sekunden und neuer als der zuletzt verarbeitete Tempowert ist. Ältere Werte werden nicht erneut eingespielt. Ohne GPS und Fahrzeugtempo nimmt das Vertrauen in die integrierte Beschleunigung mit der Zeit ab. Für einen langen Tunnel ohne beide Quellen gibt es keine verlässliche Geschwindigkeitsgarantie.

[ObdSession.poll](../core/src/main/kotlin/info/meuse24/fakemotor/core/Obd.kt) veröffentlicht jede gültige Antwort sofort. Eine ungültige Antwort verlängert die Gültigkeit des bisherigen Werts nicht. Nach drei aufeinanderfolgenden Fehlern pausiert der betroffene Kanal 30 s. Ein Verbindungsabbruch leert beide Werte. Auch ein verspäteter Rückruf einer abgebrochenen Verbindung darf den zurückgesetzten Zustand nicht überschreiben.

### Einfluss auf Klang und Schaltung

[DriveChain](../core/src/main/kotlin/info/meuse24/fakemotor/core/DriveChain.kt) führt Bewegungsschätzung, Fahrzustand und Getriebe zusammen. [MotionEstimator](../core/src/main/kotlin/info/meuse24/fakemotor/core/MotionEstimator.kt) erhält das ausgewählte Tempo über denselben Eingang `onGps()`. Der Methodenname allein sagt daher nichts über die Datenquelle aus. Der Pedalwert gelangt separat als `loadHint` zur [Lastberechnung](../core/src/main/kotlin/info/meuse24/fakemotor/core/Drivetrain.kt).

- Während der Fahrt zielt die Mischung bei frischem Pedal auf 65 % Pedal und 35 % geschätzte Last. Die Schätzung bleibt auch für Fahrten mit Tempomat beteiligt. Im Stand kann ein Pedalanteil über 5 % den Anfahrklang auslösen.
- [DriveStateMachine](../core/src/main/kotlin/info/meuse24/fakemotor/core/DriveState.kt) erkennt Bremsen anhand der geschätzten Verzögerung. Die Standardgrenze beträgt −1,5 m/s². Ein Fahrzustand bleibt normalerweise mindestens 300 ms bestehen. Anfahren und Anhalten sind davon ausgenommen.
- Die virtuelle Drehzahl folgt dem simulierten Getriebe. Die App liest kein Bremspedal aus. Eine negative Drehmomentprobe allein beweist keine Betätigung der Bremse.

**Versionshinweis.** 0.9.6 nutzte eine schnellere Bremserkennung, negatives Drehmoment als Zusatzhinweis und früheres Herunterschalten. Nach dem Fahrvergleich kehrte 0.9.7 zur Brems- und Schaltlogik von 0.9.5 zurück. Bei gesetzter Migrationsmarkierung aus 0.9.6 wird der Wert −1,2 m/s² einmalig auf den Standard −1,5 m/s² zurückgestellt. Andere Schwellen bleiben erhalten.

## Aufzeichnung und Analyse

### Zeitbudget für Zusatzabfragen

[ObdCapture](../core/src/main/kotlin/info/meuse24/fakemotor/core/ObdCapture.kt) arbeitet nur während einer aktiven Fahrtaufzeichnung. Im MEB-Profil ist nach jeder erfolgreichen Hauptrunde höchstens eine Zusatzabfrage möglich.

1. Tempo und Pedal müssen beide aus dieser Runde stammen, noch gültig sein und zusammen höchstens 400 ms benötigt haben.
2. Ist das Drehmoment fällig, fragt die App `22033B` ab. Nach schneller Antwort liegen mindestens 500 ms zwischen zwei Starts. Das ist eine Obergrenze von zwei Abfragen pro Sekunde.
3. Eine Dauer ab 300 ms führt zu 5 s Pause, eine ungültige Antwort zu 15 s. Bei weiteren Problemen verdoppelt sich die Pause bis maximal 60 s. Eine schnelle gültige Antwort setzt den Fehlerzähler zurück.
4. Ist Drehmoment noch nicht fällig und dauerte die Hauptrunde höchstens 300 ms, kann die App das absolute Pedal an derselben Adresse erneut lesen. Braucht diese Wiederholung mehr als 150 ms, pausiert sie fünf Sekunden.
5. Die Zusatzabfrage verbraucht zuerst die reguläre Pause von 75 ms. Die App wartet anschließend nur die Restzeit. Sie holt verpasste Abfragen nicht in einem Block nach.

### CSV und Datenschutz

[DriveRecording](../app/src/main/java/info/meuse24/fakemotor/DriveRecording.kt) schreibt die Daten auf dem Sensor-Thread. Vor dem Schreiben prüft `PhoneSensors.recordObd()`, ob der Dateiname zur aktiven Aufnahme passt. So gelangen späte Antworten nicht in die nächste Fahrt. Beispiel einer lokalen CSV mit Semikolon als Trennzeichen und Dezimalpunkt im Original.

```text
# obd;ns;command;raw_unsigned;estimate;unit;elapsed_ms
obd;5000000000;22F40D;50;50.0;km/h;74
obd;5082000000;22F449;119;50.0;pct;82
obd;5185000000;22033B;65526;-10.0;Nm;103
```

Die Spalten enthalten Zeilentyp, Empfangszeit in Nanosekunden seit Gerätestart, Befehl, vorzeichenlosen Rohwert, umgerechneten Wert, Einheit und Dauer in Millisekunden. Das Drehmoment wird vorläufig als vorzeichenbehafteter 16-Bit-Wert interpretiert. Ein fehlender Wert bleibt leer. Die Zeilen enthalten keine freien Adapterantworten.

| Ausgabe | Enthaltene Daten |
|---|---|
| Standtest als Text | Profil, Fahrzeughinweise, Adaptername, Handymodell, Versionen, Zeiten und Befehlsprotokoll. Die Identifikationsantworten mit der FIN werden nicht protokolliert. |
| Lokale Fahrt und vollständiger Export | Auch GPS-Route, absolute Zeit und Geräteinformationen |
| ZIP mit Auswahl „Diagnose“ | Relative Zeiten, GPS-Tempo und Genauigkeit, Beschleunigung, Gyroskop und OBD-Daten. Route, Kalenderdatum und Gerätedaten entfallen. |
| Individueller Export | OBD-Messwerte und Antwortzeiten lassen sich gemeinsam abwählen. |

[DriveExport](../core/src/main/kotlin/info/meuse24/fakemotor/core/DriveExport.kt) rechnet im gefilterten Export die Zeit auf den Aufnahmebeginn um. Beim Export mit Semikolon verwendet die App Dezimalkommas. Details stehen in der [Datenschutzerklärung](../PRIVACY.md).

### Messqualität lesen

Unter **Diagnose → Aufgezeichnete Fahrten** wertet [DriveQuality](../app/src/main/java/info/meuse24/fakemotor/DriveQuality.kt) die neueste abgeschlossene Fahrt beim Anzeigen aus. Für eine ältere Fahrt wählt man sie einzeln aus. [DriveAnalysis](../core/src/main/kotlin/info/meuse24/fakemotor/core/DriveAnalysis.kt) liest die CSV zeilenweise und unterstützt weiterhin ältere Drehzahl-, Lenkwinkel- und Spannungszeilen.

- Die Rate ist die Zahl gültiger Werte geteilt durch die gesamte Aufnahmedauer. Der Median beschreibt dagegen die typischen Abstände aufeinanderfolgender gültiger Antworten.
- Eine Lücke ist ein Abstand **über 900 ms** zwischen zwei gültigen Werten desselben Hauptsensors. Tempo und Pedal werden getrennt gezählt. Gleichzeitig auftretende Lücken können daher zweimal zählen. Die Zahl belegt keine hörbaren Aussetzer.
- Für Zusatzsignale gilt diese Lückenzählung nicht. Enden die gültigen Werte eines erfassten Signals mindestens 30 s vor Aufnahmeende, erscheint ein Hinweis. Ein ganz fehlender Kanal lässt sich nur anhand der vorhandenen Zeilentypen beurteilen.

**Messbeispiel vom 31.12.2026.** Elroq 85, Android-Vlink über Bluetooth Classic, Samsung Galaxy A53. Bei der Fahrt um 13:50 Uhr mit der Logik von 0.9.5 ergaben sich in rund 262 Sekunden folgende Werte.

| Signal | Gültige Werte | Median des Abstands | Längster Abstand |
|---|---:|---:|---:|
| Tempo | 886 | 273 ms | 617 ms |
| Fahrpedal | 1.326 | 240 ms | 607 ms |
| Drehmoment | 425 | 579 ms | 1.032 ms |

Die unterschiedlichen Raten entstehen durch die zusätzlichen Pedalabfragen und das Zeitbudget für Drehmoment. Beide Hauptsignale blieben in dieser Fahrt unter der Altersgrenze. Das ist ein Einzelversuch und keine garantierte Rate für andere Fahrzeuge oder Adapter.

## Fehlersuche

| Beobachtung | Prüfung |
|---|---|
| Adapter fehlt in der Liste | Für Classic die Kopplung prüfen, für BLE die Suche starten und andere Verbindungen zum Adapter schließen. Beim getesteten Vgate war der Classic-Eintrag „Android-Vlink“. |
| `UNABLE TO CONNECT` trotz erfolgreichem RFCOMM | Die Verbindung zum Adapter steht, die Protokollsuche zum Fahrzeug scheitert. Fahrzeugzustand und Profil prüfen. Beim getesteten Elroq funktionierten die festen Adressen. |
| `7F2231` | Das Steuergerät lehnt die Kennung bei dieser Anfrage ab. Andere Adresse, Fahrzeugvariante oder Betriebszustand können ein anderes Ergebnis liefern. |
| `NO DATA` | Innerhalb der Wartezeit kam keine verwertbare Antwort. Adresse, Filter und Fahrzeugzustand anhand des Protokolls prüfen. |
| Pedal zeigt im Stand etwa 15 % | Der Standtest zeigt den absoluten Rohwert vor Kalibrierung. 37 von 255 entsprechen gerundet 15 %. Nach Übernahme mit losgelassenem Pedal entspricht 37 im Beispiel 0 %. |
| FIN oder Strom fehlt, kurze Antworten funktionieren | Bei mehreren CAN-Rahmen auf Längenangabe, fortlaufende Zeilennummern und Unterstützung der Flusssteuerung achten. Für die FIN keine Rohdaten in einen teilbaren Bericht aufnehmen. |
| Lange Zeit zwischen Messwerten trotz kurzer Einzelantwort | Protokollwechsel, Filterwechsel, zweite Hauptabfrage und Aufnahmeaufwand einbeziehen. Die Dauer einer Anfrage ist nicht der Abstand zwischen zwei Aktualisierungen desselben Signals. |
| Kein Drehmoment in der Aufnahme | MEB-Profil, laufende Aufzeichnung, übernommenes Pedal und Dauer der Hauptrunden prüfen. Eine reine Live-Fahrt ohne Aufnahme fragt kein Drehmoment ab. |

## Tests und Erweiterungen

Führe die Befehle in PowerShell im Projektverzeichnis aus. Das Beispiel verwendet einen laufenden Testemulator mit der Kennung `emulator-5554`. Prüfe die Kennung mit `adb devices`. Die Tests können Einstellungen ändern. Verwende einen separaten Emulator ohne persönliche Fahrten. Die Installation mit `-r` setzt eine passende Signatur voraus. Der direkte Aufruf des Testrunners lässt die App nach dem Test installiert.

```powershell
.\gradlew.bat :core:test :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
if ($LASTEXITCODE -ne 0) { throw 'Build fehlgeschlagen' }
$adb="$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
& $adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
if ($LASTEXITCODE -ne 0) { throw 'Installation fehlgeschlagen' }
& $adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
if ($LASTEXITCODE -ne 0) { throw 'Installation fehlgeschlagen' }
& $adb -s emulator-5554 shell am instrument -w -e class info.meuse24.fakemotor.ObdReportTest,info.meuse24.fakemotor.RecordingFilesTest,info.meuse24.fakemotor.SettingsStoreTest info.meuse24.fakemotor.test/androidx.test.runner.AndroidJUnitRunner
```

| Änderung | Passende Prüfung |
|---|---|
| Neuer Messwert oder neue Adresse | Feste Leseabfrage definieren, Adresswechsel und Antwortformat einschließlich falscher Kennung, Nullwert, Ablehnung und abgebrochener Antwort in [ObdTest](../core/src/test/kotlin/info/meuse24/fakemotor/core/ObdTest.kt) testen. |
| Neues Fahrzeugprofil | Testliste, Kandidatenreihenfolge und gespeicherte Schlüssel getrennt behandeln. [SettingsStoreTest](../app/src/androidTest/java/info/meuse24/fakemotor/SettingsStoreTest.kt) prüft gespeicherte Einstellungen. Nach einem Profilwechsel den Pedalabgleich verwerfen. |
| Neues Zusatzsignal | Zunächst im Stand prüfen. Erst nach plausiblen Vergleichsmessungen während der Fahrt in die Aufzeichnung übernehmen. Abfragebudget, Einheiten, Exportauswahl und Rückfall auf Handydaten prüfen. |
| Bericht oder CSV geändert | [ObdReportTest](../app/src/androidTest/java/info/meuse24/fakemotor/ObdReportTest.kt), [DriveExportTest](../core/src/test/kotlin/info/meuse24/fakemotor/core/DriveExportTest.kt) und [RecordingFilesTest](../app/src/androidTest/java/info/meuse24/fakemotor/RecordingFilesTest.kt) prüfen. Alte Dateien und beide Trennzeichen berücksichtigen. |
| Änderung am Klang | Mit und ohne Adapter, bei Ausfall eines Einzelwerts und bei Wiederverbindung vergleichen. [BrakeResponseTest](../core/src/test/kotlin/info/meuse24/fakemotor/core/BrakeResponseTest.kt) sichert das Verhalten von 0.9.8 ab. |

**Grenze des Replays.** Das vorhandene [ReplayDrive](../core/src/test/kotlin/info/meuse24/fakemotor/core/ReplayDrive.kt) verarbeitet GPS und Handysensoren. Die OBD-Zeilen werden dort nicht eingespeist. Für eine vollständige Reproduktion einer Live-Fahrt mit Adapter müssten Tempo und normiertes Pedal zu ihren jeweiligen Empfangszeiten in `SensorInbox.obd` eingespielt werden. Die lokale Fahrtanalyse wertet die Zeilen unabhängig davon aus.

## Referenzen

Die Tabellen beschreiben den im Projekt implementierten Stand. Für die Auswahl der Abfragen wurden [SAE-J1979-Parameter](https://pelican.clutch.engineering/cars/saej1979/parameters), [WiCAN-Fahrzeugprofile](https://github.com/meatpiHQ/wican-fw/blob/main/vehicle_profiles.json), die [MEB-Parameter von spot2000](https://github.com/spot2000/Volkswagen-MEB-EV-CAN-parameters) und ausgewählte, angepasste Signaldaten von OBDb für [Škoda Enyaq](https://github.com/OBDb/Skoda-Enyaq/blob/main/signalsets/v3/default.json) und [VW ID.4](https://github.com/OBDb/Volkswagen-ID.4/blob/main/signalsets/v3/default.json) herangezogen. Die OBDb-Daten stehen unter [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Die Übertragbarkeit einzelner Zuordnungen auf weitere Fahrzeuge bleibt zu prüfen.
