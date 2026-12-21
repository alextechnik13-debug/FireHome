# Fire Home 2.0 – Fire TV

Kostenloses Android-/Fire OS Starterprojekt mit animierter, transparenter TV-Oberfläche.

## Enthalten
- Animierter Hintergrund, Glassmorphism, weich einfahrendes App-Dock und Fokus-Animationen.
- Keine Markenüberschrift oben links.
- Große Uhr, Datum, Wetter-Platzhalter und zwei Profile.
- Erkennt installierte Launcher-Apps und lässt sie in der Startleiste ein-/ausblenden, ohne sie zu deinstallieren.
- Startet installierte Apps und merkt sich die zuletzt geöffneten Apps. Die Weiterschauen-Karten öffnen die App erneut.
- APK-Datei-Auswahl über den Android-/Fire-OS-Installationsdialog.
- Web-Fernbedienung im lokalen WLAN: im Fire Home unter Einstellungen > Web-Fernbedienung die URL und PIN ansehen; auf dem Handy die URL öffnen und PIN eingeben.
- GitHub Actions Workflow zum kostenlosen Erstellen einer Debug-APK.

## Kostenlos bauen
1. ZIP entpacken und den Inhalt in ein GitHub-Repository hochladen.
2. GitHub → Actions → Build Fire Home APK → Run workflow.
3. Nach dem Build unter Artifacts `FireHome-APK` herunterladen und entpacken.
4. `app-debug.apk` per ADB oder Downloader auf dem Fire TV installieren.

## Grenzen, bitte beachten
- Fire OS / Android stellt Streaming-Apps keine gemeinsame API bereit, mit der Fire Home Titel, Episoden, Fortschritt oder den YouTube-Wiedergabeverlauf auslesen kann. Der Verlauf in diesem Starter speichert deshalb automatisch zuletzt gestartete Apps und öffnet diese Apps erneut; er kann nicht garantiert zu genau demselben Video springen.
- Die Installation von APKs erfordert die Bestätigung des Fire-OS-Paketinstallers und ggf. das Aktivieren von „Unbekannte Apps installieren“ für Fire Home. Fire Home installiert nichts heimlich.
- Die Web-Fernbedienung steuert die Fire-Home-Oberfläche nur im selben lokalen WLAN. Sie ist nicht als Fernsteuerung über das öffentliche Internet gedacht. Nicht den Port 8765 ins Internet weiterleiten.
- Die Web-Fernbedienung steuert nicht die Oberfläche anderer Apps und ersetzt keine Alexa-/Fire-TV-Fernbedienung.
- Ein Launcher-Ersatz für den Amazon-System-Homebildschirm ist auf Fire OS nicht auf jedem Modell/Firmwarestand möglich. Diese App läuft zunächst als eigenständige Startoberfläche.
- Ziel ist breite Kompatibilität mit Fire OS-Geräten, aber nicht jedes jemals erschienene Fire-TV-Modell/Firmware kann garantiert werden. Ältere Geräte können WebView-/Leistungsgrenzen haben.
- Wetter ist derzeit ein Platzhalter; für echte Wetterdaten wäre ein Wetterdienst und ggf. ein API-Schlüssel erforderlich.
