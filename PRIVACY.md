# Datenschutzerklärung · Privacy Policy

**M24 FakeMotor** (`info.meuse24.fakemotor`) · Stand / last updated: 01.01.2027

[Deutsch](#deutsch) · [English](#english)

## Deutsch

### Kurz gesagt

M24 FakeMotor hat kein Konto, keine Werbung und keine Nutzungsanalyse. Die App sendet dem Entwickler keine Daten automatisch. Aufzeichnungen kannst du selbst teilen. Nur für die Außentemperatur sendet die App deinen gerundeten Standort an einen Wetterdienst, und nur, wenn du den Standort freigibst.

### Verantwortlich

Günther Meusburger (MEUSE24). Fragen zum Datenschutz: über die Kontaktangabe des Entwicklers im Google-Play-Eintrag oder über [GitHub Issues](https://github.com/meuse24/FakeMotor/issues). Beiträge auf GitHub sind öffentlich, bitte dort nichts Persönliches angeben.

### Standort

- **Ungefährer Standort für die Außentemperatur:** Ist er freigegeben, ruft die App bei jedem Motorstart, und wenn du die fehlende Temperaturanzeige antippst, die aktuelle Temperatur bei [Open-Meteo](https://open-meteo.com) ab. Die App rundet die Koordinaten auf eine Nachkommastelle (etwa 10 km, vor Version 0.9.5 etwa 1 km) und die Höhe, falls bekannt, auf 50 m. Sie überträgt diese Angaben verschlüsselt über HTTPS. Klappt der Abruf nicht, versucht die App es einige Male erneut. In „Live“ stammt der Ort vom GPS und wird vor dem Senden genauso gerundet.
- **Genauer Standort für „Live“:** Tempo und Ort aus dem GPS steuern den Motorklang. Sie werden auf dem Handy verarbeitet und, außer gerundet für die Temperatur, nicht automatisch übertragen.
- **Im Hintergrund:** In allen Modi bleibt der laufende Motor bei gesperrtem Bildschirm hörbar. Eine echte Fahrt läuft auch bei geöffneter Navigation weiter. Das gilt auch, wenn du sie über Android Auto startest. Solange zeigt Android eine Benachrichtigung mit „Motor stoppen“. Außerhalb einer solchen Fahrt liest die App im Hintergrund keinen Standort.

Rechtsgrundlage ist deine Einwilligung durch die Standortfreigabe. Du kannst sie jederzeit in den Android-Einstellungen entziehen. Ohne Freigabe funktionieren alle simulierten Fahrten weiter, nur ohne neue Außentemperatur.

### Wetterdienst Open-Meteo

Wie bei jedem Internetabruf sieht der Dienst auch deine IP-Adresse. Nach eigenen Angaben kann Open-Meteo Protokolle mit IP-Adressen und Koordinaten führen, gibt sie nicht an Dritte weiter und löscht sie nach 90 Tagen. Näheres in den [Bedingungen von Open-Meteo](https://open-meteo.com/en/terms).

### Optionaler Bluetooth-Adapter (OBD2)

Bei der Adapterauswahl zeigt die App gekoppelte Classic-Geräte und sucht ab Android 12 bis zu zwölf Sekunden nach BLE-Geräten in der Nähe. Bis Android 11 benötigt die optionale BLE-Suche die Standortfreigabe. Die App leitet aus den Suchergebnissen keinen Standort ab. Sie speichert die aktive Verbindung und deren Einstellungen auf dem Handy. Für bis zu zwölf erfolgreich getestete Verbindungen merkt sie sich lokal Bluetooth-Adresse, Verbindungsart, Profil, Anzahl der nutzbaren Signale und, falls gemessen, die geschätzte Live-Rundendauer. Das Zurücksetzen der Einstellungen löscht diesen Verlauf. Geräte aus der Suche ohne erfolgreichen Test kommen nicht in den Verlauf. Der letzte Testbericht bleibt bis zum nächsten Bericht, Zurücksetzen oder Prozessende im Arbeitsspeicher. Bei laufendem Motor in „Live“ liest sie nach Verfügbarkeit Tempo und Fahrpedalstellung. Nur Version 0.9.6 nutzte beim Elroq das Drehmoment auch ohne Aufnahme zur Bremserkennung. Der manuelle Test wertet die Fahrzeug-Identifizierungsnummer (FIN) lokal aus und verwirft sie. Herstellerkennung, vermutetes Modell, Typcode, Modelljahr und Steuergerätedaten können im Bericht stehen. Der manuelle Sensortest zeigt die Antworten des Adapters an. Die optionale Erweiterung prüft Antrieb, Lenkung und Batterie. Bei aktiver Fahrtaufzeichnung und OBD2 speichert die App Zeit, Abfragekennung, Rohwert, Schätzwert, Einheit und Antwortdauer für Tempo und Pedal sowie im MEB-Profil stichprobenartig für das Drehmoment. Ältere Aufnahmen können auch Drehzahl, Lenkwinkel und Batteriespannung enthalten. Die Fahrtdatei enthält keine FIN aus dem Fahrzeugtest. Nach erfolgreichem Test speichert die App automatisch die ausgewählten Abfragen und gegebenenfalls Pedalnullpunkt und Vollgaswert lokal. Nur auf Wunsch teilt oder speichert die App die Analyse des Sensortests als Textdatei. Sie enthält Datum und Uhrzeit, App- und Android-Version, Handymodell, Bluetooth-Name und Eigenschaften des Adapters, Bordspannung, Testabfragen, Antworten und Antwortzeiten, aber weder Bluetooth-Adresse noch Standort. Zum Teilen liegt eine Kopie im Zwischenspeicher der App; Kopien, die älter als 24 Stunden sind, löscht die App beim nächsten Export. „Setup“ → „Auf Standard zurücksetzen“ löscht die Auswahl zusammen mit den übrigen Einstellungen.

### Bewegungssensoren

In „Live“ wertet die App Beschleunigungssensor und Gyroskop aus, um Beschleunigen, Bremsen, Kurven und Steigungen zu erkennen. Das geschieht nur auf dem Handy.

### Aufgezeichnete Fahrten

„GPS und Sensoren aufzeichnen“ ist ab Werk aus. Schaltest du es ein, speichert die App deine echten Fahrten auf dem Handy: gefahrener Weg, Tempo, Uhrzeit, Werte der Bewegungssensoren, Magnetfeld und Luftdruck sowie Handymodell und Android-Version. Die App lädt diese Dateien nicht automatisch hoch.

Unter **Diagnose → Aufgezeichnete Fahrten** kannst du abgeschlossene Fahrten als ZIP an eine selbst gewählte App weitergeben. „Diagnose“ enthält GPS-Tempo mit Genauigkeit, Beschleunigung, Gyroskop, verfügbare OBD2-Messdaten und relative Zeiten. „Komplett“ enthält alle Originaldaten einschließlich der genauen Route, Uhrzeit und Gerätedaten. Du kannst die Felder einzeln ändern. Auch ohne Koordinaten können Messwerte Rückschlüsse auf eine Fahrt erlauben.

Die App erstellt das ZIP im lokalen Cache und gewährt der gewählten App vorübergehend Lesezugriff auf das ZIP. Beim App-Start und vor einem neuen Export entfernt sie ZIP-Dateien, die älter als 24 Stunden sind. Bereits weitergegebene Kopien bleiben beim Löschen des Originals erhalten. Für deren weitere Verarbeitung gelten die Bedingungen der gewählten App und des Empfängers.

### Einstellungen

Einstellungen, letzte Außentemperatur und berechnete Motortemperatur liegen nur auf dem Handy und werden nicht in die Google-Sicherung aufgenommen.

### Anrufe und Navigation

Damit der Motor bei Ansagen leiser und bei Anrufen stumm wird, fragt die App Android, welche Art von Ton gerade läuft. Sie hört nichts mit, nutzt kein Mikrofon und erfährt weder Rufnummern noch Inhalte.

### Android Auto

Ist das Handy mit Android Auto verbunden, bekommt es von der App die Namen und Bilder der Motoren und den Zustand (zum Beispiel „Live-Fahrt läuft“), aber weder Ort noch Tempo.

### Löschen

- Alles auf einmal: App deinstallieren oder in den Android-Einstellungen „Daten löschen“.
- Aufzeichnungen kannst du unter **Diagnose → Aufgezeichnete Fahrten** auswählen und löschen. Alternativ kannst du die Dateien im Ordner `Android/data/info.meuse24.fakemotor/files/fahrten` zum Beispiel am PC per USB löschen.

Beim Entwickler gibt es nichts zu löschen, weil dort keine Daten ankommen.

### Deine Rechte

Dir stehen nach der DSGVO Auskunft, Berichtigung, Löschung, Einschränkung, Datenübertragbarkeit und Widerspruch zu, außerdem die Beschwerde bei einer Datenschutzbehörde. Für Daten beim Wetterdienst wende dich an Open-Meteo.

### Download

Lädst du die App bei Google Play oder GitHub herunter, gelten zusätzlich die Datenschutzbestimmungen dieser Anbieter.

### Änderungen

Ändert sich der Umgang mit Daten, wird diese Seite angepasst. Frühere Fassungen sind im Verlauf dieser Datei auf GitHub zu sehen.

## English

### In short

M24 FakeMotor has no account, no ads and no analytics. The app sends no data to the developer automatically. You can choose to share recordings. The app sends your rounded location to a weather service to get the outside temperature, and only if you allow location access.

### Who is responsible

Günther Meusburger (MEUSE24). For privacy questions, use the developer contact in the Google Play listing or [GitHub Issues](https://github.com/meuse24/FakeMotor/issues). Posts on GitHub are public, so please do not include personal details there.

### Location

- **Approximate location for the outside temperature:** If allowed, the app requests the current temperature from [Open-Meteo](https://open-meteo.com) at every engine start and when you tap the missing temperature display. It sends the location rounded to one decimal place (about 10 km, compared with about 1 km before version 0.9.5) and, if known, the altitude rounded to 50 m, encrypted via HTTPS. If a request fails, the app retries a few times. In “Live” the location comes from GPS and is rounded in the same way before sending.
- **Precise location for “Live”:** Speed and position from GPS control the engine sound. They are processed on the phone and, apart from the rounded location for the temperature, are not transmitted automatically.
- **In the background:** Engine audio continues with the screen off in all modes. A real drive also continues while a navigation app is open. This also applies if you start it from Android Auto. During that time Android shows a notification with “Stop engine”. Outside such a drive, the app does not read your location in the background.

The legal basis is your consent, given by allowing location access. You can withdraw it at any time in the Android settings. Without it, all simulated drives keep working, just without a new outside temperature.

### Weather service Open-Meteo

As with any internet request, the service also sees your IP address. According to its own statement, Open-Meteo may keep logs containing IP addresses and coordinates, does not share them with third parties and deletes them after 90 days. See the [Open-Meteo terms](https://open-meteo.com/en/terms).

### Optional Bluetooth adapter (OBD2)

When choosing an adapter, the app lists paired Classic devices and, on Android 12 or later, scans for nearby BLE devices for up to twelve seconds. On Android 11 or earlier, optional BLE scanning requires location permission. The app does not infer location from scan results. It stores the active connection and settings on the phone. For up to twelve successfully tested connections it retains the Bluetooth address, connection type, profile, number of usable signals and estimated Live cycle time when available. Resetting settings clears this history. Scan results without a successful test are excluded. The latest report remains in memory until replaced, settings are reset or the app process ends. While the engine runs in Live, it reads speed and accelerator position where available. Only version 0.9.6 used Elroq torque to assist braking detection when recording was off. The manual test processes the vehicle identification number (VIN) locally and discards it. Manufacturer code, estimated model, type code, model year and control unit details may appear in the report. The manual sensor test displays adapter responses. Optional checks cover drivetrain, steering and battery. When recording with OBD2, the app saves time, query code, raw value, estimate, unit and response time for speed and accelerator, plus periodic torque samples in the MEB profile. Older recordings may also contain motor speed, steering angle and battery voltage. No VIN from the vehicle test is recorded. A successful test automatically stores the selected queries and, where applicable, the pedal zero point and full-throttle value locally. Only on request does the app share or save the sensor test analysis as a text file. It contains date and time, app and Android version, phone model, the adapter’s Bluetooth name and properties, vehicle voltage, test queries, responses and response times, but neither the Bluetooth address nor your location. For sharing, a copy is kept in the app cache; the app deletes copies older than 24 hours on the next export. Resetting settings clears the selection along with other preferences.

### Motion sensors

In “Live” the app uses the accelerometer and gyroscope to detect acceleration, braking, bends and gradients. This happens on the phone only.

### Recorded drives

“Record GPS and sensors” is off by default. If you turn it on, the app saves your real drives on the phone: route, speed, time, motion sensor readings, magnetic field and air pressure, plus phone model and Android version. The app does not upload these files automatically.

Under **Diagnostics → Recorded drives**, you can share completed drives as a ZIP with an app you choose. Diagnostics includes GPS speed and accuracy, acceleration, gyroscope readings, available OBD2 measurements and relative times. Full includes all original data, including the exact route, time and device details. You can change individual fields. Even without coordinates, measurements may reveal details of a drive.

The app creates the ZIP in its local cache and grants the selected app temporary read access to that ZIP. On startup and before each export, it removes ZIP files older than 24 hours. Deleting the original does not remove copies already shared. Further use is subject to the policies of the selected app and recipient.

### Settings

Settings, the last outside temperature and the calculated engine temperature are stored on the phone only and are excluded from Google backup.

### Calls and navigation

To lower the engine for spoken directions and mute it for calls, the app asks Android what type of audio is playing. It does not listen in, does not use the microphone and learns neither phone numbers nor content.

### Android Auto

When the phone is connected to Android Auto, the app gives it the names and pictures of the engines and the current state (for example “Live drive running”), but neither location nor speed.

### Deleting data

- Everything at once: uninstall the app or use “Clear data” in the Android settings.
- Select and delete recordings under **Diagnostics → Recorded drives**. You can also delete the files in `Android/data/info.meuse24.fakemotor/files/fahrten`, for example from a PC via USB.

There is nothing to delete on the developer’s side, because no data arrives there.

### Your rights

Under the GDPR you have the right to access, rectification, erasure, restriction, data portability and objection, and the right to complain to a data protection authority. For data held by the weather service, please contact Open-Meteo.

### Download

If you download the app from Google Play or GitHub, the privacy policies of those providers also apply.

### Changes

If the handling of data changes, this page will be updated. Earlier versions are visible in the history of this file on GitHub.
