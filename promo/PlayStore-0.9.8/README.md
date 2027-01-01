# M24 FakeMotor · Play Store · 0.9.8

Lokaler Entwurf. Keine Übertragung an Google Play.

Die Galerie index.html funktioniert offline. Für den Upload sind ausschließlich die PNG-Dateien unter de und en vorgesehen. Die Nummern geben die gewünschte Reihenfolge an. Motiv 08 zeigt die manuelle Schaltung im Querformat, 01 bis 07 sind Hochformat.

| Ordner | Größe im Hochformat |
| --- | --- |
| phone | 1080 × 1920 |
| tablet-7 | 1200 × 1920 |
| tablet-10 | 1440 × 2304 |

Pro Sprache kommen die Titelgrafik mit 1024 × 500 Pixeln und das unveränderte M24-Symbol mit 512 × 512 Pixeln dazu. Die App-Ansichten stammen aus dem lokalen Entwicklungsstand nach 0.9.7. Für die Aufnahmen wurden im Emulator Beispieldaten für Motor, GPS und Sprint gesetzt. Vor der Einreichung mit dem fertigen 0.9.8-Build vergleichen.

Die Originalaufnahmen und der generierte V8 liegen unter source. Zum erneuten Setzen der Grafiken unter Windows mit PowerShell 7 und Impact das Skript build.ps1 ausführen. Es nutzt zusätzlich die vorhandenen Motive aus ../Redline/tiles.png und ../Redline/cover.png. Das Skript überschreibt die PNG-Ausgaben. Nach Änderungen Prüfsummen und ZIP neu erstellen.
