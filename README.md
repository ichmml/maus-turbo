# Maus-Turbo

Android-App, die den Mauszeiger am Tablet schneller macht, als Samsung und Android es in den Einstellungen erlauben. Gebaut für die Bedienung mit dem Quadstick, funktioniert aber mit jeder USB- oder Bluetooth-Maus.

## Herunterladen

Unter **Releases → aktuell** liegt immer die neueste `MausTurbo.apk`. Am Tablet antippen und installieren. Jeder Push auf `main` baut die APK automatisch neu.

## Einrichten am Tablet

1. APK installieren und Maus-Turbo öffnen.
2. Auf „Bedienungshilfe öffnen“ tippen, unter „Installierte Apps“ Maus-Turbo einschalten.
3. Ist der Schalter ausgegraut: in der App „App-Info öffnen“, oben rechts ⋮, „Eingeschränkte Einstellungen zulassen“. Danach Schritt 2 nochmal.
4. In den Android-Einstellungen die Zeigergeschwindigkeit auf das Maximum stellen. Maus-Turbo rechnet obendrauf.
5. Geschwindigkeit mit dem Schieberegler einstellen (1,0- bis 8,0-fach).

Zum schnellen An- und Ausschalten gibt es eine Kachel „Maus-Turbo“ in den Schnelleinstellungen.

## Bedienung, solange Maus-Turbo an ist

| Maus | Wirkung |
| --- | --- |
| Linksklick | Tippen |
| Links gedrückt halten | Lange drücken |
| Links gedrückt + bewegen | Wischen / Ziehen |
| Rechtsklick | Zurück |
| Mittelklick | Startbildschirm |
| Mausrad | Scrollen |

## Warum das so gebaut ist

Android speichert die Zeigergeschwindigkeit in `Settings.System.pointer_speed` mit Werten von -7 bis +7. Das System beschneidet jeden höheren Wert hart auf +7, auch wenn man ihn per ADB setzt. Über die Einstellungen kommt man also nicht weiter.

Seit Android 14 darf eine Bedienungshilfe mit `setMotionEventSources(SOURCE_MOUSE)` die Mausereignisse abfangen, bevor sie beim Rest des Systems ankommen. Maus-Turbo liest die Bewegung (`AXIS_RELATIVE_X/Y`), multipliziert sie mit dem eingestellten Faktor, malt einen eigenen Zeiger als Overlay und spielt Klicks, Ziehen und Mausrad mit `dispatchGesture` als Touch-Gesten ab. Ist Maus-Turbo ausgeschaltet, gibt die App die Maus sofort wieder ans System zurück.

## Grenzen

- Läuft erst ab Android 14.
- Klicks kommen als Touch an. Apps, die echte Maus-Hover- oder Rechtsklick-Menüs erwarten, verhalten sich anders als mit dem normalen Zeiger.
- Spiele, die die Maus selbst einfangen (Pointer Capture), am besten mit ausgeschaltetem Turbo nutzen.

## Technik

Kotlin, keine Fremdbibliotheken, keine Internetberechtigung. Der private Signaturschlüssel liegt nicht im Repo, sondern nur als GitHub-Secret `SIGNIERUNG`. Unter `signing/` liegt das öffentliche Zertifikat dazu. Ohne das Secret baut GitHub nur zur Probe und veröffentlicht nichts.

Bis Version 1.6 lag ein alter Schlüssel offen im Repo. Er wird nicht mehr benutzt. Wer eine Version bis 1.6 installiert hat, muss sie vor dem Update einmal deinstallieren.

## Datenschutz

Siehe [DATENSCHUTZ.md](DATENSCHUTZ.md).
