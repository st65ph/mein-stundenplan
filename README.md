# Mein Stundenplan

## Download für Android

[**⬇ Beta-APK herunterladen**](https://github.com/st65ph/mein-stundenplan/releases) · [**Stabile Releases**](https://github.com/st65ph/mein-stundenplan/releases/latest) · [**Alle Downloads und Versionshinweise**](https://github.com/st65ph/mein-stundenplan/releases)

> Hinweis: Die Beta wird als Vorabversion geführt. Wähle auf der Release-Seite die neueste Beta und unter „Assets“ die APK aus. Der Download ist erst nach einem erfolgreichen Build verfügbar und bei einem privaten Repository nur für berechtigte GitHub-Nutzer zugänglich.

Unabhängige Android-App für Indiware-kompatible VpMobil-Pläne. **Früher Entwicklungsstand**, nicht mit Indiware, VpMobil24 oder stundenplan24.de verbunden. Marken gehören ihren jeweiligen Eigentümern. Zugang nur mit den von der Schule bereitgestellten Zugangsdaten und unter Beachtung der Nutzungsbedingungen. Eine rechtliche Prüfung vor öffentlicher Verbreitung bleibt ratsam.

## Stand

Kotlin/Jetpack Compose, Android 8+. Mehrere Schulen, verschlüsselt gespeicherte Passwörter, datierter Abruf von Klassen-, Lehrer- und Raumplänen über www.stundenplan24.de und auswählbare Zusatzserver, Tages- und Wochenansicht (Montag bis Freitag) mit optionaler kompakter Darstellung, bis zu fünf Favoriten pro Schule, unterschiedliche App-Designs mit eigenen Farben und Markierung der im XML gekennzeichneten Änderungen. Die Verfügbarkeit der Planarten hängt von Schule und Zugang ab. Der Zugriff und das XML-Format konnten noch nicht mit einem echten Schulzugang geprüft werden.

**Noch nicht umgesetzt:** separater Indiware-Direktserver, automatischer Fallback zwischen Servern, konfigurierbare Schultage, Kursfilter, Offline-Caching, echte Push-Nachrichten bzw. Hintergrundbenachrichtigungen und automatische Updateprüfung. Die Update-Seite führt derzeit zu GitHub Releases. Bitte nicht als funktionsgleichen Ersatz für VpMobil24 betrachten.

## Bauen

Android Studio mit Android SDK 34 und JDK 17: Projekt öffnen oder `./gradlew assembleDebug` ausführen. Für einen Release-Build ohne Schlüssel wird lokal der Debug-Schlüssel verwendet und darf nicht als dauerhafter Produktionsschlüssel betrachtet werden.

## Verteilung

Der Workflow „Beta APK“ baut bei jedem Push auf `main` und erstellt für jeden erfolgreichen Build ein eigenes GitHub-Prerelease mit APK. Bereits veröffentlichte Versionen bleiben in der Release-Historie erhalten. „Offizielle Version“ wird unter Actions manuell gestartet, baut `main` und erstellt einen Release mit automatisch vergebener Versionsnummer und den angegebenen Änderungen. Unter „Releases“ rechts im GitHub-Repository findest du die APK jeweils unter „Assets“. Der Dateiname enthält die Version, z. B. `mein-stundenplan-2026.12.17-Beta.1.apk` oder `mein-stundenplan-2026.12.18.apk`. Die Workflow-Dateien müssen dafür zuerst auf `main` liegen; die Beta startet erst nach einem Push dorthin. Für die gestaltete Downloadseite in GitHub unter **Settings → Pages → Build and deployment → Deploy from a branch** den Branch `main` und den Ordner `/docs` auswählen und speichern. Anschließend ist sie unter https://st65ph.github.io/mein-stundenplan/ erreichbar, sofern Pages für das Repository verfügbar und veröffentlicht ist. Die Seite zeigt bei öffentlichen Releases verfügbare APKs direkt an; bei privaten Releases funktioniert die anonyme Versionsabfrage nicht, die Links führen dann zu GitHub. Solange das Repository privat ist, hängen Downloads und Pages von GitHub-Zugriffsrechten und Tarif ab.

Android benötigt eine APK-Signatur. Beta und offizielle Builds verwenden vorläufig einen automatisch erzeugten Debug-Schlüssel und benötigen keine Repository-Secrets. Da dieser Schlüssel auf CI-Runnern wechseln kann, müssen ältere Versionen vor einer Neuinstallation möglicherweise gelöscht werden; dabei gehen App-Daten verloren. Für zuverlässige Updates wäre später ein dauerhafter Signaturschlüssel nötig. Die sichtbare Beta-Version hat das Format `JJJJ.MM.TT-Beta.N` (z. B. `2026.12.17-Beta.1`); `N` zählt die Beta-Läufe des jeweiligen Tages einschließlich fehlgeschlagener Läufe. Offizielle Versionen heißen `JJJJ.MM.TT`, z. B. `2026.12.17`. Maßgeblich ist jeweils das UTC-Datum des Workflow-Starts. Da offizielle Tags eindeutig sein müssen, kann pro UTC-Tag nur eine offizielle Version veröffentlicht werden. Der Android-interne `VERSION_CODE` verwendet Sekunden seit 2020; bei bestehenden Installationen mit größerem Versionscode muss die Versionsstrategie angepasst werden.

APK aus GitHub Releases herunterladen, öffnen und gegebenenfalls Androids Installation aus dieser Quelle erlauben. Es gibt keine Play-Store-Verteilung.

Die Zusatzserver-Adressen entsprechen der öffentlichen [VpMobile24-Home-Assistant-Integration](https://github.com/Maximilian-Andrew-Kluge/VpMobile24/blob/main/custom_components/vpmobile24/const.py). Der Abruf über Zusatzserver ist noch nicht mit echten Schulzugängen getestet. Bestehende Schulen bleiben bei der Aktualisierung auf dem bisherigen Standardserver; der gewünschte Zusatzserver lässt sich in den Einstellungen pro Schule auswählen.

Beim Standardserver wird `www.stundenplan24.de` verwendet. Die HTTPS-Zertifikatsprüfung bleibt aktiv. Der TLS-Check im Pull Request überprüft die öffentlichen Server ohne Schulnummer oder Passwort; erfolgreiche Prüfungen auf dem Runner garantieren keine Vertrauensstellung auf jedem Android-Gerät.

Für die unterstützten Stundenplan24-Hosts vertraut die App zusätzlich dem öffentlichen Sectigo Public Server Authentication Root R46, da ältere Android-Geräte ihn möglicherweise noch nicht enthalten. Der CA-Fingerabdruck (SHA-256) ist `7BB647A62AEEAC88BF257AA522D01FFEA395E0AB45C73F93F65654EC38F25A06`; Quelle: [Sectigo](https://www.sectigo.com/knowledge-base/detail/Sectigo-Public-Intermediates-and-Roots) und der CA-Speicher des Systems. System-Truststore, Zertifikats- und Hostnamenprüfung bleiben aktiv; der zusätzliche Anker gilt nur für die angegebenen Server. Zertifikatsaktualisierungen und mögliche Änderungen der Serverkette müssen gepflegt werden.

### Ferien und abgeleitete Lehrer-/Raumansicht

Unter **Einstellungen → Meine Schulen** kann für jede Schule ein Bundesland für Schulferien ausgewählt oder die Anzeige ausgeschaltet werden. Die App lädt die Termine von [ferien-api.de](https://ferien-api.de/); dabei werden Bundesland und Jahr an diesen Dienst übertragen, aber keine Schulnummer oder Zugangsdaten. Die Daten benötigen eine Internetverbindung und sind ohne Gewähr; bewegliche oder schulspezifische Ferientage können fehlen.

Ebenfalls pro Schule lässt sich „Lehrer und Räume aus Klassenplänen“ einschalten. Dann werden die sichtbaren Lehrer- und Raumeinträge ausschließlich aus den mit dem vorhandenen Zugang geladenen Klassenplänen zusammengestellt. Die Ansicht kann unvollständig oder mehrdeutig sein, insbesondere bei fehlenden Einträgen, geteilten Kursen und Änderungen. Sie ist kein Nachweis, dass ein Raum oder Lehrer frei ist. Die direkte Lehrer-/Raumansicht bleibt bei ausgeschalteter Option verfügbar.

In der Wochenansicht können über **Fächer auswählen** einzelne Fächer ausgeblendet werden. Die Auswahl wird getrennt nach Schule, Planart und ausgewählter Klasse bzw. ausgewähltem Lehrer/Raum gespeichert. Neue Fächer sind zunächst sichtbar; auch Stunden ohne Fachangabe lassen sich gesondert ein- und ausblenden.
