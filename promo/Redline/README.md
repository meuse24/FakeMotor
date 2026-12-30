# M24 FakeMotor • Redline

Filme, Store-ZIPs und Storyboard.html liegen nur lokal und nicht in Git. Die letzten eingecheckten Fassungen stehen im Commit 73ecf97.

Storyboard.html im Browser öffnen und die MP4-Dateien im selben Ordner lassen. Die Szenenbilder springen zur jeweiligen Stelle im Video. Die SRT-Dateien enthalten die eingeblendeten Werbetexte. Es gibt keine Sprachspur.

## Schnitt

- Redline 60 in 16∶9 beginnt mit drei Karten im Abstand von 1,5 Sekunden. Nach dem Gasstoß im Stand folgt die Idee hinter der App. Das E-Auto liefert die Bewegung, das Handy den V8. Ab Sekunde 27 geht es um Klangregler und Hörproben. Den Abschluss bilden der simulierte Sprint und der Fahrer.
- Play 30 in 9∶16 zeigt von Sekunde 4,5 bis zum Schluss die App. Nach den Karten führt der Schnitt direkt zur GPS-Demo, dann zu den Klangreglern, zum Sprint und zum Drehzahlmesser. Der Boxenfahrer ist eine virtuelle Werbefigur. Er gibt keine Kundenbewertung ab.
- Die aufgezeichnete GPS-Fahrt ist eine simulierte Strecke im Emulator. Das gezeigte Tempo des Sprints stammt aus dem App-Modus für fertige Fahrten.

## Produktion

Unter Windows mit Python 3.11, NumPy, OpenCV, SciPy, Pillow, FFmpeg und FFprobe. Die Schriften kommen aus C:/Windows/Fonts. Die lokalen Originalaufnahmen in promo/work sind vom Git-Tracking ausgenommen. Benötigt werden electric.webm, electric_en.webm, finals.webm, tune_en.webm, hundred.webm, rev.webm und ev.png. Die Aufnahmen stammen aus früheren App-Builds. Die englische Drehzahleinheit wurde für den Ausschnitt aus rev.webm als RPM gesetzt.

Die Motoren auf den Karten und in den Zwischenschnitten stammen aus core/build/wav, erzeugbar mit gradlew.bat :core:renderWav im Projektverzeichnis. Die laufende App hat jeweils ihren eigenen synchronisierten Emulatorton. Kurze Schläge und Luftgeräusche werden im Schnitt erzeugt. driver.png ist eine KI-generierte Präsentationspose nach promo/work/pilot.png. tiles.png enthält vier KI-generierte Motive für die Karten und Zwischenschnitte.

1. python redline.py preview erstellt Kontaktbögen im Arbeitsordner promo/work.
2. python redline.py rendert alle vier Filme und die Untertitel neu und überschreibt die entsprechenden Final-Dateien.
3. python board.py extrahiert die Bilder aus den fertigen Videos und schreibt das interaktive Storyboard.

## Veröffentlichung

Für das [Google-Play-Vorschauvideo](https://support.google.com/googleplay/android-developer/answer/9866151?hl=de) die jeweilige Play-Fassung auf YouTube öffentlich oder nicht gelistet bereitstellen. Werbung abschalten, Einbettung erlauben und auf Altersbeschränkungen prüfen. Die lokalisierte Video-URL in der Play Console hinterlegen. 30 Sekunden orientieren sich an der möglichen stummen Autowiedergabe. Die 80 Prozent App-Anteil sind eine Empfehlung. Vor Veröffentlichung die gezeigten Funktionen mit der ausgelieferten Version abgleichen.
