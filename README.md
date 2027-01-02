# Mein Stundenplan

Eine unabhängige Android-App für Indiware-kompatible Stundenpläne, entwickelt mit Kotlin und Jetpack Compose. Das Projekt befindet sich in einem frühen Entwicklungsstadium und ist nicht mit Indiware, VpMobil24 oder stundenplan24.de verbunden.

## Download und Installation

[GitHub Releases öffnen](https://github.com/st65ph/mein-stundenplan/releases) und unter **Assets** die gewünschte APK herunterladen. Betas sind als Vorabversion gekennzeichnet; [stabile Releases](https://github.com/st65ph/mein-stundenplan/releases/latest) erscheinen separat. Bei einem privaten Repository ist der Zugriff nur für berechtigte GitHub-Nutzer möglich. Die App wird nicht über den Play Store verteilt.

Android benötigt für die Installation möglicherweise die Freigabe für Apps aus der gewählten Quelle. **Beta- und Release-Builds verwenden vorläufig einen automatisch erzeugten Debug-Schlüssel.** Da dieser zwischen CI-Läufen wechseln kann, kann eine Deinstallation vor der Neuinstallation erforderlich sein. Dabei gehen die App-Daten verloren. Für zuverlässige Updates wird später ein dauerhafter Signaturschlüssel benötigt.

## Funktionen

- Mehrere Schulen mit verschlüsselt gespeicherten Passwörtern; Standard- und Zusatzserver pro Schule einstellbar. Die zuletzt geöffnete Schule und die zuletzt gewählte Klasse bzw. Planansicht pro Schule bleiben gespeichert.
- Wochenansicht für Montag bis Freitag, mit kompakter Darstellung, wählbaren Designs und Hervorhebung gekennzeichneter Änderungen. Durch horizontales Wischen im Plan oder mit den Pfeilen wechselst du die Woche. Wenn der Plan breiter als das Display ist, wird zuerst seitlich im Plan gescrollt; am Rand wechselt ein weiteres Wischen die Woche.
- Fächer pro Schule und ausgewähltem Plan ein- und ausblenden; neu auftauchende Fächer sind zunächst sichtbar.
- Bis zu fünf Favoriten pro Schule.
- Optionale automatische Prüfung und lokale Android-Benachrichtigung bei erkannten Änderungen.
- Schulferien optional pro Schule und Bundesland als zusammenhängende Blöcke in der Wochenansicht anzeigen. Vorhandene Unterrichtseinträge bleiben sichtbar.
- Lehrer- und Raumansichten optional aus verfügbaren Klassenplänen ableiten.

Für den Abruf werden die von der Schule bereitgestellten Zugangsdaten benötigt. Die Verfügbarkeit und Vollständigkeit der Pläne hängen von Schule, Zugang und Server ab. Der Abruf eines Klassenplans über Zusatzserver 3 wurde mit einem Schulzugang getestet; andere Konfigurationen und Planarten können abweichen. Die App ist noch kein funktionsgleicher Ersatz für die Original-App.

### Ferien und abgeleitete Pläne

Unter **Einstellungen → Meine Schulen** lässt sich pro Schule ein Bundesland auswählen. Die Ferien werden von [schulferien-api.de](https://schulferien-api.de/) geladen. Dabei werden Bundesland und Jahr, aber keine Schulnummer oder Zugangsdaten an den Dienst übertragen. Die Angaben sind ohne Gewähr; bewegliche und schulspezifische Ferientage können fehlen. Quelle: [Deutsche Schulferien API](https://github.com/maxleistner/deutsche-schulferien-api), Daten unter [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Wenn einzelne Jahre nicht abrufbar sind, zeigt die App verfügbare Jahre mit einem Hinweis an.

Dort lässt sich auch **Lehrer und Räume aus Klassenplänen** einschalten. Die App verwendet dafür ausschließlich Klassenpläne, die mit dem vorhandenen Zugang abrufbar sind. Diese Ansichten können unvollständig oder mehrdeutig sein und sind kein Nachweis dafür, dass ein Lehrer oder Raum frei ist. Wenn die Option ausgeschaltet ist, versucht die App den direkten Abruf der jeweiligen Planart.

### Setup sichern und wiederherstellen

Unter **Einstellungen → Setup exportieren** lässt sich eine passwortgeschützte Sicherungsdatei erstellen. Sie enthält Schulen einschließlich Zugangsdaten, Favoriten, Fächerfilter und Fachfarben, Design- und Benachrichtigungseinstellungen sowie importierte Schriften. Das Passwort muss mindestens zwölf Zeichen lang sein und kann bei Verlust nicht wiederhergestellt werden. Die Datei enthält sensible Daten und sollte sicher aufbewahrt werden.

Auf einem anderen Gerät kann die Datei während der **Ersteinrichtung → Setup importieren** mit demselben Passwort eingelesen werden. Der Import ist nur möglich, wenn noch keine Schule eingerichtet ist; bestehende Schulen werden nicht überschrieben. Offline-Pläne, Android-Berechtigungen und Vergleichsstände für Benachrichtigungen sind nicht Teil der Sicherung und werden auf dem neuen Gerät neu eingerichtet beziehungsweise aufgebaut.

### Wochenart

Wenn ein datierter Plan im `Kopf/woche`-Feld eine Wochenart enthält, zeigt die App sie bei der Datumsspanne an. Buchstaben wie A, B und C werden direkt angezeigt; bei Zahlen wird die verbreitete Zuordnung 1=A, 2=B, 3=C usw. verwendet. Die Zuordnung muss zur Schule passen. Fehlen Angaben oder widersprechen sich aktuelle Tagespläne, wird keine Wochenart geraten. Offline verfügbare Angaben sind als gespeichert gekennzeichnet und können veraltet sein.

### Offline-Nutzung

Erfolgreich geladene Tagespläne werden verschlüsselt auf dem Gerät gespeichert (bis zu 60 Tage/Planarten pro Schule). Beim Öffnen zeigt die App vorhandene gespeicherte Pläne zunächst an und versucht anschließend, sie zu aktualisieren. Wenn das nicht gelingt, bleiben sie mit „Cache“ bzw. „Gespeichert“ gekennzeichnet; durch Antippen des Tages sieht man den Speicherzeitpunkt und gegebenenfalls den Abruffehler. Die Daten können veraltet sein und sind kein Ersatz für einen aktuellen Plan. Pläne, die noch nie geladen wurden, sind offline nicht verfügbar. Beim Löschen einer Schule werden ihre gespeicherten Pläne entfernt. Zugangsdaten werden nicht im Plan-Cache gespeichert.

Die automatische Prüfung aktualisiert bei aktiviertem Intervall im Hintergrund die Klassenpläne der nächsten fünf Schultage; Android kann Hintergrundläufe verzögern. Erfolgreich geladene Ferientermine werden ebenfalls gespeichert und bei Ausfall des Feriendienstes mit einem Hinweis angezeigt.

### Automatische Planprüfung und Benachrichtigungen

In den Einstellungen kann die automatische Prüfung eingeschaltet und das Intervall auf 5, 10, 15, 30 oder 60 Minuten gesetzt werden. Bei geöffneter App wird ungefähr im gewählten Intervall geprüft und die sichtbare Woche neu geladen. Im Hintergrund plant Android die Prüfung frühestens alle 15 Minuten; Energiesparen, Netzwerk und Systembedingungen können sie deutlich verzögern oder verhindern. Die Prüfung erfordert Internet und berücksichtigt die nächsten fünf Wochentage (Montag bis Freitag) für alle eingerichteten Schulen. Sie vergleicht ausschließlich abrufbare Klassenpläne; Lehrer-/Raumansichten und Fächerfilter werden dabei nicht gesondert überwacht. Die erste erfolgreiche Prüfung je Tag legt nur den Ausgangsstand fest. Abruffehler bleiben unbenachrichtigt; später neu veröffentlichte oder entfernte Pläne werden erkannt, sofern zuvor ein 404 bzw. Plan als Ausgangsstand vorlag. Benachrichtigungen müssen in Android erlaubt sein. Für den Vergleich speichert die App Planstände verschlüsselt auf dem Gerät und entfernt sie beim Ausschalten der Prüfung. Die Benachrichtigung kann Schule, Klasse, Fach, Lehrerkürzel, Raum und Änderungstexte enthalten; auf dem Sperrbildschirm werden Details als privat markiert, die tatsächliche Anzeige hängt von den Android-Einstellungen ab. Je Schule berücksichtigt die Benachrichtigung gespeicherte Favoriten und die jeweils ausgeblendeten Fächer. Lehrer- und Raumfavoriten werden aus den verfügbaren Klassenplänen ermittelt und können unvollständig sein. Ohne Favoriten für eine Schule meldet die App Änderungen an deren Klassenplänen nur allgemein, ohne Details. Bei mehreren parallelen Stunden wird gegebenenfalls nur eine allgemeine Änderung gemeldet. Nach einem Update von der früheren Hash-Version wird zunächst ein neuer Ausgangsstand erstellt. Es handelt sich nicht um serverseitiges Push und die Erkennung ist nicht garantiert.

## Bekannte Einschränkungen

- Direkter Indiware-Server und automatischer Server-Fallback sind noch nicht umgesetzt.
- Konfigurierbare Schultage, Filter nach einzelnen Kursen, echte serverseitige Push-Benachrichtigungen und automatische App-Updateprüfung fehlen. Die Update-Seite verlinkt auf GitHub Releases.
- Ein gemeldeter Fehler beim Abruf von Lehrer- und Raumplänen ist noch nicht abschließend diagnostiziert.
- Die Zusatzserver-Adressen stammen aus der öffentlichen [VpMobile24-Home-Assistant-Integration](https://github.com/Maximilian-Andrew-Kluge/VpMobile24/blob/main/custom_components/vpmobile24/const.py). Die Verfügbarkeit kann sich ändern.

## Entwicklung und Releases

Voraussetzungen: Android Studio bzw. Android SDK 34 und JDK 17. Das Projekt kann mit `./gradlew assembleDebug` gebaut werden; `./gradlew testDebugUnitTest` führt die Unit-Tests aus.

Der Workflow **Beta APK** erstellt bei jedem Push auf `main` ein eigenes GitHub-Prerelease mit direkt herunterladbarer APK. Der Workflow **Offizielle Version** wird manuell gestartet und veröffentlicht einen Release von `main`. Bereits veröffentlichte Betas bleiben erhalten. Die Dateinamen enthalten die Version, etwa `mein-stundenplan-2026.12.17-Beta.1.apk` oder `mein-stundenplan-2026.12.18.apk`.

Die Beta-Version verwendet `JJJJ.MM.TT-Beta.N`, wobei `N` auch fehlgeschlagene Beta-Läufe des Tages zählt. Offizielle Versionen verwenden `JJJJ.MM.TT`; pro UTC-Tag ist eine offizielle Version möglich. Das Datum richtet sich jeweils nach dem Start des Workflows in UTC. Der interne Android-Versionscode verwendet Sekunden seit 2020.

### APK-Signierung

Beta- und offizielle Releases werden mit demselben dauerhaften PKCS#12-Schlüssel signiert. Die Repository-Secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD` und `ANDROID_KEY_ALIAS` müssen gesetzt sein; bei fehlenden oder ungültigen Werten schlägt der Release-Build fehl. Das Skript prüft die APK-Signatur und den Zertifikats-Fingerabdruck vor der Veröffentlichung. Der Schlüssel wird nur temporär auf dem Runner abgelegt. Ein lokaler `assembleRelease` ohne Signierangaben erzeugt eine **unsignierte** APK, die nicht veröffentlicht werden darf. Pull-Request-Tests verwenden einen eigens erzeugten Testschlüssel, nicht den Release-Schlüssel.

Die Originaldatei und das Passwort getrennt und sicher sichern; ihr Verlust verhindert Updates mit derselben Signatur. Der Wechsel von den bisherigen Debug-signierten APKs auf die dauerhafte Signatur erfordert in der Regel eine einmalige Deinstallation mit Verlust der lokalen App-Daten. Spätere Updates benötigen denselben Schlüssel und einen höheren Versionscode.

## Verbindungssicherheit

Die App prüft HTTPS-Zertifikate und Hostnamen. Für die konfigurierten Stundenplan24-Hosts vertraut sie zusätzlich zum System-Truststore dem öffentlichen Sectigo Public Server Authentication Root R46, um ältere Android-Geräte zu unterstützen. Sein SHA-256-Fingerabdruck lautet `7BB647A62AEEAC88BF257AA522D01FFEA395E0AB45C73F93F65654EC38F25A06`; siehe [Sectigo](https://www.sectigo.com/knowledge-base/detail/Sectigo-Public-Intermediates-and-Roots). Änderungen der Zertifikatskette müssen gepflegt werden. Der TLS-Check in Pull Requests prüft öffentliche Server ohne Schulnummer oder Passwort; er ersetzt keinen Test auf dem Android-Gerät.

Das Logo liegt als vektorisierte SVG-Datei unter `design/app-logo.svg`. Für die Android-Oberfläche wird die daraus erzeugte VectorDrawable-Ressource verwendet; das Launcher-Icon bleibt für ältere Geräte als PNG in verschiedenen Größen verfügbar. Die Ecken werden abgerundet dargestellt.
