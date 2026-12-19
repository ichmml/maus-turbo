# Arbeitsauftrag (Prompt), nach dem die App gebaut wurde

Baue eine Android-App „Maus-Turbo“ für ein Samsung-Tablet, mit der der Mauszeiger schneller laufen kann, als es Android/One UI über die Zeigergeschwindigkeit zulässt. Nutzer ist Morten, der mit einem Quadstick-Mundcontroller arbeitet. Jede Bedienung soll mit möglichst wenigen, großen Klickzielen auskommen.

Anforderungen:
- Ein Schalter, der die Beschleunigung an- und ausschaltet. Aus heißt: die Maus verhält sich exakt wie ohne App.
- Ein Schieberegler für die Geschwindigkeit, dazu +/- Knöpfe für feine Schritte.
- Zusätzlich eine Schnelleinstellungs-Kachel zum Umschalten.
- Linksklick, Halten, Ziehen, Rechtsklick (Zurück), Mausrad (Scrollen) müssen weiter funktionieren.
- Kein Root, kein ADB, keine Internetberechtigung.

Recherche-Ergebnis, auf dem die Umsetzung beruht:
- `Settings.System.pointer_speed` geht nur von -7 bis +7 und wird im InputManagerService auf diesen Bereich beschnitten. Ein höherer Wert per Einstellung ist also nicht möglich.
- Ab Android 14 (API 34) kann ein AccessibilityService über `AccessibilityServiceInfo.setMotionEventSources(InputDevice.SOURCE_MOUSE)` Mausereignisse empfangen, die dann nicht mehr an das restliche System gehen (`onMotionEvent`).
- Also: Relative Bewegung lesen, mit Faktor multiplizieren, eigenen Zeiger als `TYPE_ACCESSIBILITY_OVERLAY` zeichnen, Eingaben mit `dispatchGesture` als Touch abspielen. Für Ziehen und langes Drücken `StrokeDescription.continueStroke` verwenden, damit es live passiert.

Lieferung:
- Fertiges Repo mit GitHub-Actions-Workflow, der bei jedem Push eine signierte APK baut und als Release „aktuell“ veröffentlicht.
- Fester Signaturschlüssel im Repo, damit Updates drüberinstalliert werden können.
- README auf Deutsch mit Einrichtung am Tablet.
