# M24 FakeMotor • Redline · Vorschau 0.9.8

Öffne **Storyboard.html** im Browser und lass die MP4-Dateien im selben Ordner. Ein Klick auf ein Szenenbild springt direkt zur entsprechenden Stelle. Die SRT-Dateien enthalten die eingeblendeten Werbetexte. Die Musik hat Gesang, es gibt keinen zusätzlichen Sprecher.

## Fassungen

- **Redline 120** zeigt in 32 Szenen unter anderem den Live-Modus, Android Auto, die optionale OBD2-Anbindung, den Datenexport, alle sieben Motoren mit Hörproben, Werkstatt und Prüfstand. Der Film endet mit einem Ampelstart gegen die eigene Bestzeit und der Auswertung.
- **Redline 60** zeigt dieselben sieben Hörproben und die wichtigsten Funktionen in 22 Szenen. Die Website verwendet komprimierte 720p-Fassungen in `site/media/de.mp4` und `site/media/en.mp4`.
- **Play 30** zeigt GPS, Motorauswahl, Klangregler und Ampelsprint im Hochformat.

## Material und Schnitt

Die Filme zeigen das Cockpit der Vorschau 0.9.8. Prüfstand, Schaltvorgänge und Ampelstarts wurden im Android-Emulator aufgenommen. Live, Werkstatt, Querformat und Klang nutzen lokalisierte App-Bilder aus dem Grafikpaket. GPS und Fahrdaten sind simuliert. Die gezeigten Auswertungen und Ranglisten sind Beispiele aus früheren Fahrten. Unveränderte Nebenansichten wie OBD2 und Diagnose stammen aus dem bisherigen Schnitt. Android Auto stammt aus `docs/android-auto.png`. Es war kein Fahrzeugadapter verbunden.

Die Filme verwenden Ausschnitte aus dem jeweiligen Titelsong und dem Sprint-Song aus `app/src/main/res/raw-de` und `raw`. Die Motorgeräusche stammen aus `core/build/wav`. Sie wurden im Schnitt separat unterlegt. Die Motorbilder sind die App-Motive aus `drawable-nodpi`. Der Fahrer ist eine virtuelle Werbefigur.

## Produktion

Unter Windows mit Python 3.11, NumPy, OpenCV, SciPy, Pillow, FFmpeg und FFprobe. Die Schriften kommen aus C:/Windows/Fonts. Die Dateien in `promo/work` und die fertigen MP4-Dateien und ZIPs in `promo` bleiben lokal. Für die neuen Filme werden die Bildschirmaufnahmen und PNGs in `promo/work/long/de` und `en` sowie `promo/work/ev.png` benötigt. Die Schnittzeiten der neuen Aufnahmen stehen in `takes.py` und `longform.py`. Benötigt werden `de/take098.mp4`, `en/drive098.mp4`, `en/race098.mp4` unter `promo/work/long` sowie `promo/PlayStore-0.9.8/source/phone`. Die vorhandenen WAV-Mischungen werden wiederverwendet. Für die Langfassungen ist NVENC eingestellt. Auf Rechnern ohne NVIDIA-GPU in longform.py den Encoder durch `libx264 -preset veryfast -crf 16` ersetzen.

1. Erzeuge fehlende Motorgeräusche im Projektverzeichnis mit `gradlew.bat :core:renderWav`.
2. Im Ordner `promo/Redline` erzeugt `python longform.py preview extended` die Kontaktbögen der Zweiminüter. Ohne `extended` erhältst du die Vorschau der 60-Sekunden-Filme.
3. `python longform.py extended` rendert die Zweiminüter. `python longform.py` rendert die 60-Sekunden-Filme. Optional begrenzt `de` oder `en` die Ausgabe auf eine Sprache. Die Dateien werden nach erfolgreichem Rendern aus `promo/work/long` in den aktuellen Filmordner kopiert. Für die Website die geprüften 60-Sekunden-Filme mit dem folgenden PowerShell-Befehl komprimieren.
4. `python redline.py` rendert alle sechs Fassungen inklusive der bisherigen Hochformate neu. `python board.py` erstellt anschließend das Storyboard aus den fertigen Videos.

## Website-Trailer

In `promo/Redline` ausführen. Die Full-HD-Originale bleiben erhalten. Bei einem neuen Schnitt auch die Versionsparameter der Video-URLs in `site/app.js` und der Skript-URL in `site/index.html` ändern.

```powershell
foreach ($lang in 'de','en') {
    ffmpeg -y -i "Final-M24-Redline-60-$($lang.ToUpperInvariant()).mp4" -vf "scale=1280:720:flags=lanczos" -c:v libx264 -preset fast -crf 24 -g 60 -pix_fmt yuv420p -c:a aac -b:a 144k -movflags +faststart "../../site/media/$lang.mp4"
    ffmpeg -y -ss 1 -i "../../site/media/$lang.mp4" -frames:v 1 -quality 90 "../../site/media/trailer-$lang.webp"
}
```

## Veröffentlichung

Für das [Google-Play-Vorschauvideo](https://support.google.com/googleplay/android-developer/answer/9866151?hl=de) die jeweilige Play-Fassung auf YouTube öffentlich oder nicht gelistet bereitstellen. Werbung abschalten, Einbettung erlauben und auf Altersbeschränkungen prüfen. Die lokalisierte Video-URL in der Play Console hinterlegen. 30 Sekunden orientieren sich an der möglichen stummen Autowiedergabe. Die 80 Prozent App-Anteil sind eine Empfehlung. Vor Veröffentlichung die gezeigten Funktionen mit der ausgelieferten Version abgleichen.
